package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.MetaKeyRequest;
import xmminer.xmapi.MetaValueRequest;
import xmminer.xmapi.MetaValuesRequest;

// SPEC-20261224-rest-mnode-neural AC-2 (REQ-5, REQ-6)
// 실제 레거시 객체로 메타를 씁니다. 거절하면 기존 메타의 바이트가 그대로이고, 프로젝트 경로는 서버 값으로 덮어씁니다.
class NeuralNodeValidationTest extends NeuralNodeTestBase {

    private String handle;

    private Path meta() {
        return metaDir().resolve(PAR + ".meta");
    }

    private void prepare() throws IOException {
        handle = openNeural();
        assertEquals(204, set("NETWORK_NAME", "net").status());
        assertEquals(204, sets("HIDDENNODE", "3", "2", "2").status());
    }

    private RawHttp.Response set(String key, String value) throws IOException {
        return post(neural(handle, ApiPaths.SET_PROFILE), new MetaValueRequest(PROJECT, PAR, key, value));
    }

    private RawHttp.Response sets(String key, String... values) throws IOException {
        return post(neural(handle, ApiPaths.SET_PROFILES), new MetaValuesRequest(PROJECT, PAR, key, values));
    }

    private String read(String key) throws IOException {
        RawHttp.Response r = post(neural(handle, ApiPaths.PROFILE), new MetaKeyRequest(PROJECT, PAR, key));
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), xmminer.xmapi.StringValue.class).value();
    }

    private String text() throws IOException {
        return Files.readString(meta(), Charset.defaultCharset());
    }

    @Test
    void badKeysAndValuesLeaveTheMetaAlone() throws IOException {
        prepare();
        byte[] before = bytes(meta());
        for (String key : new String[] {"a]b", "a\nb", "a\rb", "a\u0000b", null}) {
            assertBadRequest(set(key, "v"), "key " + key);
            assertBadRequest(sets(key, "v"), "keys " + key);
        }
        for (String value : new String[] {"x\ny", "x\ry", "x\ty", null}) {
            assertBadRequest(set("NETWORK_NAME_X", value), "value " + value);
            assertBadRequest(sets("HIDDENNODE", "1", value), "values " + value);
        }
        assertBadRequest(sets("HIDDENNODE"), "empty");
        assertBadRequest(post(neural(handle, ApiPaths.SET_PROFILES),
                new MetaValuesRequest(PROJECT, PAR, "HIDDENNODE", null)), "null array");
        assertArrayEquals(before, bytes(meta()));
    }

    @Test
    void theProjectPathIsTheServersValue() throws IOException {
        prepare();
        String serverPath = home + "/xmminer/user/";
        assertEquals(204, set("PROJECT_PATH", "/tmp/elsewhere").status());
        assertEquals(serverPath, read("PROJECT_PATH"));
        assertEquals(204, sets("PROJECT_PATH", "/tmp/a", "/tmp/b").status());
        assertEquals(serverPath, read("PROJECT_PATH"));
        assertFalse(text().contains("/tmp/a"));
    }

    @Test
    void goodValuesAreStoredAndReadBackLikeTheLegacy() throws IOException {
        prepare();
        assertEquals("net", read("NETWORK_NAME"));
        assertEquals("3^2^2", read("HIDDENNODE"));
        assertEquals("null", read("NO_SUCH_KEY"));
        // 읽기는 열 이름에 ]가 있어도 레거시처럼 답합니다(대화상자가 열 때 막히지 않게).
        assertEquals("null", read("a]b"));
        assertEquals(204, set("NETWORK_NAME", "my network ]^").status());
        assertTrue(text().contains("[NETWORK_NAME]my network ]^\n"));
        assertEquals(204, set("EMPTY", "").status());
        assertEquals("", read("EMPTY"));
    }
}
