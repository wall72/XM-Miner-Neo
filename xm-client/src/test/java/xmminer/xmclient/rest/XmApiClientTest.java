package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.XMText;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HealthResponse;
import xmminer.xmapi.SessionResponse;
import xmminer.xmserver.rest.XmServer;

// SPEC-20261223-rest-foundation AC-8
// 2xx는 xm-api 타입으로, 2xx가 아니면 상태와 code를 담은 XmApiException으로, 연결 문제는 UNAVAILABLE로 돌려줍니다.
class XmApiClientTest {

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = sentinel("XM_SENTINEL_CLIENT_TOKEN_0123456789ab");
    private static final String WRONG_TOKEN = sentinel("XM_SENTINEL_CLIENT_WRONG_0123456789ab");

    private static String baseUrl;

    static String sentinel(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.US_ASCII));
    }

    @BeforeAll
    static void startServer() {
        baseUrl = XmServer.start(TOKEN);
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    private static void assertUnavailable(XmApiException e) {
        assertEquals(ErrorCodes.UNAVAILABLE, e.code());
        assertEquals(0, e.status());
        assertFalse(String.valueOf(e.getMessage()).contains(TOKEN));
    }

    @Test
    void healthSucceedsAgainstEmbeddedServer() {
        try (XmApiClient client = new XmApiClient(baseUrl, TOKEN)) {
            assertEquals(new HealthResponse("UP", ApiPaths.API_VERSION), client.health());
        }
    }

    @Test
    void wrongTokenIs401Unauthorized() {
        try (XmApiClient client = new XmApiClient(baseUrl, WRONG_TOKEN)) {
            XmApiException e = assertThrows(XmApiException.class, client::health);
            assertEquals(401, e.status());
            assertEquals(ErrorCodes.UNAUTHORIZED, e.code());
            assertFalse(String.valueOf(e.getMessage()).contains(WRONG_TOKEN));
        }
    }

    // SPEC-20261231-ui-language-server AC-3 (REQ-1): 요청마다 지금의 실행 언어를 보냅니다.
    @Test
    void everyRequestCarriesTheSelectedLanguage() throws Exception {
        List<String> seen = new CopyOnWriteArrayList<>();
        HttpServer capture = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        capture.createContext("/", exchange -> {
            seen.add(String.valueOf(exchange.getRequestHeaders().getFirst(ApiHeaders.LANGUAGE)));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        capture.start();
        try (XmApiClient client = new XmApiClient("http://127.0.0.1:" + capture.getAddress().getPort(), TOKEN)) {
            XMText.setLanguage(0);
            client.closeSession("a");
            XMText.setLanguage(1);
            client.closeSession("b");
            client.delete(ApiPaths.HEALTH, Duration.ofSeconds(5));
            XMText.setLanguage(0);
            client.closeSession("c");
        } finally {
            XMText.setLanguage(0);
            capture.stop(0);
        }
        assertEquals(List.of("en", "ko", "ko", "en"), seen);
    }

    // getMessage와 toString은 콘솔용 영문, getLocalizedMessage는 화면 문구입니다.
    private static void assertFailureTexts(String console, String screen, Executable call) {
        XmApiException e = assertThrows(XmApiException.class, call);
        assertEquals(console, e.getMessage());
        assertEquals(screen, e.getLocalizedMessage());
        assertEquals(XmApiException.class.getName() + ": " + console, e.toString());
    }

    // AC-3 (REQ-6, REQ-7): 클라이언트가 만드는 호출 실패 문구는 화면에서는 선택 언어이고 콘솔에서는 영문입니다.
    @Test
    void callFailureMessagesFollowTheSelectedLanguage() throws Exception {
        HttpServer garbage = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        garbage.createContext("/", exchange -> {
            byte[] body = "not json".getBytes(StandardCharsets.US_ASCII);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        garbage.start();
        int closedPort;
        try (ServerSocket s = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            closedPort = s.getLocalPort();
        }
        try (XmApiClient wrong = new XmApiClient(baseUrl, WRONG_TOKEN);
                XmApiClient closed = new XmApiClient("http://127.0.0.1:" + closedPort, TOKEN);
                XmApiClient bad = new XmApiClient("http://127.0.0.1:" + garbage.getAddress().getPort(), TOKEN)) {
            // 콘솔 문구는 base(f97cd56)의 영문 그대로입니다.
            String[] console = {"Request failed with HTTP 401", "Server unavailable", "Unexpected response body",
                    "Server unavailable", "No open handle"};
            String[][] screen = {console,
                    {"서버 요청이 실패했습니다(상태 코드 401).", "서버를 사용할 수 없습니다.", "서버 응답을 해석하지 못했습니다.",
                            "서버를 사용할 수 없습니다.", "열린 핸들이 없습니다."}};
            XmRemote.shutdown();
            List<Executable> calls = List.of(wrong::health, closed::health, bad::health, XmRemote::connection,
                    () -> new RemoteHandle(ApiPaths.DBNODES).call("x", null, null, Duration.ofSeconds(1)));
            for (int language : new int[] {0, 1}) {
                XMText.setLanguage(language);
                for (int i = 0; i < calls.size(); i++) {
                    assertFailureTexts(console[i], screen[language][i], calls.get(i));
                }
            }
        } finally {
            XMText.setLanguage(0);
            garbage.stop(0);
        }
    }

    // DB_FAILED의 서버 문구는 요청 언어 하나뿐입니다. 한글 모드의 콘솔에는 고정 영문을 남깁니다(REQ-7).
    @Test
    void aKoreanDatabaseFailureKeepsTheConsoleEnglish() throws Exception {
        HttpServer db = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        db.createContext("/", exchange -> {
            String text = "ko".equals(exchange.getRequestHeaders().getFirst(ApiHeaders.LANGUAGE))
                    ? "DB 오류(코드 942)" : "DB error (code 942)";
            byte[] body = ("{\"code\":\"DB_FAILED\",\"message\":\"" + text + "\"}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(409, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        db.start();
        try (XmApiClient client = new XmApiClient("http://127.0.0.1:" + db.getAddress().getPort(), TOKEN)) {
            XMText.setLanguage(0);
            assertFailureTexts("DB error (code 942)", "DB error (code 942)", client::health);
            XMText.setLanguage(1);
            assertFailureTexts("Request failed with HTTP 409", "DB 오류(코드 942)", client::health);
        } finally {
            XMText.setLanguage(0);
            db.stop(0);
        }
    }

    @Test
    void createAndCloseSession() {
        try (XmApiClient client = new XmApiClient(baseUrl, TOKEN)) {
            SessionResponse created = client.createSession();
            assertNotNull(created);
            String id = created.id();
            assertNotNull(id);
            client.closeSession(id);
            XmApiException e = assertThrows(XmApiException.class, () -> client.closeSession(id));
            assertEquals(404, e.status());
            assertEquals(ErrorCodes.NOT_FOUND, e.code());
        }
    }

    @Test
    void unresponsiveSocketIsUnavailableWithinRequestTimeout() throws Exception {
        // 연결은 받아 주지만(백로그) 응답하지 않는 루프백 소켓입니다.
        try (ServerSocket silent = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
                XmApiClient client = new XmApiClient("http://127.0.0.1:" + silent.getLocalPort(), TOKEN,
                        Duration.ofSeconds(2), Duration.ofSeconds(2))) {
            long start = System.nanoTime();
            assertUnavailable(assertThrows(XmApiException.class, client::health));
            assertTrue(System.nanoTime() - start < Duration.ofSeconds(10).toNanos(), "took too long");
        }
    }

    @Test
    void closedPortIsUnavailable() throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            port = s.getLocalPort();
        }
        try (XmApiClient client = new XmApiClient("http://127.0.0.1:" + port, TOKEN)) {
            assertUnavailable(assertThrows(XmApiException.class, client::health));
        }
    }

    @Test
    void interruptIsUnavailableAndKeepsInterruptStatus() throws Exception {
        try (ServerSocket silent = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
                XmApiClient client = new XmApiClient("http://127.0.0.1:" + silent.getLocalPort(), TOKEN,
                        Duration.ofSeconds(2), Duration.ofSeconds(2))) {
            Thread.currentThread().interrupt();
            try {
                assertUnavailable(assertThrows(XmApiException.class, client::health));
                assertTrue(Thread.currentThread().isInterrupted(), "interrupt status restored");
            } finally {
                Thread.interrupted();
            }
        }
    }
}
