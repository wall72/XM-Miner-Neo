package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;

// SPEC-20261223-rest-foundation AC-3
// 올바른 토큰과 Host의 GET /api/v1/health는 200과 고정 JSON을 돌려줍니다.
@ExtendWith(OutputCaptureExtension.class)
class HealthEndpointTest {

    private static int port;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @Test
    void healthReturnsUpAndApiVersion(CapturedOutput output) throws Exception {
        RawHttp.Response r = RawHttp.get(port, ApiPaths.HEALTH);
        assertEquals(200, r.status());
        assertTrue(r.header("Content-Type").startsWith("application/json"), r.header("Content-Type"));
        assertEquals("{\"status\":\"UP\",\"apiVersion\":\"" + ApiPaths.API_VERSION + "\"}", r.body());
        assertFalse(output.toString().contains(RawHttp.TOKEN), "token in stdout/stderr");
    }
}
