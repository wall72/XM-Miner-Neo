package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.event.WindowListener;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.DefaultListModel;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.NeuralProBar;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;

// SPEC-20261224-rest-mnode-neural AC-4 (REQ-9, REQ-11)
// 실패·중지·서버에 닿지 않음은 성공이 아니고, 진행 창은 실행 스레드가 살아 있는 동안 남습니다.
// 진행 창은 headless에서 만들 수 없으므로 showProgress를 덮어써 실행 스레드 몫만 돌립니다.
class NeuralNodeRunFailureTest {

    private static final Class<?> NODE = XMMNodeNeuralNetwork.class;

    private FakeNeuralServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private void start(FakeNeuralServer.Outcome outcome) throws IOException {
        fake = new FakeNeuralServer(outcome);
        fake.start();
    }

    static class Neural extends XMMNodeNeuralNetwork {
        boolean stopWhileRunning;

        Neural() {
            super(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK);
        }

        @Override
        protected boolean showProgress(JFrame frame) {
            if (stopWhileRunning) {
                StopRunning();
            }
            new ThreadRun().run();
            return true;
        }

        WindowListener handler(Runnable close) {
            return progressCloseHandler(close);
        }
    }

    static class Bar extends NeuralProBar {
        AtomicInteger disposed;

        Bar() {
            super(null, "", false);
        }

        @Override
        public void dispose() {
            disposed.incrementAndGet();
        }
    }

    private static Neural configured() {
        Neural node = new Neural();
        node.bEdit = true;
        node.ParameterFileName = "net_par";
        node.ProjectName = "p";
        node.next_node = "arc2";
        return node;
    }

    private static int run(Neural node) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Run(null, null);
        });
        return result[0];
    }

    @Test
    void aSuccessfulRunIsSuccess() throws IOException {
        start(FakeNeuralServer.Outcome.DONE);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(configured()));
        assertEquals(1, fake.count(ApiPaths.RUN));
    }

    @Test
    void aFailedRunIsNotSuccess() throws IOException {
        for (FakeNeuralServer.Outcome outcome : new FakeNeuralServer.Outcome[] {FakeNeuralServer.Outcome.RUN_FAILS,
            FakeNeuralServer.Outcome.FAILED, FakeNeuralServer.Outcome.BUSY}) {
            start(outcome);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(configured()), outcome.name());
            shutdown();
        }
    }

    @Test
    void anUnreachableServerIsNotSuccess() throws IOException {
        start(FakeNeuralServer.Outcome.DONE);
        fake.close();
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(configured()));
    }

    // 중지한 학습은 서버가 0을 돌려줘도 "실행 안 함"입니다.
    @Test
    void aStoppedRunIsNotRun() throws IOException {
        start(FakeNeuralServer.Outcome.DONE);
        Neural node = configured();
        node.stopWhileRunning = true;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));
        // 다음 실행에는 지난 중지가 남지 않습니다.
        node.stopWhileRunning = false;
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
    }

    @Test
    void aNewNodeDoesNotRunAndSendsNothing() throws IOException {
        start(FakeNeuralServer.Outcome.DONE);
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(new Neural()));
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

    // 실행 스레드는 살아 있지만 원격 실행은 아직 시작하지 않았습니다(run-status는 running false).
    @Test
    void closingBeforeTheRemoteStartKeepsTheWindow() throws Exception {
        start(FakeNeuralServer.Outcome.DONE);
        Neural node = configured();
        set(node, NODE, "m_sMNodeNeuralNetwork", new RemoteMNodeNeuralNetwork());
        Thread worker = alive(10_000);
        set(node, NODE, "m_threadRun", worker);
        AtomicInteger closes = new AtomicInteger();
        try {
            assertDoesNotThrow(() -> node.handler(closes::incrementAndGet).windowClosing(null));
            assertEquals(0, closes.get());
            assertEquals(1, fake.count(ApiPaths.STOP_RUNNING));
        } finally {
            worker.interrupt();
            worker.join();
        }
        node.handler(closes::incrementAndGet).windowClosing(null);
        assertEquals(1, closes.get());
    }

    private Bar progress(Neural node) {
        Bar bar = QueryNodeFields.withoutConstructor(Bar.class);
        bar.disposed = new AtomicInteger();
        set(bar, NeuralProBar.class, "jProgressBar1", new JProgressBar());
        DefaultListModel<Object> model = new DefaultListModel<>();
        set(bar, NeuralProBar.class, "listModel", model);
        set(bar, NeuralProBar.class, "jList_TSS", new JList<>(model));
        set(bar, NeuralProBar.class, "jScrollPane1", new JScrollPane());
        set(node, NODE, "m_dialog", bar);
        set(node, NODE, "m_sMNodeNeuralNetwork", new RemoteMNodeNeuralNetwork());
        return bar;
    }

    private void assertProgressFollowsTheRunThread(FakeNeuralServer.Outcome outcome) throws Exception {
        start(outcome);
        Neural node = configured();
        Bar bar = progress(node);
        Thread worker = alive(700);
        set(node, NODE, "m_threadRun", worker);
        assertDoesNotThrow(() -> node.new ThreadProgress().run());
        assertFalse(worker.isAlive(), "the window closed while the run thread was alive");
        assertEquals(1, bar.disposed.get());
        long polls = fake.count(ApiPaths.PB_VALUE);
        assertTrue(polls >= 1 && polls <= 10, "polls " + polls);
    }

    @Test
    void theProgressWindowStaysWhileTheRunThreadIsAlive() throws Exception {
        assertProgressFollowsTheRunThread(FakeNeuralServer.Outcome.DONE);
    }

    // 진행 값을 못 읽어도 창은 남고, 쉬지 않고 다시 부르지 않습니다.
    @Test
    void aFailingProgressCallNeitherClosesNorSpins() throws Exception {
        assertProgressFollowsTheRunThread(FakeNeuralServer.Outcome.PB_FAILS);
    }
}
