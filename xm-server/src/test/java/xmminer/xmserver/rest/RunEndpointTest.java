package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.StringValue;
import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmlib.XMBCORBAFTable;

// SPEC-20261223-rest-table-vnode AC-4 (REQ-7, REQ-8)
// 실행 시작은 레거시 Run이 막혀 있어도 1초 안에 202이고, 실행 중 진행·중지·상태는 1초 안에 답하며, exclusive 호출은
// 실행이 끝날 때까지 기다립니다. 두 번째 실행 시작은 409 RUN_ACTIVE이고, 예외는 FAILED·-1이 되며 메시지가 나오지 않습니다.
@ExtendWith(OutputCaptureExtension.class)
class RunEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    static final String SENTINEL = "XM_SENTINEL_RUN_EXCEPTION_51";
    static final String SENTINEL_CAUSE = "XM_SENTINEL_RUN_CAUSE_52";

    // 중지 요청으로 끝난 실행의 반환 값(테스트 전용).
    static final int STOPPED = 7;

    private static final long QUICK_MILLIS = 1000;

    // 풀어 줄 때까지 Run이 막히는 V노드입니다. 파일을 읽지 않습니다.
    static final class BlockingVNode extends XMBDialogVNode {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger runs = new AtomicInteger();
        final RuntimeException failure;
        volatile boolean alive;
        volatile boolean stopped;
        volatile boolean daemon;

        BlockingVNode(RuntimeException failure) {
            this.failure = failure;
        }

        @Override
        public int Initialize(String projectName, String metaFilename) {
            return 0;
        }

        @Override
        public void Finalize() {
        }

        @Override
        public int InitializeRunning() {
            alive = true;
            stopped = false;
            return 0;
        }

        @Override
        public int Run() {
            runs.incrementAndGet();
            daemon = Thread.currentThread().isDaemon();
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (failure != null) {
                // 레거시처럼 예외로 끝나면 alive가 true로 남습니다.
                throw failure;
            }
            alive = false;
            return stopped ? STOPPED : XMGEStatus.RUN_SUCCESS;
        }

        @Override
        public boolean IsRunning() {
            return alive;
        }

        @Override
        public void StopRunning() {
            stopped = true;
            release.countDown();
        }

        @Override
        public int GetPBMin() {
            return 1;
        }

        @Override
        public int GetPBMax() {
            return 100;
        }

        @Override
        public int GetPBValue() {
            return 42;
        }

        @Override
        public String[][] GetResult() {
            return new String[][] {{"r"}};
        }
    }

    // 열 이름을 받아 두고 바로 끝나는 F표입니다. failure가 있으면 그 예외를 던집니다.
    static final class RecordingFTable extends XMBCORBAFTable {
        volatile String column;
        volatile RuntimeException failure;
        final AtomicInteger uniqueCalls = new AtomicInteger();

        @Override
        public String[][] GetUniqueValueCount(String columnName) {
            uniqueCalls.incrementAndGet();
            return new String[][] {{"u", "1"}};
        }

        @Override
        public int Run(String columnName) {
            column = columnName;
            if (failure != null) {
                throw failure;
            }
            return XMGEStatus.RUN_SUCCESS;
        }

        @Override
        public String GetPBDescription() {
            return "described";
        }
    }

    private static int port;
    private String sessionId;
    private String previousMinerdir;
    private final List<String> bodies = new ArrayList<>();

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession(@TempDir Path home) throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        TestLegacyFactory.reset();
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        TestLegacyFactory.reset();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private RawHttp.Response post(String path, Object body) throws IOException {
        RawHttp.Response r = body == null
                ? RawHttp.exchange(port,
                        RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null)
                : RawHttp.postJson(port, path, JSON.writeValueAsString(body));
        bodies.add(r.body());
        return r;
    }

    // 1초 안에 답해야 하는 호출입니다.
    private RawHttp.Response quick(String path, Object body) throws IOException {
        long start = System.nanoTime();
        RawHttp.Response r = post(path, body);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(millis < QUICK_MILLIS, path + " took " + millis + " ms");
        return r;
    }

    private String openVNode(BlockingVNode vnode) throws IOException {
        TestLegacyFactory.vNodes = () -> vnode;
        RawHttp.Response r = post(ApiPaths.handles(sessionId, ApiPaths.VNODES), new NodeOpenRequest("prj", "arc1"));
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), HandleResponse.class).handle();
    }

    private String vnode(String handle, String method) {
        return ApiPaths.call(sessionId, ApiPaths.VNODES, handle, method);
    }

    private RunStatus status(String path) throws IOException {
        RawHttp.Response r = post(path, null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), RunStatus.class);
    }

    // RUNNING이 아닐 때까지 기다립니다(최대 10초).
    private RunStatus awaitEnd(String statusPath) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        RunStatus s = status(statusPath);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = status(statusPath);
        }
        return s;
    }

    @Test
    void runStartsAt202AndProgressStopAndStatusAnswerWhileRunBlocks() throws Exception {
        BlockingVNode v = new BlockingVNode(null);
        String h = openVNode(v);
        assertEquals(200, post(vnode(h, ApiPaths.INITIALIZE_RUNNING), null).status());
        assertEquals(new RunStatus(RunStates.IDLE, 0, true), status(vnode(h, ApiPaths.RUN_STATUS)));

        RawHttp.Response started = quick(vnode(h, ApiPaths.RUN), null);
        assertEquals(202, started.status(), started.body());
        assertEquals(RunStates.RUNNING, JSON.readValue(started.body(), RunStatus.class).state());
        assertTrue(v.entered.await(5, TimeUnit.SECONDS), "legacy Run started");

        assertEquals(42, JSON.readValue(quick(vnode(h, ApiPaths.PB_VALUE), null).body(), IntValue.class).value());
        assertEquals(1, JSON.readValue(quick(vnode(h, ApiPaths.PB_MIN), null).body(), IntValue.class).value());
        assertEquals(100, JSON.readValue(quick(vnode(h, ApiPaths.PB_MAX), null).body(), IntValue.class).value());
        RawHttp.Response running = quick(vnode(h, ApiPaths.RUN_STATUS), null);
        assertEquals(new RunStatus(RunStates.RUNNING, 0, true), JSON.readValue(running.body(), RunStatus.class));
        // XMCORBARun은 실행 중에 FinalizeRunning을 부릅니다. 실행이 끝나기를 기다리면 진행 창이 멈춥니다.
        assertEquals(204, quick(vnode(h, ApiPaths.FINALIZE_RUNNING), null).status());
        assertEquals(204, quick(vnode(h, ApiPaths.STOP_RUNNING), null).status());

        RunStatus end = awaitEnd(vnode(h, ApiPaths.RUN_STATUS));
        assertEquals(new RunStatus(RunStates.DONE, STOPPED, false), end);
        assertTrue(v.daemon, "worker thread is a daemon thread");
        assertEquals(1, v.runs.get());
    }

    @Test
    void runHoldsTheExclusiveLockUntilItEnds() throws Exception {
        BlockingVNode v = new BlockingVNode(null);
        String h = openVNode(v);
        post(vnode(h, ApiPaths.INITIALIZE_RUNNING), null);
        assertEquals(202, quick(vnode(h, ApiPaths.RUN), null).status());
        assertTrue(v.entered.await(5, TimeUnit.SECONDS));

        CompletableFuture<RawHttp.Response> result = CompletableFuture.supplyAsync(() -> {
            try {
                return RawHttp.exchange(port, RawHttp.head("POST", vnode(h, ApiPaths.RESULT), RawHttp.host(port),
                        RawHttp.TOKEN, "Content-Length: 0"), null);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        assertThrows(TimeoutException.class, () -> result.get(300, TimeUnit.MILLISECONDS),
                "exclusive GetResult answered while Run held the lock");
        v.release.countDown();
        assertEquals(200, result.get(10, TimeUnit.SECONDS).status());
        assertEquals(RunStates.DONE, awaitEnd(vnode(h, ApiPaths.RUN_STATUS)).state());
    }

    @Test
    void secondRunWhileRunningIs409AndRunsAgainAfterItEnds() throws Exception {
        BlockingVNode v = new BlockingVNode(null);
        String h = openVNode(v);
        post(vnode(h, ApiPaths.INITIALIZE_RUNNING), null);
        assertEquals(202, quick(vnode(h, ApiPaths.RUN), null).status());
        assertTrue(v.entered.await(5, TimeUnit.SECONDS));

        RawHttp.Response again = quick(vnode(h, ApiPaths.RUN), null);
        assertEquals(409, again.status(), again.body());
        assertEquals(ErrorCodes.RUN_ACTIVE, again.error().code());
        assertEquals("A run is already active for this handle.", again.error().message());

        v.release.countDown();
        assertEquals(new RunStatus(RunStates.DONE, XMGEStatus.RUN_SUCCESS, false),
                awaitEnd(vnode(h, ApiPaths.RUN_STATUS)));
        assertEquals(1, v.runs.get(), "legacy Run calls after the rejected start");

        assertEquals(202, quick(vnode(h, ApiPaths.RUN), null).status());
        assertEquals(RunStates.DONE, awaitEnd(vnode(h, ApiPaths.RUN_STATUS)).state());
        assertEquals(2, v.runs.get());
    }

    @Test
    void exceptionInRunIsFailedMinusOneAndItsMessageIsNotWritten(CapturedOutput output) throws Exception {
        BlockingVNode v = new BlockingVNode(
                new IllegalStateException(SENTINEL, new IllegalArgumentException(SENTINEL_CAUSE)));
        String h = openVNode(v);
        post(vnode(h, ApiPaths.INITIALIZE_RUNNING), null);
        assertEquals(202, quick(vnode(h, ApiPaths.RUN), null).status());
        v.release.countDown();

        // 레거시 IsRunning은 true로 남습니다(D-8은 클라이언트 프록시가 다룹니다).
        assertEquals(new RunStatus(RunStates.FAILED, RunStates.FAILED_RESULT, true),
                awaitEnd(vnode(h, ApiPaths.RUN_STATUS)));
        // 실패 뒤 InitializeRunning은 상태를 IDLE로 되돌립니다.
        assertEquals(200, post(vnode(h, ApiPaths.INITIALIZE_RUNNING), null).status());
        assertEquals(RunStates.IDLE, status(vnode(h, ApiPaths.RUN_STATUS)).state());

        String written = String.join("\n", bodies) + "\n" + output;
        assertFalse(written.contains(SENTINEL), "exception message in responses or stdout/stderr");
        assertFalse(written.contains(SENTINEL_CAUSE), "cause message in responses or stdout/stderr");
        assertFalse(written.contains("at xmminer."), "stack trace in responses or stdout/stderr");
    }

    @Test
    void runOnAnUnknownOrOtherKindHandleIs404AndDoesNotRun() throws Exception {
        BlockingVNode v = new BlockingVNode(null);
        String h = openVNode(v);
        RawHttp.Response unknown = post(vnode("AAAAAAAAAAAAAAAAAAAAAA", ApiPaths.RUN), null);
        assertEquals(404, unknown.status(), unknown.body());
        RawHttp.Response other = post(ApiPaths.call(sessionId, ApiPaths.FTABLES, h, ApiPaths.RUN),
                new NameRequest("c"));
        assertEquals(404, other.status(), other.body());
        assertEquals(404, post(ApiPaths.call(sessionId, ApiPaths.FTABLES, h, ApiPaths.RUN_STATUS), null).status());
        Thread.sleep(100);
        assertEquals(0, v.runs.get(), "legacy Run calls on rejected handles");
        assertEquals(RunStates.IDLE, status(vnode(h, ApiPaths.RUN_STATUS)).state());
    }

    @Test
    void fTableRunPassesTheColumnName() throws Exception {
        RecordingFTable f = new RecordingFTable();
        TestLegacyFactory.fTables = () -> f;
        RawHttp.Response opened = post(ApiPaths.handles(sessionId, ApiPaths.FTABLES),
                new NodeOpenRequest("prj", "arc1"));
        assertEquals(201, opened.status(), opened.body());
        String h = JSON.readValue(opened.body(), HandleResponse.class).handle();
        String base = ApiPaths.handle(sessionId, ApiPaths.FTABLES, h) + "/";

        assertEquals(200, post(base + ApiPaths.INITIALIZE_RUNNING, null).status());
        assertEquals(202, quick(base + ApiPaths.RUN, new NameRequest("\"job\"")).status());
        RunStatus end = awaitEnd(base + ApiPaths.RUN_STATUS);
        assertEquals(RunStates.DONE, end.state());
        assertEquals(XMGEStatus.RUN_SUCCESS, end.result());
        assertEquals("\"job\"", f.column);
        assertEquals("described",
                JSON.readValue(post(base + ApiPaths.PB_DESCRIPTION, null).body(), StringValue.class).value());
        assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.FTABLES, h)).status());
    }

    private String openFTable(RecordingFTable f) throws IOException {
        TestLegacyFactory.fTables = () -> f;
        RawHttp.Response opened = post(ApiPaths.handles(sessionId, ApiPaths.FTABLES),
                new NodeOpenRequest("prj", "arc1"));
        assertEquals(201, opened.status(), opened.body());
        return JSON.readValue(opened.body(), HandleResponse.class).handle();
    }

    // 잠금 대기 시간을 넘긴 뒤 응답이 오기까지 허용하는 여유입니다(RawHttp 읽기 타임아웃 5초보다 짧게).
    private static final long BUSY_MARGIN_MILLIS = 2000;

    // SPEC-20261223-rest-table-vnode AC-9 (REQ-6, D-12)
    // 실행이 exclusive 잠금을 잡은 동안 다른 핸들의 exclusive 호출은 잠금 대기 시간 뒤 409 BUSY이고, 실행이 끝나 잠금이
    // 풀려도 그 거절된 호출은 서버에서 실행되지 않습니다. 잠금이 풀린 뒤의 같은 호출은 됩니다.
    @Test
    void exclusiveCallWhileARunHoldsTheLockIsBusyAndNeverRunsLater() throws Exception {
        BlockingVNode v = new BlockingVNode(null);
        String h = openVNode(v);
        RecordingFTable f = new RecordingFTable();
        String unique = ApiPaths.call(sessionId, ApiPaths.FTABLES, openFTable(f), ApiPaths.UNIQUE_VALUE_COUNT);
        String uniqueBody = JSON.writeValueAsString(new NameRequest("\"job\""));
        post(vnode(h, ApiPaths.INITIALIZE_RUNNING), null);
        assertEquals(202, quick(vnode(h, ApiPaths.RUN), null).status());
        long waitMillis = SessionRegistry.LOCK_WAIT.toMillis();
        try {
            assertTrue(v.entered.await(5, TimeUnit.SECONDS), "legacy Run started");
            long start = System.nanoTime();
            CompletableFuture<RawHttp.Response> call = CompletableFuture.supplyAsync(() -> {
                try {
                    return RawHttp.postJson(port, unique, uniqueBody);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            RawHttp.Response busy = assertDoesNotThrow(
                    () -> call.get(waitMillis + BUSY_MARGIN_MILLIS, TimeUnit.MILLISECONDS),
                    "exclusive call answered within the lock wait while Run held the lock");
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertEquals(409, busy.status(), busy.body());
            assertEquals(ErrorCodes.BUSY, busy.error().code());
            assertEquals("Server is busy.", busy.error().message());
            assertTrue(millis >= waitMillis - 100, "answered before the lock wait: " + millis + " ms");
        } finally {
            v.release.countDown();
        }
        assertEquals(RunStates.DONE, awaitEnd(vnode(h, ApiPaths.RUN_STATUS)).state());
        Thread.sleep(200);
        assertEquals(0, f.uniqueCalls.get(), "legacy calls of the rejected request after the lock was released");

        RawHttp.Response after = RawHttp.postJson(port, unique, uniqueBody);
        assertEquals(200, after.status(), after.body());
        assertEquals(1, f.uniqueCalls.get());
    }

    // SPEC-20261223-rest-table-vnode AC-9 (REQ-6, REQ-7, D-12)
    // 실행 작업 스레드는 요청 스레드가 아니라서 잠금 대기 시간이 지나도 잠금을 기다립니다. 다른 핸들의 실행이 잠금을
    // 오래 잡아도 두 번째 실행은 FAILED가 되지 않고, 잠금이 풀리면 끝까지 돕니다.
    @Test
    void runWorkerWaitsForTheLockBeyondTheLockWait() throws Exception {
        BlockingVNode first = new BlockingVNode(null);
        String h1 = openVNode(first);
        BlockingVNode second = new BlockingVNode(null);
        String h2 = openVNode(second);
        post(vnode(h1, ApiPaths.INITIALIZE_RUNNING), null);
        post(vnode(h2, ApiPaths.INITIALIZE_RUNNING), null);
        assertEquals(202, quick(vnode(h1, ApiPaths.RUN), null).status());
        try {
            assertTrue(first.entered.await(5, TimeUnit.SECONDS), "first legacy Run started");
            assertEquals(202, quick(vnode(h2, ApiPaths.RUN), null).status());
            Thread.sleep(SessionRegistry.LOCK_WAIT.toMillis() + 500);
            assertEquals(RunStates.RUNNING, status(vnode(h2, ApiPaths.RUN_STATUS)).state(),
                    "second run while the first holds the lock past the lock wait");
            assertEquals(0, second.runs.get(), "second legacy Run before the lock is free");
        } finally {
            first.release.countDown();
            second.release.countDown();
        }
        assertEquals(RunStates.DONE, awaitEnd(vnode(h1, ApiPaths.RUN_STATUS)).state());
        assertEquals(new RunStatus(RunStates.DONE, XMGEStatus.RUN_SUCCESS, false),
                awaitEnd(vnode(h2, ApiPaths.RUN_STATUS)));
        assertEquals(1, second.runs.get());
    }

    // F표도 실패 뒤 InitializeRunning이 상태를 IDLE로 되돌립니다(지난 FAILED가 새 진행 창을 바로 닫지 않게).
    @Test
    void fTableFailedRunIsResetByInitializeRunning(CapturedOutput output) throws Exception {
        RecordingFTable f = new RecordingFTable();
        f.failure = new IllegalStateException(SENTINEL);
        TestLegacyFactory.fTables = () -> f;
        RawHttp.Response opened = post(ApiPaths.handles(sessionId, ApiPaths.FTABLES),
                new NodeOpenRequest("prj", "arc1"));
        assertEquals(201, opened.status(), opened.body());
        String base = ApiPaths.handle(sessionId, ApiPaths.FTABLES,
                JSON.readValue(opened.body(), HandleResponse.class).handle()) + "/";

        assertEquals(200, post(base + ApiPaths.INITIALIZE_RUNNING, null).status());
        assertEquals(202, quick(base + ApiPaths.RUN, new NameRequest("\"job\"")).status());
        RunStatus failed = awaitEnd(base + ApiPaths.RUN_STATUS);
        assertEquals(RunStates.FAILED, failed.state());
        assertEquals(RunStates.FAILED_RESULT, failed.result());
        assertEquals(200, post(base + ApiPaths.INITIALIZE_RUNNING, null).status());
        assertEquals(RunStates.IDLE, status(base + ApiPaths.RUN_STATUS).state());
        assertFalse((String.join("\n", bodies) + "\n" + output).contains(SENTINEL), "exception message written");
    }
}
