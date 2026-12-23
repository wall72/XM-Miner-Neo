package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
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
