package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;

// SPEC-20261224-rest-mnode-regression AC-3 (REQ-6, REQ-7, REQ-9)
// 실패·중지·창 닫기·앞선 실행·서버에 닿지 않음은 성공이 아니고, 진행 창은 실행 스레드가 살아 있는 동안 남습니다.
// 스키마가 거절되면 SetSchema는 성공이 아닙니다.
class RegressionNodeRunFailureTest {

    private static final Class<?> NODE = XMMNodeRegression.class;

    private FakeRegressionServer fake;
    private TestHome home;
    private Path dir;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.released = true;
            fake.close();
        }
        if (home != null) {
            home.close();
        }
    }

    private void start(FakeRegressionServer.Outcome outcome) throws IOException {
        fake = new FakeRegressionServer(outcome);
        fake.start();
    }

    private void realServer(Path tmp) {
        dir = tmp;
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(tmp);
        RegressionNodeFields.extract(home, tmp, RegressionNodeFields.CSV, RegressionNodeFields.TYPES);
    }

    private static RegressionNodeFields.Node configured(String y, String... x) {
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        node.m_y = y;
        node.m_x = x;
        return node;
    }

    private static XMGraph graph(RegressionNodeFields.Node node) {
        return RegressionNodeFields.graph(node, Path.of("/unused"));
    }

    private static int run(RegressionNodeFields.Node node, XMGraph graph) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Run(null, graph);
        });
        return result[0];
    }

    private static int schema(XMMNodeRegression node, XMGraph graph) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.SetSchema(graph);
        });
        return result[0];
    }

    private static void assertNoResult(XMMNodeRegression node, String what) {
        assertNotEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, node.m_retRun, what);
        assertNull(node.m_b, what);
    }

    @Test
    void aRealSuccessfulRunReadsTheResults(@TempDir Path tmp) {
        realServer(tmp);
        RegressionNodeFields.Node node = configured("y", "x");
        XMGraph graph = RegressionNodeFields.graph(node, dir);
        assertEquals(0, schema(node, graph));
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node, graph));
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, node.m_retRun);
        assertEquals(2, node.m_b.length);
        assertEquals(4, node.m_df);
        assertEquals(54, node.m_yy, 1e-6);
        assertEquals(54, node.m_bxy, 1e-6);
        assertTrue(Files.exists(home.projectDir("prj").resolve("data/arc2.data")));
    }

    // 특이행렬(상수 열과 절편), 숫자 아닌 값, 없는 열은 실제 서버에서 성공이 아닙니다.
    @Test
    void realFailuresAreNotSuccess(@TempDir Path tmp) {
        realServer(tmp);
        for (String x : new String[] {"w", "s", "gone"}) {
            RegressionNodeFields.Node node = configured("y", x);
            XMGraph graph = RegressionNodeFields.graph(node, dir);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node, graph), x);
            assertNoResult(node, x);
            assertEquals(List.of("Error: while performing Regression"), node.notices, x);
        }
        // 거절된 스키마는 성공이 아닙니다.
        RegressionNodeFields.Node gone = configured("y", "gone");
        assertNotEquals(0, schema(gone, RegressionNodeFields.graph(gone, dir)));
    }

    @Test
    void aFailedRunIsNotSuccess() throws IOException {
        for (FakeRegressionServer.Outcome outcome : new FakeRegressionServer.Outcome[] {
            FakeRegressionServer.Outcome.RUN_FAILS, FakeRegressionServer.Outcome.FAILED,
            FakeRegressionServer.Outcome.BUSY, FakeRegressionServer.Outcome.RESULT_FAILS}) {
            start(outcome);
            RegressionNodeFields.Node node = configured("y", "x");
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node, graph(node)), outcome.name());
            assertNoResult(node, outcome.name());
            shutdown();
        }
    }

    @Test
    void aRunTheServerDidNotFinishIsNotRun() throws IOException {
        start(FakeRegressionServer.Outcome.NOT_RUN);
        RegressionNodeFields.Node node = configured("y", "x");
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node, graph(node)));
        assertNoResult(node, "not run");
    }

    @Test
    void anUnreachableServerIsNotSuccess() throws IOException {
        start(FakeRegressionServer.Outcome.DONE);
        fake.close();
        RegressionNodeFields.Node node = configured("y", "x");
        XMGraph graph = graph(node);
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node, graph));
        assertNoResult(node, "unreachable");
        assertNotEquals(0, schema(node, graph));
    }

    @Test
    void aRejectedSchemaIsNotSuccess() throws IOException {
        start(FakeRegressionServer.Outcome.BUSY);
        RegressionNodeFields.Node node = configured("y", "x");
        assertNotEquals(0, schema(node, graph(node)));
        assertEquals(1, fake.count(ApiPaths.SET_SCHEMA));
    }

    // 중지한 실행은 서버가 0을 돌려줘도 "실행 안 함"이고, 다음 실행에는 남지 않습니다.
    @Test
    void aStoppedRunIsNotRun() throws IOException {
        start(FakeRegressionServer.Outcome.DONE);
        RegressionNodeFields.Node node = configured("y", "x");
        XMGraph graph = graph(node);
        node.whileShown = node::StopRunning;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node, graph));
        assertNoResult(node, "stopped");
        assertEquals(1, fake.count(ApiPaths.STOP_RUNNING));
        node.whileShown = () -> { };
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node, graph));
    }

    // 진행 창을 닫으면 서버 실행은 계속되고 결과는 "실행 안 함"입니다. 앞선 실행 중의 재실행도 같고,
    // 앞선 실행이 뒤늦게 끝나도 노드는 성공이 되지 않습니다.
    @Test
    void closingTheProgressWindowIsNotRun() throws Exception {
        start(FakeRegressionServer.Outcome.SLOW);
        RegressionNodeFields.Node node = configured("y", "x");
        XMGraph graph = graph(node);
        node.userCloses = true;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node, graph));
        RegressionNodeFields.Progress first = node.dialog;
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node, graph));
        fake.released = true;
        assertTrue(first.disposed.await(20, TimeUnit.SECONDS), "progress thread ended");
        assertNoResult(node, "closed");
        assertEquals(1, fake.count(ApiPaths.RUN));
        assertEquals(0, fake.count(ApiPaths.STOP_RUNNING));
    }

    @Test
    void anUnconfiguredNodeSendsNothing() throws IOException {
        start(FakeRegressionServer.Outcome.DONE);
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = graph(node);
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node, graph));
        assertEquals(1, schema(node, graph));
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

    // 원격 실행이 아직 시작하지 않았어도(running false) 실행 스레드가 살아 있으면 창을 둡니다.
    // 창은 이벤트 스레드에서 닫습니다. 그래야 창을 띄우기 전에 끝난 실행의 창이 남지 않습니다.
    private void assertProgressFollowsTheRunThread(FakeRegressionServer.Outcome outcome) throws Exception {
        start(outcome);
        RegressionNodeFields.Node node = configured("y", "x");
        RegressionNodeFields.Progress dialog = RegressionNodeFields.progress();
        Thread worker = alive(1200);
        set(node, NODE, "m_dialog", dialog);
        set(node, NODE, "m_threadRun", worker);
        set(node, NODE, "m_sMNodeRegression", new RemoteMNodeRegression());
        assertDoesNotThrow(() -> node.new ThreadProgress().run());
        assertFalse(worker.isAlive(), "the window closed while the run thread was alive");
        assertTrue(dialog.disposed.await(5, TimeUnit.SECONDS), "disposed");
        assertEquals(1, dialog.disposals.get());
        assertTrue(dialog.disposedOnEventThread, "disposed on the event thread");
        long polls = fake.count(ApiPaths.PB_VALUE);
        assertTrue(polls >= 1 && polls <= 20, "polls " + polls);
    }

    @Test
    void theProgressWindowStaysWhileTheRunThreadIsAlive() throws Exception {
        assertProgressFollowsTheRunThread(FakeRegressionServer.Outcome.DONE);
    }

    // 진행 값을 못 읽어도 창은 남고, 쉬지 않고 다시 부르지 않습니다.
    @Test
    void aFailingProgressCallNeitherClosesNorSpins() throws Exception {
        assertProgressFollowsTheRunThread(FakeRegressionServer.Outcome.PB_FAILS);
    }
}
