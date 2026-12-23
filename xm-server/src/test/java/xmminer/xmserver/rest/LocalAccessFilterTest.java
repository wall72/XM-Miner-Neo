package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;

// SPEC-20261223-rest-foundation AC-3
// 토큰이 없거나 틀리면 401, Host가 루프백:서버 포트가 아니면 403이고, 거절할 때 컨트롤러는 불리지 않습니다.
@ExtendWith(OutputCaptureExtension.class)
class LocalAccessFilterTest {

    private static int port;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void resetCounters() {
        TestEndpoints.reset();
    }

    private static RawHttp.Response probe(String host, String token) throws Exception {
        return RawHttp.exchange(port, RawHttp.head("GET", TestEndpoints.PROBE, host, token), null);
    }

    private static void assertRejected(RawHttp.Response r, int status, String code) {
        assertEquals(status, r.status());
        assertEquals(code, r.error().code());
        assertEquals(0, TestEndpoints.CALLS.get(), "controller called");
    }

    @Test
    void missingTokenIs401(CapturedOutput output) throws Exception {
        assertRejected(probe(RawHttp.host(port), null), 401, ErrorCodes.UNAUTHORIZED);
        assertRejected(RawHttp.exchange(port, RawHttp.head("GET", ApiPaths.HEALTH, RawHttp.host(port), null), null),
                401, ErrorCodes.UNAUTHORIZED);
        assertFalse(output.toString().contains(RawHttp.TOKEN));
    }

    @Test
    void wrongTokenIs401(CapturedOutput output) throws Exception {
        assertRejected(probe(RawHttp.host(port), RawHttp.WRONG_TOKEN), 401, ErrorCodes.UNAUTHORIZED);
        assertRejected(probe(RawHttp.host(port), RawHttp.TOKEN + "x"), 401, ErrorCodes.UNAUTHORIZED);
        assertRejected(probe(RawHttp.host(port), RawHttp.TOKEN.substring(1)), 401, ErrorCodes.UNAUTHORIZED);
        assertRejected(probe(RawHttp.host(port), ""), 401, ErrorCodes.UNAUTHORIZED);
        String captured = output.toString();
        assertFalse(captured.contains(RawHttp.TOKEN), "token in stdout/stderr");
        assertFalse(captured.contains(RawHttp.WRONG_TOKEN), "presented token in stdout/stderr");
    }

    @Test
    void foreignHostIs403EvenWithToken(CapturedOutput output) throws Exception {
        assertRejected(probe("evil.example", RawHttp.TOKEN), 403, ErrorCodes.FORBIDDEN_HOST);
        assertRejected(probe("evil.example:" + port, RawHttp.TOKEN), 403, ErrorCodes.FORBIDDEN_HOST);
        assertRejected(probe("127.0.0.1", RawHttp.TOKEN), 403, ErrorCodes.FORBIDDEN_HOST);
        assertRejected(probe("127.0.0.1:" + (port == 65535 ? port - 1 : port + 1), RawHttp.TOKEN),
                403, ErrorCodes.FORBIDDEN_HOST);
        assertRejected(probe("localhost.evil.example:" + port, RawHttp.TOKEN), 403, ErrorCodes.FORBIDDEN_HOST);
        assertFalse(output.toString().contains(RawHttp.TOKEN));
    }

    // 개정 3판(REQ-5): 경로·메서드와 상관없이 토큰이 없으면 401 ErrorResponse입니다.
    @Test
    void missingTokenIs401OnAnyMethodAndPath(CapturedOutput output) throws Exception {
        String[][] requests = {
            {"TRACE", ApiPaths.HEALTH},
            {"TRACE", TestEndpoints.PROBE},
            {"OPTIONS", ApiPaths.HEALTH},
            {"OPTIONS", "*"},
            {"GET", "*"},
            {"GET", "/error"},
            {"GET", ApiPaths.BASE + "/no-such-path"},
            {"GET", "/no-such-path"},
        };
        for (String[] m : requests) {
            RawHttp.Response r = RawHttp.exchange(port, RawHttp.head(m[0], m[1], RawHttp.host(port), null), null);
            assertEquals(401, r.status(), m[0] + " " + m[1]);
            assertEquals(ErrorCodes.UNAUTHORIZED, r.error().code(), m[0] + " " + m[1]);
            assertEquals(0, TestEndpoints.CALLS.get(), "controller called");
        }
        assertFalse(output.toString().contains(RawHttp.TOKEN));
    }

    // 개정 3판(REQ-5): 토큰이 있어도 TRACE는 405 ErrorResponse이고 요청(토큰 헤더)을 되돌려 보내지 않습니다.
    @Test
    void traceWithTokenIs405WithoutEcho() throws Exception {
        for (String path : new String[] {ApiPaths.HEALTH, TestEndpoints.PROBE, "/no-such-path"}) {
            RawHttp.Response r = RawHttp.exchange(port, RawHttp.head("TRACE", path, RawHttp.host(port), RawHttp.TOKEN),
                    null);
            assertEquals(405, r.status(), path);
            assertEquals(ApiError.METHOD_NOT_ALLOWED.body, r.error(), path);
            assertFalse(r.body().contains(RawHttp.TOKEN), "request echoed");
        }
        assertEquals(0, TestEndpoints.CALLS.get(), "controller called");
    }

    // 개정 3판(REQ-5, REQ-10): 토큰이 있는 GET /error와 OPTIONS·GET * 도 고정 ErrorResponse입니다.
    @Test
    void errorPathAndAsteriskWithTokenAreErrorResponses() throws Exception {
        RawHttp.Response error = RawHttp.get(port, "/error");
        assertEquals(404, error.status());
        assertEquals(ApiError.NOT_FOUND.body, error.error());
        for (String method : new String[] {"OPTIONS", "GET"}) {
            RawHttp.Response r = RawHttp.exchange(port, RawHttp.head(method, "*", RawHttp.host(port), RawHttp.TOKEN),
                    null);
            assertEquals(400, r.status(), method + " *");
            assertEquals(ApiError.BAD_REQUEST.body, r.error(), method + " *");
        }
        // 루프백이 아닌 Host는 * 에서도 403입니다.
        RawHttp.Response foreign = RawHttp.exchange(port, RawHttp.head("OPTIONS", "*", "evil.example", RawHttp.TOKEN),
                null);
        assertEquals(403, foreign.status());
        assertEquals(ErrorCodes.FORBIDDEN_HOST, foreign.error().code());
    }

    // 개정 3판(REQ-5): Host 헤더가 없는 HTTP/1.0 요청은 토큰이 맞아도 403입니다.
    @Test
    void missingHostIs403EvenWithToken() throws Exception {
        RawHttp.Response r = RawHttp.exchange(port,
                "GET " + TestEndpoints.PROBE + " HTTP/1.0\r\n" + ApiHeaders.TOKEN + ": " + RawHttp.TOKEN + "\r\n\r\n",
                null);
        assertRejected(r, 403, ErrorCodes.FORBIDDEN_HOST);
    }

    @Test
    void loopbackHostWithTokenReachesController() throws Exception {
        assertEquals(200, probe("127.0.0.1:" + port, RawHttp.TOKEN).status());
        assertEquals(200, probe("localhost:" + port, RawHttp.TOKEN).status());
        assertEquals(2, TestEndpoints.CALLS.get());
    }
}
