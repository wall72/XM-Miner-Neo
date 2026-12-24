package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.QueryArrayRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261224-rest-dnode-query AC-3 (REQ-7, REQ-8)
// 실행 시작은 레거시 Run이 막혀 있어도 1초 안에 202이고, 실행 중 진행률·중지·상태는 답하며, 두 번째 시작은 409입니다.
// 예외는 FAILED이고 메시지가 응답과 출력에 없습니다. 진행 값을 부르지 않아도 같은 범위로 실행합니다.
@ExtendWith(OutputCaptureExtension.class)
class QueryNodeRunEndpointTest extends QueryNodeTestBase {

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    static final String SENTINEL = "XM_SENTINEL_QUERY_EXCEPTION_73";
    static final String SENTINEL_CAUSE = "XM_SENTINEL_QUERY_CAUSE_74";

    private static final long QUICK_MILLIS = 1000;

    // 풀거나 중지할 때까지 Run이 막힙니다.
    private static final class Gate {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger runs = new AtomicInteger();
        final List<String> order = new ArrayList<>();
        volatile boolean alive;
        volatile RuntimeException failure;

        int run() {
            record("Run");
            runs.incrementAndGet();
            alive = true;
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (failure != null) {
                throw failure;
            }
            alive = false;
            return 0;
        }

        synchronized void record(String name) {
            order.add(Thread.currentThread().getName() + " " + name);
        }
    }

    private static final class BlockingCalculate extends XMBDNodeCalculate {
        final Gate gate = new Gate();

        @Override
        public int Run() {
            return gate.run();
        }

        @Override
        public boolean IsRunning() {
            return gate.alive;
        }

        @Override
        public void StopRunning() {
            gate.release.countDown();
        }

        @Override
        public int GetPBMin() {
            gate.record("GetPBMin");
            return 1;
        }

        @Override
        public int GetPBMax() {
            gate.record("GetPBMax");
            return 40;
        }

        @Override
        public int GetPBValue() {
            return 4;
        }
    }

    private static final class BlockingDataQuery extends XMBDNodeDataQuery {
        final Gate gate = new Gate();

        @Override
        public int Run() {
            return gate.run();
        }

        @Override
        public boolean IsRunning() {
            return gate.alive;
        }

        @Override
        public void StopRunning() {
            gate.release.countDown();
        }

        @Override
        public int GetPBMin() {
            gate.record("GetPBMin");
            return 1;
        }

        @Override
        public int GetPBMax() {
            gate.record("GetPBMax");
            return 30;
        }

        @Override
        public int GetPBValue() {
            return 3;
        }
    }

    private record Node(String kind, String handle, Gate gate, int max, int value) {
    }

    private final List<Node> nodes = new ArrayList<>();

    @AfterEach
    void releaseRuns() {
        nodes.forEach(n -> n.gate().release.countDown());
    }

    private Node calculate() throws IOException {
        BlockingCalculate legacy = new BlockingCalculate();
        TestLegacyFactory.calculates = () -> legacy;
        Node n = new Node(ApiPaths.CALCULATES, open(ApiPaths.CALCULATES), legacy.gate, 40, 4);
        nodes.add(n);
        return n;
    }

    private Node dataQuery() throws IOException {
        BlockingDataQuery legacy = new BlockingDataQuery();
        TestLegacyFactory.dataQueries = () -> legacy;
        Node n = new Node(ApiPaths.DATAQUERIES, open(ApiPaths.DATAQUERIES), legacy.gate, 30, 3);
        nodes.add(n);
        return n;
    }

    private RawHttp.Response quick(String path) throws IOException {
        long start = System.nanoTime();
        RawHttp.Response r = post(path, null);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(millis < QUICK_MILLIS, path + " took " + millis + " ms");
        return r;
    }

