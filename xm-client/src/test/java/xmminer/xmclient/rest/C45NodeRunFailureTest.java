package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JProgressBar;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMDialogGraphElement;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45;

// SPEC-20261224-rest-mnode-c45 AC-4 (REQ-9)
// 실패·창 닫기·서버에 닿지 않음은 성공이 아니고, 진행 창은 실행 스레드가 살아 있는 동안 남습니다.
// 진행 창은 headless에서 만들 수 없으므로 openProgressDialog·showProgressDialog를 덮어씁니다.
class C45NodeRunFailureTest {

    private static final Class<?> NODE = XMMNodeC45.class;

    private FakeC45Server fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.released = true;
            fake.close();
        }
    }

    private void start(FakeC45Server.Outcome outcome) throws IOException {
        fake = new FakeC45Server(outcome);
        fake.start();
    }

    static class Progress extends XMDialogGraphElement {
        CountDownLatch disposed;
        AtomicInteger disposals;

        Progress() {
            super(null, null);
        }

        @Override
        public void dispose() {
            disposals.incrementAndGet();
            disposed.countDown();
        }
    }

    static Progress progress() {
        Progress p = QueryNodeFields.withoutConstructor(Progress.class);
        p.disposed = new CountDownLatch(1);
        p.disposals = new AtomicInteger();
        set(p, XMDialogGraphElement.class, "jProgressBar1", new JProgressBar());
        return p;
    }

    // 진행 창은 진행 스레드가 닫을 때까지 기다립니다. userCloses면 창을 X로 닫은 것처럼 바로 돌아옵니다.
    static class Node extends XMMNodeC45 {
        boolean userCloses;
        Progress dialog;

        Node() {
            super(XMGraphElement.XMGESTAT_MNODE_C45);
        }

        @Override
        protected JDialog openProgressDialog(JFrame frame) {
            dialog = progress();
            return dialog;
        }

        @Override
        protected void showProgressDialog(JDialog d) {
            if (userCloses) {
                return;
            }
            try {
                assertTrue(dialog.disposed.await(20, TimeUnit.SECONDS), "the progress window was not closed");
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static Node configured() {
        Node node = new Node();
        node.Setm_bParameterSetting(true);
        set(node, NODE, "m_sProjectName", "p");
        return node;
    }

    private static int run(Node node) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Run(null, null);
        });
        return result[0];
    }

    @Test
    void aSuccessfulRunIsSuccess() throws IOException {
        start(FakeC45Server.Outcome.DONE);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(configured()));
        assertEquals(1, fake.count(ApiPaths.RUN));
    }

    @Test
    void aFailedRunIsNotSuccess() throws IOException {
        for (FakeC45Server.Outcome outcome : new FakeC45Server.Outcome[] {FakeC45Server.Outcome.RUN_FAILS,
            FakeC45Server.Outcome.FAILED, FakeC45Server.Outcome.BUSY}) {
            start(outcome);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(configured()), outcome.name());
            shutdown();
        }
    }

    @Test
    void anUnreachableServerIsNotSuccess() throws IOException {
        start(FakeC45Server.Outcome.DONE);
        fake.close();
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(configured()));
    }

    // 진행 창을 닫으면 서버 실행은 계속되고 결과는 "실행 안 함"입니다. 실행 중에 다시 실행해도 같습니다(D-2).
    @Test
    void closingTheProgressWindowIsNotRun() throws Exception {
        start(FakeC45Server.Outcome.SLOW);
        Node node = configured();
        node.userCloses = true;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        fake.released = true;
        assertTrue(node.dialog.disposed.await(20, TimeUnit.SECONDS), "progress thread ended");
        assertEquals(1, fake.count(ApiPaths.RUN));
        assertEquals(0, fake.count(ApiPaths.STOP_RUNNING));
    }

    @Test
    void aNewNodeDoesNotRunAndSendsNothing() throws IOException {
        start(FakeC45Server.Outcome.DONE);
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(new Node()));
        assertEquals(List.of(), fake.paths);
    }

    private static Thread alive(long millis) {
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        t.start();
        return t;
    }

    // 원격 실행 상태가 IDLE·DONE이어도 실행 스레드가 살아 있으면 창을 둡니다.
    private void assertProgressFollowsTheRunThread(FakeC45Server.Outcome outcome) throws Exception {
        start(outcome);
        Node node = configured();
        Progress dialog = progress();
        Thread worker = alive(2500);
        set(node, NODE, "m_dialog", dialog);
        set(node, NODE, "m_threadRun", worker);
        set(node, NODE, "m_sXMMNodeC45", new RemoteMNodeC45());
        assertDoesNotThrow(() -> node.new ThreadProgress().run());
        assertFalse(worker.isAlive(), "the window closed while the run thread was alive");
        assertEquals(1, dialog.disposals.get());
        long polls = fake.count(ApiPaths.PB_VALUE);
        assertTrue(polls >= 1 && polls <= 20, "polls " + polls);
    }

    @Test
    void theProgressWindowStaysWhileTheRunThreadIsAlive() throws Exception {
        assertProgressFollowsTheRunThread(FakeC45Server.Outcome.DONE);
    }

    // 진행 값을 못 읽어도 창은 남고, 쉬지 않고 다시 부르지 않습니다.
    @Test
    void aFailingProgressCallNeitherClosesNorSpins() throws Exception {
        assertProgressFollowsTheRunThread(FakeC45Server.Outcome.PB_FAILS);
    }
}
