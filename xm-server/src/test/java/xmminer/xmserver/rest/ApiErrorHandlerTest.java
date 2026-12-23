package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;

// SPEC-20261223-rest-foundation AC-7
// 처리 중 예외는 고정 영문 ErrorResponse가 되고, 예외 메시지·스택 트레이스·요청 값은 응답과 stdout·stderr에 나오지 않습니다.
@ExtendWith(OutputCaptureExtension.class)
class ApiErrorHandlerTest {

    private static int port;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    private static void assertNoLeak(String text) {
        assertFalse(text.contains(TestEndpoints.SENTINEL_MESSAGE), "exception message leaked");
        assertFalse(text.contains(TestEndpoints.SENTINEL_CAUSE), "cause message leaked");
        assertFalse(text.contains("at xmminer."), "stack trace leaked");
        assertFalse(text.contains(RawHttp.TOKEN), "token leaked");
    }

    @Test
    void unhandledExceptionIsFixedInternalError(CapturedOutput output) throws Exception {
        RawHttp.Response r = RawHttp.get(port, TestEndpoints.FAIL);
        assertEquals(500, r.status());
        assertEquals("{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}", r.body());
        assertNoLeak(r.body());
        assertNoLeak(output.toString());
    }

    @Test
    void unreadableBodyDoesNotEchoRequestValue(CapturedOutput output) throws Exception {
        String sentinelValue = TestEndpoints.SENTINEL_MESSAGE;
        RawHttp.Response r = RawHttp.postJson(port, TestEndpoints.PROBE, "{\"v\":" + sentinelValue + "}");
        assertEquals(400, r.status());
        assertEquals(ErrorCodes.BAD_REQUEST, r.error().code());
        assertNoLeak(r.body());
        assertNoLeak(output.toString());
    }

    @Test
    void unknownPathIs404(CapturedOutput output) throws Exception {
        String path = ApiPaths.BASE + "/" + TestEndpoints.SENTINEL_MESSAGE;
        RawHttp.Response r = RawHttp.get(port, path);
        assertEquals(404, r.status());
        assertEquals(ErrorCodes.NOT_FOUND, r.error().code());
        assertNoLeak(r.body());
        assertNoLeak(output.toString());
    }

    @Test
    void wrongMethodIs405() throws Exception {
        RawHttp.Response r = RawHttp.delete(port, ApiPaths.HEALTH);
        assertEquals(405, r.status());
        assertEquals(ErrorCodes.METHOD_NOT_ALLOWED, r.error().code());
    }

