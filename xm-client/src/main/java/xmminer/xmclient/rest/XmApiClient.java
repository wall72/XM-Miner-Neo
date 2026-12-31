package xmminer.xmclient.rest;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.ErrorResponse;
import xmminer.xmapi.HealthResponse;
import xmminer.xmapi.SessionResponse;
import xmminer.xmclient.XMText;

// 내장 REST 서버의 java.net.http 클라이언트(SPEC-20261223-rest-foundation REQ-11, REQ-12, D-12).
// HttpClient 하나를 다시 씁니다. 2xx가 아니면 상태와 ErrorResponse의 code를 담은 XmApiException을,
// 연결 실패·타임아웃·인터럽트는 UNAVAILABLE(상태 0)을 던집니다. 예외에 토큰과 원인을 싣지 않습니다.
public final class XmApiClient implements AutoCloseable {

    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(2);
    public static final Duration DEFAULT_REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final URI base;
    private final String token;
    private final Duration requestTimeout;
    private final HttpClient http;

    public XmApiClient(String baseUrl, String token) {
        this(baseUrl, token, DEFAULT_CONNECT_TIMEOUT, DEFAULT_REQUEST_TIMEOUT);
    }

    public XmApiClient(String baseUrl, String token, Duration connectTimeout, Duration requestTimeout) {
        this.base = URI.create(baseUrl);
        this.token = token;
        this.requestTimeout = requestTimeout;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public HealthResponse health() {
        return send(request(ApiPaths.HEALTH).GET(), HealthResponse.class);
    }

    public SessionResponse createSession() {
        return send(request(ApiPaths.SESSIONS).POST(HttpRequest.BodyPublishers.noBody()), SessionResponse.class);
    }

    public void closeSession(String sessionId) {
        send(request(ApiPaths.session(sessionId)).DELETE(), null);
    }

    // 범용 호출과 호출별 요청 타임아웃(SPEC-20261223-rest-table-vnode REQ-5, D-6).
    // type이 null이면 응답 본문을 읽지 않습니다.
    public <T> T get(String path, Class<T> type, Duration timeout) {
        return send(request(path, timeout).GET(), type);
    }

    // body가 null이면 본문 없이 보냅니다. 있으면 JSON으로 씁니다(배열은 JSON 배열, null은 null).
    public <T> T post(String path, Object body, Class<T> type, Duration timeout) {
        HttpRequest.Builder builder = request(path, timeout);
        if (body == null) {
            builder.POST(HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
        }
        return send(builder, type);
    }

    public void delete(String path, Duration timeout) {
        send(request(path, timeout).DELETE(), null);
    }

    private HttpRequest.Builder request(String path) {
        return request(path, requestTimeout);
    }

    private HttpRequest.Builder request(String path, Duration timeout) {
        return HttpRequest.newBuilder(base.resolve(path))
                .timeout(timeout)
                .header(ApiHeaders.TOKEN, token)
                .header(ApiHeaders.LANGUAGE, XMText.languageTag())
                .header("Accept", "application/json");
    }

    private <T> T send(HttpRequest.Builder builder, Class<T> type) {
        HttpResponse<byte[]> response;
        try {
            response = http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (IOException e) {
            // 연결 실패, 연결·요청 타임아웃(HttpTimeoutException)입니다.
            throw unavailable();
        }
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw failure(status, response.body());
        }
        if (type == null) {
            return null;
        }
        try {
            return JSON.readValue(response.body(), type);
        } catch (JacksonException e) {
            throw new XmApiException(status, ErrorCodes.UNEXPECTED_RESPONSE, "Unexpected response body",
                    XMText.get("api.unexpectedBody"));
        }
    }

    // DB_FAILED만 서버의 message를 예외에 싣습니다(SPEC-20261225-rest-db-node D-5).
    // 서버 message는 요청 언어 하나뿐이라, 한글 모드의 콘솔에는 고정 영문을 남깁니다.
    private static XmApiException failure(int status, byte[] body) {
        String console = "Request failed with HTTP " + status;
        String screen = XMText.format("api.requestFailed", status);
        try {
            ErrorResponse error = JSON.readValue(body, ErrorResponse.class);
            if (error != null && error.code() != null) {
                if (ErrorCodes.DB_FAILED.equals(error.code()) && error.message() != null) {
                    boolean korean = "ko".equals(XMText.languageTag());
                    return new XmApiException(status, error.code(), korean ? console : error.message(),
                            error.message());
                }
                return new XmApiException(status, error.code(), console, screen);
            }
        } catch (JacksonException e) {
            // 아래의 고정 code로 대신합니다.
        }
        return new XmApiException(status, ErrorCodes.UNEXPECTED_RESPONSE, console, screen);
    }

    private static XmApiException unavailable() {
        return new XmApiException(0, ErrorCodes.UNAVAILABLE, "Server unavailable", XMText.get("api.unavailable"));
    }

    @Override
    public void close() {
        http.close();
    }
}
