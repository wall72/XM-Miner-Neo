package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

// SPEC-20261224-rest-dnode-split AC-3 (REQ-9, REQ-10)
// 실행 시작은 레거시 Run이 막혀 있어도 1초 안에 202이고, 실행 중 진행률·중지·상태는 답하며, 두 번째 시작은 409입니다.
// 예외는 FAILED이고 메시지가 응답과 출력에 없습니다.
@ExtendWith(OutputCaptureExtension.class)
class SplitNodeRunEndpointTest extends SplitNodeTestBase {

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    static final String SENTINEL = "XM_SENTINEL_SPLIT_EXCEPTION_71";
    static final String SENTINEL_CAUSE = "XM_SENTINEL_SPLIT_CAUSE_72";

    private static final long QUICK_MILLIS = 1000;

    // 풀거나 중지할 때까지 Run이 막힙니다. setFileStatus는 레거시를 부르지 않고 0입니다.
    private static final class Gate {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger runs = new AtomicInteger();
        volatile boolean alive;
        volatile RuntimeException failure;

        int run() {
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
    }

    private static final class BlockingPartitioning extends XMBDNodePartitioning {
        final Gate gate = new Gate();

        @Override
        public int setFileStatus(String project, String previous, String training, String validation, String job) {
            return 0;
        }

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
            return 1;
        }

        @Override
        public int GetPBMax() {
            return 40;
        }

        @Override
        public int GetPBValue() {
            return 4;
        }
    }

    private static final class BlockingSampling extends XMBDNodeSampling {
        final Gate gate = new Gate();

        @Override
        public int setFileStatus(String project, String previous, String next, String job) {
            return 0;
        }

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
            return 1;
        }

        @Override
        public int GetPBMax() {
            return 30;
        }

