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

    @Test
    void loopbackHostWithTokenReachesController() throws Exception {
        assertEquals(200, probe("127.0.0.1:" + port, RawHttp.TOKEN).status());
        assertEquals(200, probe("localhost:" + port, RawHttp.TOKEN).status());
        assertEquals(2, TestEndpoints.CALLS.get());
    }
}
