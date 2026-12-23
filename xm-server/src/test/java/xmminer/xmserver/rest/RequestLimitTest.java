package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ErrorCodes;

// SPEC-20261223-rest-foundation AC-4
// 본문 한도(기본 8 MiB, D-5)를 넘으면 413, 본문 있는 요청이 application/json이 아니면 415이고,
// 거절할 때 컨트롤러와 역직렬화가 돌지 않습니다.
class RequestLimitTest {

    // SPEC D-5의 기본 한도입니다.
    private static final int LIMIT = 8 * 1024 * 1024;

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

    // 정확히 n바이트인 {"v":"aaa..."} JSON입니다.
    static byte[] jsonOfSize(int n) {
        byte[] prefix = "{\"v\":\"".getBytes(StandardCharsets.US_ASCII);
        byte[] suffix = "\"}".getBytes(StandardCharsets.US_ASCII);
        byte[] b = new byte[n];
        Arrays.fill(b, (byte) 'a');
        System.arraycopy(prefix, 0, b, 0, prefix.length);
        System.arraycopy(suffix, 0, b, n - suffix.length, suffix.length);
        return b;
    }

    private static RawHttp.Response post(RawHttp.BodyWriter body, String... headers) throws Exception {
        return postTo(TestEndpoints.PROBE, body, headers);
    }

    private static RawHttp.Response postTo(String path, RawHttp.BodyWriter body, String... headers) throws Exception {
        return RawHttp.exchange(port, RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, headers), body);
    }

    private static void assertRejected(RawHttp.Response r, int status, String code) {
        assertEquals(status, r.status());
        assertEquals(code, r.error().code());
        assertEquals(0, TestEndpoints.CALLS.get(), "controller called");
        assertEquals(0, TestEndpoints.BODIES.get(), "body deserialized");
    }

    @Test
    void contentLengthOverLimitIs413BeforeReadingBody() throws Exception {
        // 본문을 한 바이트도 보내지 않습니다. 서버가 본문을 읽으려 하면 응답이 오지 않습니다.
        assertRejected(post(null, "Content-Type: application/json", "Content-Length: " + (LIMIT + 1)),
                413, ErrorCodes.PAYLOAD_TOO_LARGE);
    }

    @Test
    void bodyOfExactlyLimitIsAccepted() throws Exception {
        byte[] body = jsonOfSize(LIMIT);
        RawHttp.Response r = post(out -> out.write(body), "Content-Type: application/json",
                "Content-Length: " + body.length);
        assertEquals(200, r.status());
        assertEquals(1, TestEndpoints.BODIES.get());
    }

    @Test
    void chunkedBodyOverLimitIs413() throws Exception {
        assertRejected(post(RawHttp.chunked(jsonOfSize(LIMIT + 1)), "Content-Type: application/json",
                "Transfer-Encoding: chunked"), 413, ErrorCodes.PAYLOAD_TOO_LARGE);
    }

    @Test
    void chunkedBodyOfExactlyLimitIsAccepted() throws Exception {
        RawHttp.Response r = post(RawHttp.chunked(jsonOfSize(LIMIT)), "Content-Type: application/json",
                "Transfer-Encoding: chunked");
        assertEquals(200, r.status());
        assertEquals("{\"length\":" + (LIMIT - 8) + "}", r.body());
        assertEquals(1, TestEndpoints.BODIES.get());
    }

    @Test
    void emptyBodyNeedsNoContentType() throws Exception {
        RawHttp.Response r = post(null, "Content-Length: 0");
        assertEquals(200, r.status());
        assertEquals(1, TestEndpoints.CALLS.get());
        assertEquals(0, TestEndpoints.BODIES.get());
    }

    @Test
    void nonJsonBodiesAre415() throws Exception {
        byte[] body = "{\"v\":\"x\"}".getBytes(StandardCharsets.US_ASCII);
        for (String type : new String[] {"text/plain", "application/x-java-serialized-object",
                "application/jsonx", "text/json"}) {
            assertRejected(post(out -> out.write(body), "Content-Type: " + type, "Content-Length: " + body.length),
                    415, ErrorCodes.UNSUPPORTED_MEDIA_TYPE);
        }
        assertRejected(post(out -> out.write(body), "Content-Length: " + body.length),
                415, ErrorCodes.UNSUPPORTED_MEDIA_TYPE);
        assertRejected(post(RawHttp.chunked(body), "Content-Type: text/plain", "Transfer-Encoding: chunked"),
                415, ErrorCodes.UNSUPPORTED_MEDIA_TYPE);
    }

    // 아무 형식이나 받는 엔드포인트에서도 415여야 합니다. Spring MVC가 아니라 필터가 거절한다는 뜻입니다.
    @Test
    void nonJsonBodiesAre415BeforeAnyController() throws Exception {
        byte[] body = "XM_SENTINEL_RAW_BODY".getBytes(StandardCharsets.US_ASCII);
        // application/jsonx는 접두어만 같은 형식입니다(개정 3판, 접두어 비교 변이를 잡음).
        for (String type : new String[] {"text/plain", "application/x-java-serialized-object",
                "application/octet-stream", "application/jsonx"}) {
            assertRejected(postTo(TestEndpoints.PROBE_RAW, out -> out.write(body), "Content-Type: " + type,
                    "Content-Length: " + body.length), 415, ErrorCodes.UNSUPPORTED_MEDIA_TYPE);
        }
        // 같은 엔드포인트가 JSON은 받습니다.
        RawHttp.Response ok = postTo(TestEndpoints.PROBE_RAW, out -> out.write(body),
                "Content-Type: application/json", "Content-Length: " + body.length);
        assertEquals(200, ok.status());
        assertEquals(1, TestEndpoints.CALLS.get());
    }

    @Test
    void jsonWithCharsetIsAccepted() throws Exception {
        byte[] body = "{\"v\":\"xyz\"}".getBytes(StandardCharsets.US_ASCII);
        RawHttp.Response r = post(out -> out.write(body), "Content-Type: application/json; charset=UTF-8",
                "Content-Length: " + body.length);
        assertEquals(200, r.status());
        assertEquals("{\"length\":3}", r.body());
        assertEquals(1, TestEndpoints.BODIES.get());
    }
}
