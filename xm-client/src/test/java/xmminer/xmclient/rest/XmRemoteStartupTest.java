package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HealthResponse;
import xmminer.xmapi.LocalServer;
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

    // SPEC-20261223-rest-table-vnode AC-9 (REQ-2): 서버를 띄운 뒤 프레임 단계에서 예외가 나면(잘못된 언어 인자,
    // 프레임 생성자 예외) 서버를 멈추고 같은 영문 메시지로 종료 코드 1입니다. 예외 원문은 쓰지 않습니다.
    @Test
    void frameFailureAfterStartStopsTheServerAndExitsWithOne() {
        AtomicReference<String> url = new AtomicReference<>();
        XmRemote.Backend backend = new XmRemote.Backend(() -> TOKEN, t -> {
            url.set(XmServer.start(t));
            return url.get();
        }, XmServer::stop);

        String output = assertDoesNotThrow(() -> capture(() -> XmRemote.startThen(backend, exits::add, () -> {
            frames.incrementAndGet();
            throw new IllegalStateException(CAUSE + " " + TOKEN);
        })), "startThen with a failing frame factory");

        assertEquals(List.of(1), exits, "exit codes");
        assertEquals(1, frames.get(), "frame factory calls");
        assertTrue(output.contains(XmRemote.START_FAILED_MESSAGE), output);
        assertNoSecrets(output);
        assertNotNull(url.get());
        assertFalse(portOpen(url.get()), "server stopped after the frame failure");
        assertFalse(connected(), "connection after a frame failure");
    }

    // SPEC-20261223-rest-table-vnode AC-9 (D-13): 셧다운은 서버를 먼저 멈추고 그다음 클라이언트를 닫습니다.
    // 서버 정지 함수가 불릴 때 클라이언트가 아직 열려 있어 health를 부를 수 있어야 합니다.
    @Test
    void shutdownStopsTheServerBeforeClosingTheClient() {
        AtomicReference<String> url = new AtomicReference<>();
        AtomicReference<XmRemote.Connection> conn = new AtomicReference<>();
        List<String> clientAtStop = new ArrayList<>();
        XmRemote.Backend backend = new XmRemote.Backend(() -> TOKEN, t -> {
            url.set(XmServer.start(t));
            return url.get();
        }, () -> {
            try {
                conn.get().client().health();
                clientAtStop.add("open");
            } catch (RuntimeException e) {
                clientAtStop.add(e instanceof XmApiException x ? x.code() : e.getClass().getSimpleName());
            }
            XmServer.stop();
        });
        XmRemote.startThen(backend, exits::add, () -> conn.set(XmRemote.connection()));
        assertEquals(List.of(), exits, "exit codes");

        XmRemote.shutdown();
        assertEquals(List.of("open"), clientAtStop, "client state when the server stop ran");
        assertFalse(portOpen(url.get()), "port closed after shutdown");
    }

    // SPEC-20261225-rest-cutover AC-3 (REQ-3): 앱이 쓰는 백엔드는 ServiceLoader로 찾은 로컬 서버를 띄웁니다.
    @Test
    void embeddedBackendStartsTheRegisteredLocalServer() {
        XmRemote.Backend backend = XmRemote.Backend.embedded(XmRemote.class.getClassLoader());

        String output = capture(() -> XmRemote.startThen(backend, exits::add, () -> {
            frames.incrementAndGet();
            assertEquals(new HealthResponse("UP", ApiPaths.API_VERSION),
                    XmRemote.connection().client().health());
        }));

        assertEquals(List.of(), exits, output);
        assertEquals(1, frames.get(), "frame factory calls");
    }

    // ServiceLoader의 설정 파일만 바꾼 클래스 로더입니다. providers가 null이면 등록이 하나도 없습니다.
    private static ClassLoader servicesLoader(Path dir, String providers) throws IOException {
        String resource = "META-INF/services/" + LocalServer.class.getName();
        List<URL> urls = new ArrayList<>();
        if (providers != null) {
            Path file = Files.writeString(dir.resolve("services"), providers);
            urls.add(file.toUri().toURL());
        }
        return new ClassLoader(XmRemoteStartupTest.class.getClassLoader()) {
            @Override
            public Enumeration<URL> getResources(String name) throws IOException {
                return name.equals(resource) ? Collections.enumeration(urls) : super.getResources(name);
            }
        };
    }

    private void assertStartFails(ClassLoader loader, String... hidden) {
        String output = assertDoesNotThrow(() -> capture(() -> XmRemote.startThen(
                XmRemote.Backend.embedded(loader), exits::add, frames::incrementAndGet)));

        assertEquals(List.of(1), exits, "exit codes");
        assertEquals(0, frames.get(), "frame factory calls");
        // 출력은 로그 한 줄뿐입니다. 앞의 시각만 빼고 전체를 비교합니다.
        assertEquals("ERROR XmRemote - " + XmRemote.START_FAILED_MESSAGE + System.lineSeparator(),
                output.replaceFirst("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3} ", ""));
        for (String text : hidden) {
            assertFalse(output.contains(text), "cause in stdout/stderr");
        }
        assertFalse(connected(), "connection after a failed start");
    }

    // SPEC-20261225-rest-cutover AC-4 (REQ-4): 등록된 구현이 없습니다.
    @Test
    void missingLocalServerExitsWithOne(@TempDir Path tmp) throws IOException {
        assertStartFails(servicesLoader(tmp, null));
    }

    // SPEC-20261225-rest-cutover AC-4 (REQ-4): 등록한 클래스를 찾지 못합니다(ServiceConfigurationError).
    @Test
    void unloadableLocalServerExitsWithOne(@TempDir Path tmp) throws IOException {
        String name = "xmminer.xmclient.rest.NoSuchLocalServer";
        assertStartFails(servicesLoader(tmp, name), name);
    }

    // SPEC-20261225-rest-cutover AC-4 (REQ-4): 구현의 생성자가 던집니다(ServiceConfigurationError).
    @Test
    void throwingLocalServerConstructorExitsWithOne(@TempDir Path tmp) throws IOException {
        BrokenLocalServer.constructed = 0;
        assertStartFails(servicesLoader(tmp, BrokenLocalServer.class.getName()), BrokenLocalServer.CAUSE);
        assertEquals(1, BrokenLocalServer.constructed, "constructor calls");
    }

    // SPEC-20261225-rest-cutover AC-4 (REQ-4): 구현의 시작이 링크 오류를 던집니다(서버 라이브러리 누락).
    @Test
    void localServerLinkageErrorExitsWithOne(@TempDir Path tmp) throws IOException {
        assertStartFails(servicesLoader(tmp, UnlinkableLocalServer.class.getName()), UnlinkableLocalServer.CAUSE);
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
