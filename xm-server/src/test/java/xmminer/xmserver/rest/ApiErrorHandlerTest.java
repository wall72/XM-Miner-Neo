package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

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
}
