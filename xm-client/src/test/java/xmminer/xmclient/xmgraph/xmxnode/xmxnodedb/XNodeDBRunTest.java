package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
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
import org.junit.jupiter.api.io.TempDir;

import sun.reflect.ReflectionFactory;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmlib.xmtable.CXMMetaDataSaver;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

// SPEC-20261225-db-server-sql AC-6 (REQ-8, REQ-9)
// Run은 이번 실행 스레드가 낸 값만 돌려주고, 설정·접속·실행 실패는 ERROR, 창을 닫은 중지는 "실행 안 함"인지 봅니다.
// 서버 노드는 가짜이고, 진행 창은 headless에서 만들 수 없으므로 openProgressDialog·showProgressDialog를 덮어씁니다.
class XNodeDBRunTest {

    static final String PROJECT = "dbrun";

    @TempDir
    Path home;

    private String previousMinerdir;

    @BeforeEach
    void setUp() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(home.resolve("xmminer/user").resolve(PROJECT).resolve("meta"));
    }

    @AfterEach
    void restore() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private static void login() {
        CXMMetaDataSaver saver = new CXMMetaDataSaver();
        saver.setFileStatus(PROJECT, "xnodedb");
        saver.setProfiles("Login_info", new String[] {"driver", "jdbc:oracle:thin:@//h:1521/s", "id", "pw"});
        saver.close();
    }

    interface Body {
        int run(Server server) throws Exception;
    }

    static final class Server extends XMBXNodeDB {
        final List<String> calls = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch released = new CountDownLatch(1);
        volatile boolean finished;
        boolean failConnect;
        boolean stopHonored = true;
        Body body = s -> 0;

        @Override
        public boolean dbConnect(String driver, String url, String loginID, String password) throws XNodeDBException {
            calls.add("connect");
            if (failConnect) {
                throw new XNodeDBException("Could not connect to the Oracle database (error code 17002).");
            }
            return true;
        }

        @Override
        public void InitRunning() {
            calls.add("init");
        }

        @Override
        public int Run(int index, String projectpath, String projectname) {
            calls.add("run");
            try {
                return body.run(this);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            } finally {
                finished = true;
            }
        }

        @Override
        public boolean StopRunning() {
            calls.add("stop");
            released.countDown();
            return stopHonored;
        }

        @Override
        public String GetRunError() {
            return "Extraction failed.";
        }

        @Override
        public int GetPBMax() {
            return 10;
        }

        @Override
        public int GetPBValue() {
            return 1;
        }

        @Override
        public boolean IsRunning() {
            return false;
        }
    }

    static class Progress extends XNodeDBDialogPrgBar {
        CountDownLatch disposed;
        Server server;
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

    static Progress progress(Server server) {
        try {
            Constructor<?> c = ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(Progress.class, Object.class.getDeclaredConstructor());
            Progress p = (Progress) c.newInstance();
            p.jProgressBar1 = new JProgressBar();
            p.jLabel2 = new JLabel();
            p.disposed = new CountDownLatch(1);
            p.server = server;
            return p;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static class Node extends XMXNodeDB {
        boolean userCloses;
        Progress dialog;
        final List<String> notices = new ArrayList<>();

        Node(Server server) {
            super(XMGraphElement.XMGESTAT_XNODE_DB);
            m_sXNodeDB = server;
        }

        @Override
        public XMGraphElement GetOutElement(int index, XMGraph graph) {
            return new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        }

        @Override
        protected JDialog openProgressDialog(JFrame frame) {
            dialog = progress((Server) m_sXNodeDB);
            return dialog;
        }

        @Override
        protected void showProgressDialog(JDialog d) {
            Server server = (Server) m_sXNodeDB;
            if (userCloses) {
                // 실행 스레드가 Run에 들어간 뒤에 창을 닫습니다.
                while (!server.calls.contains("run")) {
                    Thread.onSpinWait();
                }
                return;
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

    private static void assertEnglishNotice(Node node) {
        assertEquals(1, node.notices.size(), node.notices.toString());
        String notice = node.notices.get(0);
        assertTrue(!notice.isBlank() && notice.chars().allMatch(c -> c >= 0x20 && c <= 0x7E), notice);
    }

    @Test
    void aSuccessfulRunIsSuccessAndTheStopMarkIsResetBeforeTheThreadStarts() {
        login();
        Server server = new Server();
        Node node = new Node(server);
        node.SetChanged(true);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        assertEquals(List.of("connect", "init", "run"), server.calls);
        assertTrue(node.dialog.finishedAtDispose, "실행 스레드가 살아 있는데 진행 창을 닫았습니다");
        assertFalse(node.GetChanged());
        assertEquals(List.of(), node.notices);
    }

    @Test
    void anUnconfiguredNodeFails() {
        Server server = new Server();
        Node node = new Node(server);
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertEnglishNotice(node);
        assertFalse(server.calls.contains("run"), server.calls.toString());
    }

    @Test
    void aFailedConnectionFails() {
        login();
        Server server = new Server();
        server.failConnect = true;
        Node node = new Node(server);
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertEnglishNotice(node);
        assertFalse(server.calls.contains("run"), server.calls.toString());
    }

    @Test
    void aRunThatStartsLateAfterASuccessReturnsItsOwnError() {
        login();
        Server server = new Server();
        Node node = new Node(server);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        server.finished = false;
        server.body = s -> {
            Thread.sleep(700);
            return XMGraphElement.XMGESTAT_RUN_ERROR;
        };
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertTrue(node.dialog.finishedAtDispose, "실행 스레드가 살아 있는데 진행 창을 닫았습니다");
        assertEnglishNotice(node);
    }

    @Test
    void anExtractionExceptionFails() {
        login();
        Server server = new Server();
        server.body = s -> {
            throw new IllegalStateException("x");
        };
        Node node = new Node(server);
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertEnglishNotice(node);
    }

    @Test
    void aStoppedRunIsNotRunWithoutANotice() {
        login();
        Server server = new Server();
        server.body = s -> XMGraphElement.XMGESTAT_RUN_NORUN;
        Node node = new Node(server);
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        assertEquals(List.of(), node.notices);
    }

    @Test
    void closingTheProgressWindowStopsTheRunAndIsNotRun() throws Exception {
        login();
        Server server = new Server();
        server.body = s -> {
            s.released.await(10, TimeUnit.SECONDS);
            return XMGraphElement.XMGESTAT_RUN_SUCCESS;
        };
        Node node = new Node(server);
        node.userCloses = true;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        assertTrue(server.calls.contains("stop"), server.calls.toString());
        assertTrue(node.dialog.disposed.await(20, TimeUnit.SECONDS));
    }

    // 서버가 파일을 바꾸기 시작한 뒤의 중지는 받지 않습니다. 그때는 끝까지 기다려 그 결과를 냅니다.
    @Test
    void closingAfterTheFilesAreBeingWrittenReturnsTheRunResult() {
        login();
        Server server = new Server();
        server.stopHonored = false;
        server.body = s -> {
            s.released.await(10, TimeUnit.SECONDS);
            Thread.sleep(300);
            return XMGraphElement.XMGESTAT_RUN_SUCCESS;
        };
        Node node = new Node(server);
        node.userCloses = true;
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        assertTrue(server.finished);
    }
}
