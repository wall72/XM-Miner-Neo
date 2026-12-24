package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.StringTableValue;

// SPEC-20261224-rest-mnode-c45 AC-2 (REQ-5, REQ-6)
// 모든 파일의 모든 값을 검사한 뒤에 씁니다. 하나라도 거절되면 어느 메타도 바뀌지 않습니다.
class C45NodeValidationTest extends C45NodeTestBase {

    private Path meta(String name) {
        return metaDir().resolve(name + ".meta");
    }

    private List<String> lines(String name) throws IOException {
        return Files.readAllLines(meta(name), Charset.defaultCharset());
    }

    @Test
    void badKeysAndValuesKeepEveryMeta() throws IOException {
        String h = openC45();
        writeMeta(PAR, goodValues());
        writeMeta("arc2", Map.of("NUMBER_OF_ROWS", "4"));
        byte[] par = bytes(meta(PAR));
        byte[] arc = bytes(meta("arc2"));
        Map<String, MetaEntry> bad = new LinkedHashMap<>();
        bad.put("bracket key", value("a]b", "v"));
        bad.put("tab key", value("a\tb", "v"));
        bad.put("null key", value(null, "v"));
        bad.put("newline value", value("k", "a\nb"));
        bad.put("tab value", value("k", "a\tb"));
        bad.put("null value", value("k", null));
        bad.put("empty array", values("k"));
        bad.put("null element", values("k", "a", null));
        bad.put("newline element", values("k", "a\n[x]y"));
        bad.put("both", new MetaEntry("k", "v", new String[] {"v"}));
        for (Map.Entry<String, MetaEntry> c : bad.entrySet()) {
            // 앞의 파일은 올바르고 뒤의 파일만 틀려도 앞의 파일을 쓰지 않습니다.
            assertBadRequest(write(h, PROJECT, file(PAR, value("CF", "0.5")), file("arc2", value("x", "1"),
                    c.getValue())), c.getKey());
            assertArrayEquals(par, bytes(meta(PAR)), c.getKey());
            assertArrayEquals(arc, bytes(meta("arc2")), c.getKey());
        }
        assertBadRequest(write(h, PROJECT), "no files");
        assertBadRequest(write(h, PROJECT, file(PAR)), "no entries");
        assertBadRequest(write(h, PROJECT, (MetaFile) null), "null file");
        assertBadRequest(write(h, PROJECT, file(PAR, (MetaEntry) null)), "null entry");
        assertArrayEquals(par, bytes(meta(PAR)));
    }

    // 매개변수 메타의 모델 이름은 상태·실행·트리와 같은 규칙입니다. 저장만 받으면 노드를 다시 열 수 없습니다.
    @Test
    void aModelNameThatCannotBeOpenedWritesNothing() throws IOException {
        String h = openC45();
        List<Path> before = tree();
        for (String model : new String[] {".", "..", ""}) {
            assertInvalidPath(write(h, PROJECT, file("arc2", value("x", "1")),
                    file(model + "_par", value("CF", "0.5"))), "model '" + model + "'");
            assertEquals(before, tree(), model);
        }
    }

    @Test
    void theProjectPassIsTheServerValue()throws IOException {
        String h = openC45();
        assertEquals(204, write(h, PROJECT, file(PAR, value("PROJECT_PASS", "/tmp/elsewhere/"))).status());
        assertEquals(List.of("[PROJECT_PASS]" + home + "/xmminer/user/"), lines(PAR));
        assertEquals(204, write(h, PROJECT, file(PAR, values("PROJECT_PASS", "/a/", "/b/"))).status());
        assertEquals(List.of("[PROJECT_PASS]" + home + "/xmminer/user/"), lines(PAR));
    }

    // 있는 키는 남고, 배열은 ^로 잇고, 여러 파일과 같은 파일의 두 번째 쓰기는 앞의 것과 합쳐집니다.
    @Test
    void writesMergeLikeTheLegacySaver() throws IOException {
        String h = openC45();
        writeMeta(PAR, Map.of("LEARNED_ARCNAME", "arc1"));
        assertEquals(204, write(h, PROJECT, file(PAR, value("CF", "0.5"), values("COLUMN_LIST", "a", "b")),
                file("arc3", value("x", "1")), file("arc3", value("y", "2"))).status());
        assertEquals(List.of("[LEARNED_ARCNAME]arc1", "[CF]0.5", "[COLUMN_LIST]a^b"), lines(PAR));
        assertEquals(List.of("[x]1", "[y]2"), lines("arc3"));
        RawHttp.Response r = read(h, PROJECT, PAR);
        assertEquals(200, r.status(), r.body());
        String[][] read = JSON.readValue(r.body(), StringTableValue.class).value();
        assertEquals(3, read.length);
        assertEquals("COLUMN_LIST", read[2][0]);
        assertEquals("a^b", read[2][1]);
    }

    // 붙여 넣기로 만들 수 있는 모델 이름입니다. 끝 공백은 한 경로 조각이라 받고, 탭은 거절합니다.
    @Test
    void pastedModelNames() throws IOException {
        String h = openC45();
        assertEquals(204, write(h, PROJECT, file("m _par", value("CF", "0.5"))).status());
        assertEquals(List.of("[CF]0.5"), lines("m _par"));
        assertInvalidPath(write(h, PROJECT, file(PAR, value("CF", "0.5")), file("m\t_par", value("CF", "1"))),
                "tab");
        assertFalse(Files.exists(meta(PAR)));
    }
}