        @Override
        public int GetPBValue() {
            return 3;
        }
    }

    private record Node(String kind, String handle, Gate gate, Object status, int max, int value) {
    }

    private final List<Node> nodes = new ArrayList<>();

    @BeforeEach
    void writeRunMeta() {
        writeInput(20, 0);
        writeMeta("arc2", "[NUMBER_OF_ROWS]5", "[sampling_index]0", "[sampling_select_option]0");
        writeMeta("arc3", "[NUMBER_OF_ROWS]5");
    }

    @AfterEach
    void releaseRuns() {
        nodes.forEach(n -> n.gate().release.countDown());
    }

    private Node partitioning() throws IOException {
        BlockingPartitioning legacy = new BlockingPartitioning();
        TestLegacyFactory.partitionings = () -> legacy;
        Node n = new Node(ApiPaths.PARTITIONINGS, open(ApiPaths.PARTITIONINGS), legacy.gate,
                partitioningStatus("run"), 40, 4);
        nodes.add(n);
        return n;
    }

    private Node sampling() throws IOException {
        BlockingSampling legacy = new BlockingSampling();
        TestLegacyFactory.samplings = () -> legacy;
        Node n = new Node(ApiPaths.SAMPLINGS, open(ApiPaths.SAMPLINGS), legacy.gate, samplingStatus("run"), 30, 3);
        nodes.add(n);
        return n;
    }

    private void prepare(Node n) throws IOException {
        assertEquals(0, value(post(path(n.kind(), n.handle(), ApiPaths.FILE_STATUS), n.status())));
    }

    private RawHttp.Response quick(String path) throws IOException {
        long start = System.nanoTime();
        RawHttp.Response r = post(path, null);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(millis < QUICK_MILLIS, path + " took " + millis + " ms");
        return r;
    }

    private void assertStartsAndStops(Node n) throws Exception {
        prepare(n);
        RawHttp.Response started = quick(path(n.kind(), n.handle(), ApiPaths.RUN));
        assertEquals(202, started.status(), started.body());
        assertTrue(n.gate().entered.await(2, TimeUnit.SECONDS), "Run entered");
        assertEquals(RunStates.RUNNING, runStatus(n.kind(), n.handle()).state());
        assertTrue(runStatus(n.kind(), n.handle()).running());
        assertEquals(1, value(quick(path(n.kind(), n.handle(), ApiPaths.PB_MIN))));
        assertEquals(n.max(), value(quick(path(n.kind(), n.handle(), ApiPaths.PB_MAX))));
        assertEquals(n.value(), value(quick(path(n.kind(), n.handle(), ApiPaths.PB_VALUE))));
        RawHttp.Response second = quick(path(n.kind(), n.handle(), ApiPaths.RUN));
        assertEquals(409, second.status(), second.body());
        assertEquals(ErrorCodes.RUN_ACTIVE, second.error().code());
        assertEquals(204, quick(path(n.kind(), n.handle(), ApiPaths.STOP_RUNNING)).status());
        RunStatus done = awaitEnd(n);
        assertEquals(RunStates.DONE, done.state());
        assertEquals(0, done.result());
        assertEquals(1, n.gate().runs.get());
    }

    private RunStatus awaitEnd(Node n) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        RunStatus s = runStatus(n.kind(), n.handle());
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(n.kind(), n.handle());
        }
        return s;
    }

    @Test
    void partitioningRunStartsAsynchronouslyAndAnswersWhileRunning() throws Exception {
        assertStartsAndStops(partitioning());
    }

    @Test
    void samplingRunStartsAsynchronouslyAndAnswersWhileRunning() throws Exception {
        assertStartsAndStops(sampling());
    }

    private void assertFailureIsHidden(Node n, CapturedOutput output) throws Exception {
        n.gate().failure = new IllegalStateException(SENTINEL, new RuntimeException(SENTINEL_CAUSE));
        n.gate().release.countDown();
        prepare(n);
        assertEquals(202, post(path(n.kind(), n.handle(), ApiPaths.RUN), null).status());
        RunStatus failed = awaitEnd(n);
        assertEquals(RunStates.FAILED, failed.state());
        assertEquals(-1, failed.result());
        assertDoesNotThrow(() -> Thread.sleep(100));
        for (String sentinel : new String[] {SENTINEL, SENTINEL_CAUSE}) {
            assertTrue(bodies.stream().noneMatch(b -> b.contains(sentinel)), "response body");
            assertFalse(output.getAll().contains(sentinel), "captured output");
        }
    }

    @Test
    void partitioningRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        assertFailureIsHidden(partitioning(), output);
    }

    @Test
    void samplingRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        assertFailureIsHidden(sampling(), output);
    }

    // 실행용 setFileStatus 없이, 또는 그 뒤 edit로 바꾼 핸들은 실행을 시작하지 않습니다.
    private void assertNotReady(Node n) throws IOException {
        String run = path(n.kind(), n.handle(), ApiPaths.RUN);
        assertEquals(400, post(run, null).status(), "before file-status");
        prepare(n);
        Object edit = ApiPaths.SAMPLINGS.equals(n.kind()) ? samplingStatus("edit") : partitioningStatus("edit");
        assertEquals(0, value(post(path(n.kind(), n.handle(), ApiPaths.FILE_STATUS), edit)));
        assertEquals(400, post(run, null).status(), "after edit");
        assertEquals(0, n.gate().runs.get());
    }

    @Test
    void runNeedsARunFileStatus() throws IOException {
        assertNotReady(partitioning());
        assertNotReady(sampling());
    }

    // 실행 중에는 같은 서버의 exclusive 호출이 BUSY이고 진행 조회는 답합니다.
    @Test
    void exclusiveCallsAreBusyWhileRunning() throws Exception {
        Node running = partitioning();
        Node other = sampling();
        prepare(running);
        assertEquals(202, post(path(running.kind(), running.handle(), ApiPaths.RUN), null).status());
        assertTrue(running.gate().entered.await(2, TimeUnit.SECONDS));
        RawHttp.Response busy = post(path(other.kind(), other.handle(), ApiPaths.SAMPLING_NUMBER), new IntValue(1));
        assertEquals(409, busy.status(), busy.body());
        assertEquals(ErrorCodes.BUSY, busy.error().code());
    }
}
