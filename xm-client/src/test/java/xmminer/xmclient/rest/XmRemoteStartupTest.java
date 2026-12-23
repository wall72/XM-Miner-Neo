package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HealthResponse;
import xmminer.xmserver.rest.XmServer;

// SPEC-20261223-rest-table-vnode AC-1 (REQ-1, REQ-2)
// 시작은 서버를 띄우고 세션을 연 뒤에만 프레임을 만들고, 실패하면 토큰과 원인 없이 영문 메시지를 쓰고 종료 코드 1로
// 끝냅니다. 종료 함수와 프레임 팩토리는 테스트가 넣습니다(System.exit를 부르지 않음).
class XmRemoteStartupTest {

    // 테스트 전용 센티널 토큰과 원인 메시지(실제 값이 아님).
    private static final String TOKEN = sentinel("XM_SENTINEL_REMOTE_TOKEN_0123456789abcd");
    private static final String OTHER_TOKEN = sentinel("XM_SENTINEL_REMOTE_OTHER_0123456789abcd");
    private static final String CAUSE = "XM_SENTINEL_START_CAUSE_61";

    private final List<Integer> exits = new ArrayList<>();
    private final AtomicInteger frames = new AtomicInteger();

    static String sentinel(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.US_ASCII));
    }

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        XmServer.stop();
    }

    // 실행하는 동안의 stdout과 stderr를 모아 돌려줍니다.
    private static String capture(Runnable action) {
        PrintStream out = System.out;
        PrintStream err = System.err;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream both = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        System.setOut(both);
        System.setErr(both);
        try {
            action.run();
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static boolean connected() {
        try {
            return XmRemote.connection() != null;
        } catch (XmApiException e) {
            return false;
        }
    }

    private static boolean portOpen(String baseUrl) {
        int port = Integer.parseInt(baseUrl.substring(baseUrl.lastIndexOf(':') + 1));
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static void assertNoSecrets(String output) {
        assertFalse(output.contains(TOKEN), "token in stdout/stderr");
        assertFalse(output.contains(OTHER_TOKEN), "server token in stdout/stderr");
        assertFalse(output.contains(CAUSE), "cause in stdout/stderr");
    }

    @Test
    void startOpensServerAndSessionBeforeTheFrame() {
        AtomicReference<String> url = new AtomicReference<>();
        List<Boolean> connectedAtFrame = new ArrayList<>();
        XmRemote.Backend backend = new XmRemote.Backend(() -> TOKEN, t -> {
            url.set(XmServer.start(t));
            return url.get();
        }, XmServer::stop);

        String output = capture(() -> XmRemote.startThen(backend, exits::add, () -> {
            frames.incrementAndGet();
            connectedAtFrame.add(connected());
        }));

        assertEquals(List.of(), exits, "exit codes");
        assertEquals(1, frames.get(), "frame factory calls");
        assertEquals(List.of(true), connectedAtFrame, "connected when the frame is made");
        assertTrue(connected(), "connection after start");
        XmRemote.Connection c = XmRemote.connection();
        assertEquals(new HealthResponse("UP", ApiPaths.API_VERSION), c.client().health());
        assertNotNull(c.sessionId());
        assertTrue(c.sessionId().matches("[A-Za-z0-9_-]{22,}"), "session id shape");
        assertNoSecrets(output);

        assertNotNull(url.get());
        assertTrue(portOpen(url.get()), "port open while running");
        XmRemote.shutdown();
        assertFalse(portOpen(url.get()), "port closed after stop");
        XmApiException gone = assertThrows(XmApiException.class, XmRemote::connection);
        assertEquals(ErrorCodes.UNAVAILABLE, gone.code());
    }

    @Test
    void serverStartFailureExitsWithOneWithoutFrameTokenOrCause() {
        AtomicInteger stops = new AtomicInteger();
        XmRemote.Backend backend = new XmRemote.Backend(() -> TOKEN, t -> {
            throw new IllegalStateException(CAUSE + " " + t);
        }, stops::incrementAndGet);

        String output = capture(() -> XmRemote.startThen(backend, exits::add, frames::incrementAndGet));

        assertEquals(List.of(1), exits, "exit codes");
        assertEquals(0, frames.get(), "frame factory calls");
        assertTrue(output.contains(XmRemote.START_FAILED_MESSAGE), output);
        assertEquals("XM-Miner could not start its local server.", XmRemote.START_FAILED_MESSAGE);
        assertNoSecrets(output);
        assertFalse(connected(), "connection after a failed start");
    }

    @Test
    void sessionFailureStopsTheServerAndExitsWithOne() {
        AtomicReference<String> url = new AtomicReference<>();
        // 서버는 다른 토큰으로 뜨므로 세션 열기가 401로 실패합니다.
        XmRemote.Backend backend = new XmRemote.Backend(() -> TOKEN, t -> {
            url.set(XmServer.start(OTHER_TOKEN));
            return url.get();
        }, XmServer::stop);

        String output = capture(() -> XmRemote.startThen(backend, exits::add, frames::incrementAndGet));

        assertEquals(List.of(1), exits, "exit codes");
        assertEquals(0, frames.get(), "frame factory calls");
        assertTrue(output.contains(XmRemote.START_FAILED_MESSAGE), output);
        assertNoSecrets(output);
        assertNotNull(url.get());
        assertFalse(portOpen(url.get()), "server stopped after the session failure");
        assertFalse(connected(), "connection after a failed session");
    }
}