    private void assertStartsAndStops(Node n) throws Exception {
        RawHttp.Response started = quick(path(n.kind(), n.handle(), ApiPaths.RUN));
        assertEquals(202, started.status(), started.body());
        assertTrue(n.gate().entered.await(2, TimeUnit.SECONDS), "Run entered");
        // 작업 스레드가 진행 범위를 갱신한 뒤 Run을 부릅니다(REQ-7).
        assertEquals(List.of("xm-legacy-run GetPBMin", "xm-legacy-run GetPBMax", "xm-legacy-run Run"),
                n.gate().order);
        assertEquals(RunStates.RUNNING, runStatus(n.kind(), n.handle()).state());
        assertTrue(runStatus(n.kind(), n.handle()).running());
        assertEquals(1, value(quick(path(n.kind(), n.handle(), ApiPaths.PB_MIN))));
        assertEquals(n.max(), value(quick(path(n.kind(), n.handle(), ApiPaths.PB_MAX))));
        assertEquals(n.value(), value(quick(path(n.kind(), n.handle(), ApiPaths.PB_VALUE))));
        RawHttp.Response second = quick(path(n.kind(), n.handle(), ApiPaths.RUN));
        assertEquals(409, second.status(), second.body());
        assertEquals(ErrorCodes.RUN_ACTIVE, second.error().code());
        assertEquals(204, quick(path(n.kind(), n.handle(), ApiPaths.STOP_RUNNING)).status());
        RunStatus done = awaitEnd(n.kind(), n.handle());
        assertEquals(RunStates.DONE, done.state());
        assertEquals(0, done.result());
        assertEquals(1, n.gate().runs.get());
    }

    private RunStatus awaitEnd(String kind, String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        RunStatus s = runStatus(kind, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(kind, handle);
        }
        return s;
    }

    @Test
    void calculateRunStartsAsynchronouslyAndAnswersWhileRunning() throws Exception {
        assertStartsAndStops(calculate());
    }

    @Test
    void dataQueryRunStartsAsynchronouslyAndAnswersWhileRunning() throws Exception {
        assertStartsAndStops(dataQuery());
    }

    private void assertFailureIsHidden(Node n, CapturedOutput output) throws Exception {
        n.gate().failure = new IllegalStateException(SENTINEL, new RuntimeException(SENTINEL_CAUSE));
        n.gate().release.countDown();
        assertEquals(202, post(path(n.kind(), n.handle(), ApiPaths.RUN), null).status());
        RunStatus failed = awaitEnd(n.kind(), n.handle());
        assertEquals(RunStates.FAILED, failed.state());
        assertEquals(-1, failed.result());
        Thread.sleep(100);
        for (String sentinel : new String[] {SENTINEL, SENTINEL_CAUSE}) {
            assertTrue(bodies.stream().noneMatch(b -> b.contains(sentinel)), "response body");
            assertFalse(output.getAll().contains(sentinel), "captured output");
        }
    }

    @Test
    void calculateRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        assertFailureIsHidden(calculate(), output);
    }

    @Test
    void dataQueryRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        assertFailureIsHidden(dataQuery(), output);
    }

    // 실제 레거시 질의 노드의 삭제 실행입니다. 조건이 없으면 모든 행이 남습니다. 반복 범위(1~행 수)는 GetPBMin·GetPBMax만
    // 갱신하므로, 호출자가 pb-min·pb-max를 부르지 않아도 모든 행을 써야 합니다.
    @Test
    void dataQueryRunCoversEveryRowWithoutProgressCalls() throws Exception {
        try (XmTestProject project = new XmTestProject(home, PROJECT)) {
            long rows = project.extractCsv("cosmetic.csv", 1, Map.of("ID", "INTEGER", "\"ID\"", "INTEGER"), true,
                    "yyyy-MM-dd");
            assertTrue(rows > 0);
            String q = open(ApiPaths.DATAQUERIES);
            assertEquals(0, value(post(path(ApiPaths.DATAQUERIES, q, ApiPaths.FILE_STATUS), nextStatus())));
            assertEquals(204, post(path(ApiPaths.DATAQUERIES, q, ApiPaths.QUERY_ARRAY),
                    new QueryArrayRequest(new String[0], new int[0], new String[0], new String[0])).status());
            assertEquals(202, post(path(ApiPaths.DATAQUERIES, q, ApiPaths.RUN), null).status());
            assertEquals(RunStates.DONE, awaitEnd(ApiPaths.DATAQUERIES, q).state());
            assertEquals(Files.size(project.index("arc1.nidx")), Files.size(project.index("arc2.nidx")));
        }
    }
}
