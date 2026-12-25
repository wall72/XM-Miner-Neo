package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JProgressBar;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import sun.reflect.ReflectionFactory;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmclient.rest.FakeDbServer;
import xmminer.xmclient.rest.RemoteXNodeDB;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMVNode;

// SPEC-20261225-db-server-sql AC-6 (REQ-8, REQ-9), SPEC-20261225-rest-db-node AC-6, AC-7 (REQ-10~REQ-12)
// Run은 이번 실행의 값만 돌려주고, 접속·시작·상태·진행·중지 요청 실패와 FAILED는 ERROR, 확인한 중지는 "실행 안 함"
// 인지 봅니다. 서버는 가짜이고, 진행 창은 headless에서 만들 수 없으므로 openProgressDialog·showProgressDialog를
// 덮어씁니다.
@Timeout(60)
class XNodeDBRunTest {

    static final String PROJECT = "dbrun";

    @TempDir
    Path home;

    private FakeDbServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = new FakeDbServer();
        server.start();
    }

    private final List<Node> nodes = new ArrayList<>();

    // 확인하지 못한 실행의 실행 스레드는 계속 상태를 묻습니다. 다음 테스트의 서버에 섞이지 않게 끝냅니다.
    @AfterEach
    void stop() throws Exception {
        server.slow = false;
        for (Node node : nodes) {
            Thread worker = node.worker();
            if (worker != null) {
                worker.join(20_000);
                assertFalse(worker.isAlive(), "실행 스레드가 끝나지 않았습니다");
            }
        }
        FakeDbServer.stopEmbedded();
        server.close();
    }

    static class Progress extends XNodeDBDialogPrgBar {
        CountDownLatch disposed;
        FakeDbServer server;
        boolean finishedAtDispose;

        Progress() {
            super(null, null, "", true);
        }

        @Override
        public void dispose() {
            finishedAtDispose = server.finished;
            disposed.countDown();
        }
    }

    static Progress progress(FakeDbServer server, XMXNodeDB node) {
        try {
            Constructor<?> c = ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(Progress.class, Object.class.getDeclaredConstructor());
            Progress p = (Progress) c.newInstance();
            p.jProgressBar1 = new JProgressBar();
            p.jLabel2 = new JLabel();
            p.disposed = new CountDownLatch(1);
            p.server = server;
            p._XND = node;
            return p;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // 진행 창에서 사용자가 하는 일: 끝나길 기다림, X로 닫음, Cancel.
    enum User {
        WAITS, CLOSES, CANCELS
    }

    static class Node extends XMXNodeDB {
        final FakeDbServer server;
        User user = User.WAITS;
        Progress dialog;
        final List<String> notices = new ArrayList<>();

        Node(FakeDbServer server) {
            super(XMGraphElement.XMGESTAT_XNODE_DB);
            this.server = server;
            m_sXNodeDB = new RemoteXNodeDB();
        }

        Thread worker() {
            return m_threadRun;
        }

        @Override
        public XMGraphElement GetOutElement(int index, XMGraph graph) {
            return new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        }

        @Override
        protected JDialog openProgressDialog(JFrame frame) {
            dialog = progress(server, this);
            return dialog;
        }

        @Override
        protected void showProgressDialog(JDialog d) {
            if (user != User.WAITS) {
                // 실행 요청이 서버에 닿은 뒤에 닫거나 누릅니다.
                server.await(ApiPaths.RUN);
                if (user == User.CLOSES) {
                    return;
                }
                dialog.jButton1_actionPerformed(null);
            }
            try {
                assertTrue(dialog.disposed.await(20, TimeUnit.SECONDS), "진행 창이 닫히지 않았습니다");
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        protected void showNotice(JFrame frame, String message) {
            notices.add(message);
        }
    }

    private int run(Node node) {
        XMGraph graph = new XMGraph();
        graph.m_file = home.resolve(PROJECT + ".xmf").toFile();
        return node.Run(null, graph);
    }

    private Node node() {
        Node node = new Node(server);
        nodes.add(node);
        return node;
    }

    private static void assertEnglishNotice(Node node) {
        assertEquals(1, node.notices.size(), node.notices.toString());
        String notice = node.notices.get(0);
        assertTrue(!notice.isBlank() && notice.chars().allMatch(c -> c >= 0x20 && c <= 0x7E), notice);
    }

    private static void assertClosed(Node node) throws InterruptedException {
        assertTrue(node.dialog.disposed.await(20, TimeUnit.SECONDS), "진행 창이 닫히지 않았습니다");
    }

    private void assertError(Node node) {
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertEnglishNotice(node);
    }

    @Test
    void aSuccessfulRunConnectsInitializesAndRunsInOrder() {
        Node node = node();
        node.SetChanged(true);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        List<String> order = server.calls.stream().filter(c -> c.equals(ApiPaths.CONNECT_SAVED)
                || c.equals(ApiPaths.INITIALIZE_RUNNING) || c.equals(ApiPaths.RUN)).toList();
        assertEquals(List.of(ApiPaths.CONNECT_SAVED, ApiPaths.INITIALIZE_RUNNING, ApiPaths.RUN), order);
        assertTrue(node.dialog.finishedAtDispose, "실행이 끝나기 전에 진행 창을 닫았습니다");
        assertFalse(node.GetChanged());
        assertEquals(List.of(), node.notices);
    }

    @Test
    void anUnconfiguredNodeFails() {
        server.dbFailed(ApiPaths.CONNECT_SAVED, "DB Extract is not configured. Open the node's Properties first.");
        Node node = node();
        assertError(node);
        assertTrue(node.notices.get(0).contains("is not configured"), node.notices.get(0));
        assertEquals(0, server.count(ApiPaths.RUN));
    }

    @Test
    void aFailedConnectionFails() {
        server.dbFailed(ApiPaths.CONNECT_SAVED, "Could not connect to the Oracle database (error code 17002).");
        Node node = node();
        assertError(node);
        assertTrue(node.notices.get(0).contains("17002"), node.notices.get(0));
        assertEquals(0, server.count(ApiPaths.RUN));
    }

    @Test
    void aFailedInitializationDoesNotStart() {
        server.serverError(ApiPaths.INITIALIZE_RUNNING);
        Node node = node();
        assertError(node);
        assertEquals(0, server.count(ApiPaths.RUN));
    }

    @Test
    void aRunThatStartsLateAfterASuccessReturnsItsOwnError() {
        Node node = node();
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        server.runDelayMillis = 700;
        server.runResult = XMGraphElement.XMGESTAT_RUN_ERROR;
        assertError(node);
        assertTrue(node.dialog.finishedAtDispose, "실행이 끝나기 전에 진행 창을 닫았습니다");
        assertTrue(node.notices.get(0).contains("Extraction failed."), node.notices.get(0));
    }

    @Test
    void aFailedRunIsAnError() throws InterruptedException {
        server.runState = RunStates.FAILED;
        server.runResult = XMGraphElement.XMGESTAT_RUN_SUCCESS;
        Node node = node();
        assertError(node);
        assertClosed(node);
    }

    @Test
    void anActiveRunIsAnError() throws InterruptedException {
        server.answer(ApiPaths.RUN, 409, "{\"code\":\"" + ErrorCodes.RUN_ACTIVE + "\",\"message\":\"x\"}");
        Node node = node();
        assertError(node);
        assertClosed(node);
    }

    @Test
    void aStoppedServerIsAnError() {
        Node node = node();
        server.close();
        assertError(node);
    }

    @Test
    void aServerThatStopsDuringTheRunIsAnError() throws InterruptedException {
        server.slow = true;
        Node node = node();
        new Thread(() -> {
            server.await(ApiPaths.RUN_STATUS);
            server.close();
        }).start();
        assertError(node);
        assertClosed(node);
    }

    @Test
    void aFailedProgressQueryIsNotSuccessAndClosesTheWindow() throws InterruptedException {
        server.slow = true;
        server.serverError(ApiPaths.PB_VALUE);
        Node node = node();
        assertError(node);
        assertClosed(node);
        assertEquals(1, server.count(ApiPaths.STOP_RUNNING));
    }

    @Test
    void aStoppedRunIsNotRunWithoutANotice() {
        server.runResult = XMGraphElement.XMGESTAT_RUN_NORUN;
        Node node = node();
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        assertEquals(List.of(), node.notices);
    }

    @Test
    void closingTheProgressWindowStopsTheRunAndIsNotRun() throws InterruptedException {
        server.slow = true;
        Node node = node();
        node.user = User.CLOSES;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        assertTrue(server.count(ApiPaths.STOP_RUNNING) >= 1, server.calls.toString());
        assertEquals(List.of(), node.notices);
        assertClosed(node);
    }

    @Test
    void cancelStopsTheRunAndIsNotRun() {
        server.slow = true;
        Node node = node();
        node.user = User.CANCELS;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        assertTrue(server.count(ApiPaths.STOP_RUNNING) >= 1, server.calls.toString());
        assertEquals(List.of(), node.notices);
    }

    @Test
    void aFailedStopOnCloseIsNotReportedAsAStop() {
        server.slow = true;
        server.serverError(ApiPaths.STOP_RUNNING);
        Node node = node();
        node.user = User.CLOSES;
        assertError(node);
    }

    @Test
    void aFailedStopOnCancelClosesTheWindowAndIsAnError() throws InterruptedException {
        server.slow = true;
        server.serverError(ApiPaths.STOP_RUNNING);
        Node node = node();
        node.user = User.CANCELS;
        assertError(node);
        assertClosed(node);
    }

    // 서버가 파일을 바꾸기 시작한 뒤의 중지는 받지 않습니다. 그때는 끝까지 기다려 그 결과를 냅니다.
    @Test
    void closingAfterTheFilesAreBeingWrittenReturnsTheRunResult() {
        server.slow = true;
        server.stopHonored = false;
        Node node = node();
        node.user = User.CLOSES;
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        assertTrue(server.finished);
        assertEquals(List.of(), node.notices);
    }
}
