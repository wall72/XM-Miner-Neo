package xmminer.xmclient.rest;

import java.time.Duration;

import xmminer.xmapi.HealthResponse;
import xmminer.xmapi.SessionResponse;

// 내장 REST 서버의 java.net.http 클라이언트(SPEC-20261223-rest-foundation REQ-11, REQ-12, D-12).
// 골격: 호출은 아직 없습니다.
public final class XmApiClient implements AutoCloseable {

    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(2);
    public static final Duration DEFAULT_REQUEST_TIMEOUT = Duration.ofSeconds(30);

    public XmApiClient(String baseUrl, String token) {
        this(baseUrl, token, DEFAULT_CONNECT_TIMEOUT, DEFAULT_REQUEST_TIMEOUT);
    }

    public XmApiClient(String baseUrl, String token, Duration connectTimeout, Duration requestTimeout) {
    }

    public HealthResponse health() {
        return null;
    }

    public SessionResponse createSession() {
        return null;
    }

    public void closeSession(String sessionId) {
    }

    @Override
    public void close() {
    }
}
