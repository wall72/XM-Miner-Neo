package xmminer.xmserver.xmgraph.arcfile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// 메타는 새 내용을 다 쓴 뒤에만 바뀌고, 임시 파일은 성공하든 실패하든 남지 않습니다.
class ArcFilesReplaceMetaTest {

    private String minerdir;
    private Path folder;

    @BeforeEach
    void useATemporaryHome(@TempDir Path home) throws IOException {
        minerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        folder = Files.createDirectories(home.resolve("xmminer/user/prj/meta"));
    }

    @AfterEach
    void restoreTheHome() {
        if (minerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", minerdir);
        }
    }

    private static Map<String, String> meta() {
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put("b", "1^2");
        meta.put("a", "");
        return meta;
    }

    private List<String> names() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString()).toList();
        }
    }

    @Test
    void theMetaIsReplacedInTheSameFormat() throws IOException {
        Files.writeString(folder.resolve("arc2.meta"), "[old]1\n");

        new ArcFiles("prj").replaceMeta("arc2", meta());

        assertEquals("[b]1^2\n[a]\n", Files.readString(folder.resolve("arc2.meta")));
        assertEquals(List.of("arc2.meta"), names());
    }

    @Test
    void aFailedMoveLeavesNoTemporaryFile() throws IOException {
        Files.createFile(Files.createDirectory(folder.resolve("arc2.meta")).resolve("keep"));

        assertThrows(IOException.class, () -> new ArcFiles("prj").replaceMeta("arc2", meta()));

        assertEquals(List.of("arc2.meta"), names());
    }
}