    // 개정 3판(N-8): JSON을 받지 않는 Accept는 406 NOT_ACCEPTABLE입니다.
    @Test
    void notAcceptableIs406() throws Exception {
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("GET", ApiPaths.HEALTH, RawHttp.host(port), RawHttp.TOKEN, "Accept: text/plain"), null);
        assertEquals(406, r.status());
        assertEquals(ErrorCodes.NOT_ACCEPTABLE, r.error().code());
    }

    // 테스트 전용 센티널 요청 값(실제 값이 아님).
    private static final String SENTINEL_REQUEST = "XM_SENTINEL_REQUEST_VALUE_44";

    // 개정 3판(REQ-10): Tomcat이 서블릿 전에 거절하는 요청도 요청 값·서버 버전 없는 고정 ErrorResponse입니다.
    @Test
    void tomcatLevelRejectionsAreFixedErrorResponses(CapturedOutput output) throws Exception {
        String h = RawHttp.host(port);
        String t = ApiHeaders.TOKEN + ": " + RawHttp.TOKEN + "\r\n";
        String[] requests = {
            "GET " + ApiPaths.BASE + "/" + SENTINEL_REQUEST + "%2Fx HTTP/1.1\r\nHost: " + h + "\r\n" + t,
            "GET " + ApiPaths.BASE + "/" + SENTINEL_REQUEST + "%zz HTTP/1.1\r\nHost: " + h + "\r\n" + t,
            "GET " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: " + h + "\r\nHost: " + SENTINEL_REQUEST + "\r\n" + t,
            "POST " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: " + h + "\r\n" + t + "Content-Length: " + SENTINEL_REQUEST
                    + "\r\n",
            "GET " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: " + h + "\r\n" + t + "X-Big: " + SENTINEL_REQUEST
                    + "a".repeat(20000) + "\r\n",
            "GET " + ApiPaths.HEALTH + " HTTP/1.1\r\n" + t,
        };
        for (String head : requests) {
            RawHttp.Response r = RawHttp.exchange(port, head + "Connection: close\r\n\r\n", null);
            String what = head.substring(0, Math.min(60, head.length()));
            assertEquals(400, r.status(), what);
            assertTrue(String.valueOf(r.header("Content-Type")).startsWith("application/json"),
                    what + " -> " + r.header("Content-Type"));
            assertEquals(ApiError.BAD_REQUEST.body, r.error(), what);
            assertFalse(r.body().contains(SENTINEL_REQUEST), what);
            assertFalse(r.body().contains("Tomcat"), what);
        }
        assertFalse(output.toString().contains(SENTINEL_REQUEST), "request value in stdout/stderr");
        assertNoLeak(output.toString());
    }

    // 개정 3판(REQ-10, AC-7): 잘못된 요청 줄과 제어 문자가 든 토큰 헤더의 값은 Tomcat 파싱 오류 로그에도 나오지 않습니다.
    // Tomcat은 서버마다 첫 파싱 오류만 INFO로 적으므로 경우마다 서버를 새로 띄웁니다.
    @Test
    void tomcatParseErrorsDoNotLogRequestValues(CapturedOutput output) throws Exception {
        String[] requests = {
            SENTINEL_REQUEST + "\u0001 /x HTTP/1.1\r\nHost: H\r\n",
            "GET " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: H\r\n" + ApiHeaders.TOKEN + ": " + SENTINEL_REQUEST
                    + "\u0001" + RawHttp.TOKEN + "\r\n",
            "GET " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: H\r\nX-" + SENTINEL_REQUEST + "\u0001: v\r\n",
        };
        try {
            for (String head : requests) {
                XmServer.stop();
                port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
                RawHttp.Response r = RawHttp.exchange(port,
                        head.replace("Host: H", "Host: " + RawHttp.host(port)) + "Connection: close\r\n\r\n", null);
                assertEquals(400, r.status());
                assertFalse(r.body().contains(SENTINEL_REQUEST), "request value in response");
            }
        } finally {
            // stop이 끝나면 처리 스레드의 로그도 모두 나온 뒤입니다.
            XmServer.stop();
            port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
        }
        assertFalse(output.toString().contains(SENTINEL_REQUEST), "request value in stdout/stderr");
        assertNoLeak(output.toString());
    }

    // 개정 3판(REQ-10): 잘못 인코딩된 쿼리 파라미터는 400 BAD_REQUEST이고 값은 로그에 나오지 않습니다.
    // Tomcat 11은 해석 오류를 InvalidParameterException으로 던집니다.
    @Test
    void badQueryParameterIs400AndNotLogged(CapturedOutput output) throws Exception {
        RawHttp.Response r = RawHttp.get(port, TestEndpoints.PROBE_PARAM + "?v=%zz" + SENTINEL_REQUEST + "&v=%"
                + SENTINEL_REQUEST);
        assertEquals(400, r.status());
        assertEquals(ApiError.BAD_REQUEST.body, r.error());
        assertFalse(r.body().contains(SENTINEL_REQUEST), "request value in response");
        assertFalse(output.toString().contains(SENTINEL_REQUEST), "request value in stdout/stderr");
    }

    // 개정 4판(AC-7): Tomcat이 서블릿 전에 끝내는 400·414·417·501·505도 요청 값·서버 정보·HTML 없는 고정 JSON입니다.
    @Test
    void tomcatLevelStatusesAreFixedJson(CapturedOutput output) throws Exception {
        String h = RawHttp.host(port);
        String t = ApiHeaders.TOKEN + ": " + RawHttp.TOKEN + "\r\n";
        Map<Integer, String> requests = new LinkedHashMap<>();
        requests.put(400, "GET " + ApiPaths.BASE + "/" + SENTINEL_REQUEST + "%2Fx HTTP/1.1\r\nHost: " + h + "\r\n" + t);
        requests.put(414, "GET " + ApiPaths.BASE + "/" + SENTINEL_REQUEST + "a".repeat(20000) + " HTTP/1.1\r\nHost: "
                + h + "\r\n" + t);
        requests.put(417, "GET " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: " + h + "\r\n" + t + "Expect: "
                + SENTINEL_REQUEST + "\r\n");
        requests.put(501, "POST " + ApiPaths.HEALTH + " HTTP/1.1\r\nHost: " + h + "\r\n" + t + "Transfer-Encoding: "
                + SENTINEL_REQUEST + "\r\n");
        requests.put(505, "GET " + ApiPaths.BASE + "/" + SENTINEL_REQUEST + " HTTP/1.2\r\nHost: " + h + "\r\n" + t);
        for (Map.Entry<Integer, String> e : requests.entrySet()) {
            int status = e.getKey();
            RawHttp.Response r = RawHttp.exchange(port, e.getValue() + "Connection: close\r\n\r\n", null);
            assertEquals(status, r.status(), "status " + status);
            assertTrue(String.valueOf(r.header("Content-Type")).startsWith("application/json"),
                    status + " -> " + r.header("Content-Type"));
            assertEquals(ApiError.forStatus(status).body, r.error(), "body of " + status);
            assertFalse(r.body().contains(SENTINEL_REQUEST), "request value in " + status);
            assertFalse(r.body().contains("Tomcat"), "server name in " + status);
            assertFalse(r.body().toLowerCase(Locale.ROOT).contains("<html"), "HTML in " + status);
        }
        assertFalse(output.toString().contains(SENTINEL_REQUEST), "request value in stdout/stderr");
        assertNoLeak(output.toString());
    }

    // 개정 4판(AC-7): 대응 항목이 없는 4xx는 BAD_REQUEST, 그 밖은 INTERNAL입니다.
    @Test
    void forStatusFallsBackToBadRequestForUnmapped4xx() {
        for (int status : new int[] {400, 414, 417, 418, 422, 499}) {
            assertEquals(ApiError.BAD_REQUEST, ApiError.forStatus(status), "status " + status);
        }
        for (int status : new int[] {399, 500, 501, 505}) {
            assertEquals(ApiError.INTERNAL, ApiError.forStatus(status), "status " + status);
        }
        assertEquals(ApiError.NOT_FOUND, ApiError.forStatus(404));
    }

    // 개정 4판(AC-7): 필터 밖으로 빠진 예외는 고정 500 JSON이고, 메시지와 스택 트레이스가 stdout·stderr에 나오지 않습니다.
    @Test
    void exceptionEscapingFilterIsFixedAndNotLogged(CapturedOutput output) throws Exception {
        RawHttp.Response r = RawHttp.get(port, TestFailingFilter.FAIL_PATH);
        assertEquals(500, r.status());
        assertEquals("{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}", r.body());
        assertFalse(r.body().contains(TestFailingFilter.SENTINEL_MESSAGE), "exception message in response");
        // stop이 끝나면 처리 스레드의 로그도 모두 나온 뒤입니다.
        XmServer.stop();
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
        String captured = output.toString();
        assertFalse(captured.contains(TestFailingFilter.SENTINEL_MESSAGE), "exception message in stdout/stderr");
        assertNoLeak(captured);
    }

    // 개정 4판(AC-7): 토큰이 있는 비정상 경로(..)의 요청 경로는 stdout·stderr에 나오지 않고 404 ErrorResponse입니다.
    @Test
    void dotDotPathIsNotLogged(CapturedOutput output) throws Exception {
        RawHttp.Response r = RawHttp.get(port, ApiPaths.BASE + "/../../" + SENTINEL_REQUEST);
        assertEquals(404, r.status());
        assertEquals(ApiError.NOT_FOUND.body, r.error());
        assertFalse(r.body().contains(SENTINEL_REQUEST), "request value in response");
        XmServer.stop();
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
        assertFalse(output.toString().contains(SENTINEL_REQUEST), "request path in stdout/stderr");
        assertNoLeak(output.toString());
    }
}
