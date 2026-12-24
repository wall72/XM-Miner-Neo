package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmlib.XMGEStatus;

// SPEC-20261223-rest-table-vnode AC-5 (REQ-10, D-8)
// 프록시 Run이 돌아오기 전에는 원격 실행이 끝났어도 IsRunning이 true입니다(레거시 진행 스레드가 m_retRun을 읽기 전에
// 창을 닫지 않게 함). 원격 상태가 FAILED이면 Run은 -1이고 그 뒤 IsRunning은 false입니다(레거시 IsRunning이 true로
// 남아도 진행 루프가 끝남).
class RemoteRunTest {

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_RUN_TOKEN_0123456789abcdefg".getBytes(StandardCharsets.US_ASCII));

    private static final Map<String, String> VNODE_TYPES = Map.of("\"ID\"", "INTEGER", "\"age\"", "INTEGER",
            "\"visit\"", "FLOAT", "\"sending_mail\"", "INTEGER");

    private HttpServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.stop(0);
        }
    }

    private static void startEmbedded() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    @Test
    void proxiesNeedTheLocalServer() {
        XmApiException e = assertThrows(XmApiException.class, () -> new RemoteDialogVNode().Initialize("p", "a"));
        assertEquals(ErrorCodes.UNAVAILABLE, e.code());
        assertThrows(XmApiException.class, () -> new RemoteCorbaFTable().Initialize("p", "a"));
        assertThrows(XmApiException.class, () -> new RemoteCorbaTable().Initialize("/x/", "p", "a", 1));
    }

    @Test
    void isRunningStaysTrueAfterTheRemoteRunEndsUntilRunReturns(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            assertTrue(home.extract("prj", "cosmetic.csv", VNODE_TYPES) > 0);

            RemoteDialogVNode v = new RemoteDialogVNode();
            assertEquals(0, v.Initialize("prj", "arc1"));
            assertEquals(0, v.InitializeRunning());
            assertTrue(v.IsRunning(), "V-node IsRunning after InitializeRunning, before Run");
            List<Boolean> seen = new ArrayList<>();
            v.run.remoteEnded = () -> seen.add(v.IsRunning());
            assertEquals(XMGEStatus.RUN_SUCCESS, v.Run());
            assertEquals(List.of(true), seen, "V-node IsRunning after the remote run ended, before Run returned");
            assertFalse(v.IsRunning(), "V-node IsRunning after Run returned");
            v.FinalizeRunning();
            v.Finalize();

            RemoteCorbaFTable f = new RemoteCorbaFTable();
            assertEquals(0, f.Initialize("prj", "arc1"));
            assertEquals(0, f.InitializeRunning());
            assertTrue(f.IsRunning(), "F-table IsRunning after InitializeRunning, before Run");
            List<Boolean> fSeen = new ArrayList<>();
            f.run.remoteEnded = () -> fSeen.add(f.IsRunning());
            assertEquals(XMGEStatus.RUN_SUCCESS, f.Run("\"job\""));
            assertEquals(List.of(true), fSeen, "F-table IsRunning after the remote run ended, before Run returned");
            assertFalse(f.IsRunning(), "F-table IsRunning after Run returned");
            f.Finalize();
        }
    }

    private static final String RUNNING_STATUS = "{\"state\":\"" + RunStates.RUNNING
            + "\",\"result\":0,\"running\":true}";

    // 레거시 Run이 예외로 끝난 서버를 흉내 냅니다: 실행 뒤 상태는 FAILED·-1이고 레거시 IsRunning은 true로 남습니다.
    private String startFakeServer() throws IOException {
        return startFakeServer(n -> "{\"state\":\"" + RunStates.FAILED + "\",\"result\":-1,\"running\":true}");
    }

    // 실행 뒤 n번째(1부터) 상태 조회의 응답 본문을 statusAfterRun이 정합니다.
    private String startFakeServer(IntFunction<String> statusAfterRun) throws IOException {
        AtomicBoolean ran = new AtomicBoolean();
        AtomicInteger polls = new AtomicInteger();
        fake = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        fake.createContext("/", ex -> {
            ex.getRequestBody().readAllBytes();
            String p = ex.getRequestURI().getPath();
            if (p.equals(ApiPaths.SESSIONS)) {
                reply(ex, 201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}");
            } else if ("DELETE".equals(ex.getRequestMethod())) {
                reply(ex, 204, null);
            } else if (p.endsWith("/" + ApiPaths.VNODES) || p.endsWith("/" + ApiPaths.FTABLES)) {
                reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            } else if (p.endsWith("/" + ApiPaths.INITIALIZE_RUNNING)) {
                ran.set(false);
                reply(ex, 200, "{\"value\":0}");
            } else if (p.endsWith("/" + ApiPaths.RUN)) {
                ran.set(true);
                polls.set(0);
                reply(ex, 202, RUNNING_STATUS);
            } else if (p.endsWith("/" + ApiPaths.RUN_STATUS)) {
                reply(ex, 200, ran.get()
                        ? statusAfterRun.apply(polls.incrementAndGet())
                        : "{\"state\":\"" + RunStates.IDLE + "\",\"result\":0,\"running\":true}");
            } else {
                reply(ex, 404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}");
            }
        });
        fake.start();
        return "http://127.0.0.1:" + fake.getAddress().getPort();
    }

    private static void reply(HttpExchange ex, int status, String body) throws IOException {
        if (body == null) {
            ex.sendResponseHeaders(status, -1);
            ex.close();
            return;
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void connectTo(String url) {
        XmRemote.startThen(new XmRemote.Backend(() -> TOKEN, t -> url, () -> { }), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    // SPEC-20261223-rest-table-vnode AC-9 (D-14): 폴링 간격은 0이 아니고 POLL_START_MILLIS에서 두 배씩 늘어
    // POLL_MAX_MILLIS에서 멈춥니다.
    @Test
    void pollingIntervalStartsAboveZeroAndBacksOffToTheCap() throws IOException {
        int runningPolls = 5;
        connectTo(startFakeServer(n -> n <= runningPolls ? RUNNING_STATUS
                : "{\"state\":\"" + RunStates.DONE + "\",\"result\":3,\"running\":false}"));
        RemoteDialogVNode v = new RemoteDialogVNode();
        assertEquals(0, v.Initialize("prj", "arc1"));
        List<Long> sleeps = new ArrayList<>();
        v.run.sleeper = sleeps::add;

        assertEquals(3, v.Run());

        assertTrue(RemoteRun.POLL_START_MILLIS > 0, "first interval");
        assertTrue(RemoteRun.POLL_MAX_MILLIS > RemoteRun.POLL_START_MILLIS, "cap above the first interval");
        List<Long> expected = new ArrayList<>();
        long next = RemoteRun.POLL_START_MILLIS;
        for (int i = 0; i <= runningPolls; i++) {
            expected.add(next);
            next = Math.min(next * 2, RemoteRun.POLL_MAX_MILLIS);
        }
        assertEquals(RemoteRun.POLL_MAX_MILLIS, expected.get(expected.size() - 1), "the sequence reaches the cap");
        assertEquals(expected, sleeps, "poll intervals");
        v.Finalize();
    }

    // SPEC-20261223-rest-table-vnode AC-9 (D-14): 실행 중 서버가 멈추면 프록시 Run은 -1을 돌려주고, 그 뒤 IsRunning은
    // 예외 없이 false입니다(레거시 진행 스레드가 창을 닫음).
    @Test
    void serverStopMidRunReturnsMinusOneAndIsRunningIsFalse() throws IOException {
        connectTo(startFakeServer(n -> RUNNING_STATUS));
        RemoteDialogVNode v = new RemoteDialogVNode();
        assertEquals(0, v.Initialize("prj", "arc1"));
        assertEquals(0, v.InitializeRunning());
        AtomicInteger sleeps = new AtomicInteger();
        v.run.sleeper = millis -> {
            if (sleeps.incrementAndGet() == 2) {
                fake.stop(0);
            }
        };

        int result = assertTimeoutPreemptively(Duration.ofSeconds(10),
                () -> assertDoesNotThrow(() -> v.Run(), "Run after the server stopped"));
        assertEquals(RunStates.FAILED_RESULT, result);
        assertFalse(assertDoesNotThrow(() -> v.IsRunning(), "IsRunning after the server stopped"),
                "IsRunning after the server stopped");
        fake = null;
    }

    // SPEC-20261223-rest-table-vnode AC-9 (D-14): Run 전이라도 서버에 닿지 않으면 IsRunning은 예외 없이 false입니다.
    @Test
    void isRunningIsFalseWhenTheServerIsUnreachable() throws IOException {
        connectTo(startFakeServer(n -> RUNNING_STATUS));
        RemoteDialogVNode v = new RemoteDialogVNode();
        assertEquals(0, v.Initialize("prj", "arc1"));
        assertEquals(0, v.InitializeRunning());
        assertTrue(v.IsRunning(), "IsRunning while the server answers");
        fake.stop(0);
        fake = null;
        assertFalse(assertDoesNotThrow(() -> v.IsRunning(), "IsRunning with the server stopped"),
                "IsRunning with the server stopped");
    }

    // SPEC-20261223-rest-table-vnode AC-9 (D-14): 폴링 중 인터럽트가 오면 Run은 기다리기를 그만두고 -1을 돌려주며
    // 인터럽트 상태를 되돌립니다. 그 뒤 IsRunning은 false입니다.
    @Test
    void interruptWhilePollingReturnsMinusOneAndRestoresTheFlag() throws IOException {
        connectTo(startFakeServer(n -> RUNNING_STATUS));
        RemoteDialogVNode v = new RemoteDialogVNode();
        assertEquals(0, v.Initialize("prj", "arc1"));
        AtomicInteger sleeps = new AtomicInteger();
        v.run.sleeper = millis -> {
            if (sleeps.incrementAndGet() == 1) {
                throw new InterruptedException();
            }
            Thread.sleep(millis);
        };

        boolean[] flag = new boolean[1];
        int result = assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            int r = v.Run();
            flag[0] = Thread.interrupted();
            return r;
        }, "Run after an interrupt while polling");
        assertEquals(RunStates.FAILED_RESULT, result);
        assertTrue(flag[0], "interrupt flag restored");
        assertFalse(v.IsRunning(), "IsRunning after an interrupted Run");
        v.Finalize();
    }

    @Test
    void failedRemoteRunReturnsMinusOneAndThenIsRunningIsFalse() throws IOException {
        connectTo(startFakeServer());

        RemoteDialogVNode v = new RemoteDialogVNode();
        assertEquals(0, v.Initialize("prj", "arc1"));
        assertEquals(0, v.InitializeRunning());
        assertTrue(v.IsRunning(), "IsRunning before Run");
        assertEquals(RunStates.FAILED_RESULT, v.Run());
        assertFalse(v.IsRunning(), "V-node IsRunning after a FAILED run although legacy IsRunning stays true");
        v.Finalize();

        RemoteCorbaFTable f = new RemoteCorbaFTable();
        assertEquals(0, f.Initialize("prj", "arc1"));
        assertEquals(0, f.InitializeRunning());
        assertEquals(RunStates.FAILED_RESULT, f.Run("\"job\""));
        assertFalse(f.IsRunning(), "F-table IsRunning after a FAILED run");
        f.Finalize();
    }
}
