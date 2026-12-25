package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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
import xmminer.xmapi.OutputRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.XNodeFileInfoDto;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FileNodeDtos;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// SPEC-20261224-rest-file-xnode AC-3 (REQ-6, REQ-7, REQ-8, D-3, D-4)
// 추출 시작은 레거시 extract가 막혀 있어도 1초 안에 202이고, 실행 중 진행률·중지·상태는 1초 안에 답합니다. 진행률은
// 실행 중 94 이하, 끝난 뒤 100입니다. 202 전에 새 Keeper를 두고, 두 번째 시작은 409 RUN_ACTIVE, 예외는 FAILED이며
// 메시지가 나오지 않습니다. 추출이 exclusive 잠금을 잡은 동안 다른 핸들의 exclusive 호출은 잠금 대기 시간 뒤 409 BUSY입니다.
@ExtendWith(OutputCaptureExtension.class)
class FileNodeRunEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    static final String SENTINEL = "XM_SENTINEL_EXTRACT_EXCEPTION_61";
    static final String SENTINEL_CAUSE = "XM_SENTINEL_EXTRACT_CAUSE_62";

    private static final long QUICK_MILLIS = 1000;
    // 잠금 대기 시간을 넘긴 뒤 응답이 오기까지 허용하는 여유입니다(RawHttp 읽기 타임아웃 5초보다 짧게).
    private static final long BUSY_MARGIN_MILLIS = 2000;

    // 풀어 주거나 중지할 때까지 extract가 막히는 파일 X노드입니다. 파일을 읽지 않습니다.
    static final class BlockingXNodeFile extends XMBXNodeFile {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger extracts = new AtomicInteger();
        final AtomicInteger infos = new AtomicInteger();
        final RuntimeException failure;
        volatile int legacyRate = 99;
        volatile Keeper keeperAtExtract;
        volatile int outputId;
        volatile boolean daemon;

        BlockingXNodeFile(RuntimeException failure) {
            this.failure = failure;
        }

        @Override
        public void setProjectInfo(FilePath prj) {
        }

        @Override
        public void setAllInfo(xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo info) {
            infos.incrementAndGet();
            super.setAllInfo(info);
        }

        @Override
        public String[] getAvailablePatterns() {
            return new String[] {"p"};
        }

        @Override
        public void extract(int id) {
            extracts.incrementAndGet();
            outputId = id;
            keeperAtExtract = keeper;
            daemon = Thread.currentThread().isDaemon();
            entered.countDown();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            try {
                while (keeper.keepRunning() && !release.await(10, TimeUnit.MILLISECONDS)
                        && System.nanoTime() < deadline) {
                    // 중지(keeper.setState(false))나 release를 기다립니다.
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        public int getProcessedRate() {
            return legacyRate;
        }
    }

    private static int port;
    private String sessionId;
    private FileNodeHome home;
    private final List<String> bodies = new ArrayList<>();
    private final List<BlockingXNodeFile> blocking = new ArrayList<>();
    private final List<String> handles = new ArrayList<>();

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession(@TempDir Path tmp) throws Exception {
        home = new FileNodeHome(tmp);
        home.copySample("cosmetic.csv");
        TestLegacyFactory.reset();
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    // 감사 N4: 테스트 하나가 실패해도 막힌 추출을 풀고 실행이 끝나기를 기다린 뒤 세션을 닫습니다. 그러지 않으면 작업 스레드가
    // 전역 exclusive 잠금을 잡은 채 남아 다음 테스트가 409 BUSY로 잇달아 실패합니다.
    @AfterEach
    void closeSession() throws Exception {
        try {
            for (BlockingXNodeFile b : blocking) {
                b.release.countDown();
            }
            for (String h : handles) {
                awaitEndQuietly(h);
            }
        } finally {
            blocking.clear();
            handles.clear();
            RawHttp.delete(port, ApiPaths.session(sessionId));
            TestLegacyFactory.reset();
            home.close();
        }
    }

    // 정리용: 어서션 없이 RUNNING이 아닐 때까지 기다립니다(최대 10초).
    private void awaitEndQuietly(String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            RawHttp.Response r = RawHttp.exchange(port, RawHttp.head("POST", call(handle, ApiPaths.RUN_STATUS),
                    RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
            if (r.status() != 200 || !RunStates.RUNNING.equals(JSON.readValue(r.body(), RunStatus.class).state())) {
                return;
            }
            Thread.sleep(20);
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

    private String open(XMBXNodeFile node) throws IOException {
        TestLegacyFactory.xNodeFiles = () -> node;
        RawHttp.Response r = post(ApiPaths.handles(sessionId, ApiPaths.XNODEFILES), new NameRequest("prj"));
        assertEquals(201, r.status(), r.body());
        String h = JSON.readValue(r.body(), HandleResponse.class).handle();
        handles.add(h);
        if (node instanceof BlockingXNodeFile b) {
            blocking.add(b);
        }
        return h;
    }

    private String call(String handle, String method) {
        return ApiPaths.call(sessionId, ApiPaths.XNODEFILES, handle, method);
    }

    private static OutputRequest output(int id) {
        XNodeFileInfoDto info = FileNodeDtos.toDto(FileNodeEndpointTest.info(FileNodeEndpointTest.cosmetic()));
        return new OutputRequest(info, id);
    }

    private RunStatus status(String handle) throws IOException {
        RawHttp.Response r = post(call(handle, ApiPaths.RUN_STATUS), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), RunStatus.class);
    }

    private int rate(String handle) throws IOException {
        RawHttp.Response r = quick(call(handle, ApiPaths.PROCESSED_RATE), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), IntValue.class).value();
    }

    // RUNNING이 아닐 때까지 기다립니다(최대 10초).
    private RunStatus awaitEnd(String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        RunStatus s = status(handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = status(handle);
        }
        return s;
    }

    @Test
    void runStartsAt202AndRateStopAndStatusAnswerWhileExtractBlocks() throws Exception {
        BlockingXNodeFile x = new BlockingXNodeFile(null);
        String h = open(x);
        Keeper old = new Keeper();
        old.setState(false);
        x.keeper = old;

        RawHttp.Response started = quick(call(h, ApiPaths.RUN), output(3));
        assertEquals(202, started.status(), started.body());
        assertEquals(RunStates.RUNNING, JSON.readValue(started.body(), RunStatus.class).state());
        assertNotSame(old, x.keeper, "a new Keeper before 202");
        assertTrue(x.entered.await(5, TimeUnit.SECONDS), "legacy extract started");
        assertNotNull(x.keeperAtExtract);
        assertNotSame(old, x.keeperAtExtract, "extract ran with the new Keeper");
        assertEquals(3, x.outputId);
        assertEquals(1, x.infos.get(), "setAllInfo before extract");

        // 실행 중 진행률은 레거시 값과 94 중 작은 값입니다(REQ-8, D-4).
        x.legacyRate = 99;
        assertEquals(94, rate(h));
        x.legacyRate = 94;
        assertEquals(94, rate(h));
        x.legacyRate = 95;
        assertEquals(94, rate(h));
        x.legacyRate = 37;
        assertEquals(37, rate(h));
        RawHttp.Response running = quick(call(h, ApiPaths.RUN_STATUS), null);
        assertEquals(RunStates.RUNNING, JSON.readValue(running.body(), RunStatus.class).state());
        assertEquals(204, quick(call(h, ApiPaths.STOP_RUNNING), null).status());

        RunStatus end = awaitEnd(h);
        assertEquals(RunStates.DONE, end.state());
        assertFalse(x.keeperAtExtract.keepRunning(), "Keeper stopped after extract");
        // 끝난 뒤에는 레거시 값과 상관없이 100입니다.
        assertEquals(100, rate(h));
        assertTrue(x.daemon, "worker thread is a daemon thread");
        assertEquals(1, x.extracts.get());
    }

    @Test
    void finishedRunWithoutStopIsDoneAndRate100() throws Exception {
        BlockingXNodeFile x = new BlockingXNodeFile(null);
        String h = open(x);
        x.legacyRate = 12;
        assertEquals(202, quick(call(h, ApiPaths.RUN), output(1)).status());
        assertTrue(x.entered.await(5, TimeUnit.SECONDS));
        assertEquals(12, rate(h));
        x.release.countDown();
        assertEquals(RunStates.DONE, awaitEnd(h).state());
        assertEquals(100, rate(h));
        assertFalse(x.keeper.keepRunning(), "keeper.setState(false) after extract");
    }

    @Test
    void secondRunWhileRunningIs409AndKeepsTheRunningKeeper() throws Exception {
        BlockingXNodeFile x = new BlockingXNodeFile(null);
        String h = open(x);
        assertEquals(202, quick(call(h, ApiPaths.RUN), output(1)).status());
        assertTrue(x.entered.await(5, TimeUnit.SECONDS));
        Keeper running = x.keeper;

        RawHttp.Response again = quick(call(h, ApiPaths.RUN), output(1));
        assertEquals(409, again.status(), again.body());
        assertEquals(ErrorCodes.RUN_ACTIVE, again.error().code());
        assertSame(running, x.keeper, "Keeper replaced by the rejected start");

        x.release.countDown();
        assertEquals(RunStates.DONE, awaitEnd(h).state());
        assertEquals(1, x.extracts.get(), "legacy extract calls after the rejected start");
        assertEquals(202, quick(call(h, ApiPaths.RUN), output(1)).status());
        assertEquals(RunStates.DONE, awaitEnd(h).state());
        assertEquals(2, x.extracts.get());
    }

    @Test
    void exceptionInExtractIsFailedAndItsMessageIsNotWritten(CapturedOutput output) throws Exception {
        BlockingXNodeFile x = new BlockingXNodeFile(
                new IllegalStateException(SENTINEL, new IllegalArgumentException(SENTINEL_CAUSE)));
        String h = open(x);
        x.legacyRate = 40;
        assertEquals(202, quick(call(h, ApiPaths.RUN), output(1)).status());
        x.release.countDown();

        RunStatus end = awaitEnd(h);
        assertEquals(RunStates.FAILED, end.state());
        assertEquals(RunStates.FAILED_RESULT, end.result());
        assertEquals(100, rate(h), "rate after FAILED");

        String written = String.join("\n", bodies) + "\n" + output;
        assertFalse(written.contains(SENTINEL), "exception message in responses or stdout/stderr");
        assertFalse(written.contains(SENTINEL_CAUSE), "cause message in responses or stdout/stderr");
        assertFalse(written.contains("at xmminer."), "stack trace in responses or stdout/stderr");
    }

    // 추출이 exclusive 잠금을 잡은 동안 다른 핸들의 exclusive 호출은 잠금 대기 시간 뒤 409 BUSY입니다(C8a D-12).
    @Test
    void exclusiveCallOfAnotherHandleWhileExtractRunsIsBusy() throws Exception {
        BlockingXNodeFile x = new BlockingXNodeFile(null);
        String h = open(x);
        BlockingXNodeFile other = new BlockingXNodeFile(null);
        String h2 = open(other);
        assertEquals(202, quick(call(h, ApiPaths.RUN), output(1)).status());
        long waitMillis = SessionRegistry.LOCK_WAIT.toMillis();
        try {
            assertTrue(x.entered.await(5, TimeUnit.SECONDS), "legacy extract started");
            long start = System.nanoTime();
            CompletableFuture<RawHttp.Response> busyCall = CompletableFuture.supplyAsync(() -> {
                try {
                    return RawHttp.exchange(port, RawHttp.head("POST", call(h2, ApiPaths.DATE_PATTERNS),
                            RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            RawHttp.Response busy = assertDoesNotThrow(
                    () -> busyCall.get(waitMillis + BUSY_MARGIN_MILLIS, TimeUnit.MILLISECONDS),
                    "exclusive call answered within the lock wait while extract held the lock");
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertEquals(409, busy.status(), busy.body());
            assertEquals(ErrorCodes.BUSY, busy.error().code());
            assertTrue(millis >= waitMillis - 100, "answered before the lock wait: " + millis + " ms");
        } finally {
            x.release.countDown();
        }
        assertEquals(RunStates.DONE, awaitEnd(h).state());
        assertEquals(200, post(call(h2, ApiPaths.DATE_PATTERNS), null).status());
    }

    // 감사 N9: Keeper가 아직 없으면 진행률은 레거시 getProcessedRate를 부르지 않습니다. 레거시는 keeper가 null이면 새
    // Keeper를 만들어 실행 시작이 202 전에 둔 Keeper와 겨룰 수 있습니다. 값은 새 Keeper의 값과 같습니다.
    @Test
    void rateBeforeAnyKeeperDoesNotCreateOne() throws Exception {
        XMBXNodeFile x = new XMBXNodeFile() {
            @Override
            public void setProjectInfo(FilePath prj) {
            }
        };
        String h = open(x);
        assertEquals(new Keeper().getRate(), rate(h));
        assertNull(x.keeper, "processed-rate created a Keeper");
        assertEquals(RunStates.IDLE, status(h).state());
    }

    @Test
    void runOnAnUnknownOrOtherKindHandleIs404AndDoesNotExtract() throws Exception {
        BlockingXNodeFile x = new BlockingXNodeFile(null);
        String h = open(x);
        assertEquals(404, post(call("AAAAAAAAAAAAAAAAAAAAAA", ApiPaths.RUN), output(1)).status());
        assertEquals(404, post(ApiPaths.call(sessionId, ApiPaths.VNODES, h, ApiPaths.RUN), null).status());
        Thread.sleep(100);
        assertEquals(0, x.extracts.get());
        assertEquals(RunStates.IDLE, status(h).state());
    }
}
