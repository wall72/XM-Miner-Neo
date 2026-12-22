package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

// SPEC-20261222-client-build-jfreechart AC-3
// 컴파일된 main 클래스의 상수 풀에 JCChart·CORBA 패키지 이름이 없는지 봅니다.
// 소스 grep(AC-3)이 테스트 소스도 훑으므로 패키지 이름은 조각을 이어 붙여 만듭니다.
class NoLegacyChartReferenceTest {

    static final List<String> NEEDLES = List.of(
            String.join("/", "jclass", ""),
            String.join("/", "org", "omg", ""));

    static Path mainClassesDir() throws URISyntaxException {
        return Paths.get(XMMiner.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    static List<Path> classFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(p -> p.toString().endsWith(".class")).sorted().collect(Collectors.toList());
        }
    }

    static List<String> hits(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        List<String> found = new ArrayList<>();
        for (String needle : NEEDLES) {
            if (text.contains(needle)) {
                found.add(needle);
            }
        }
        return found;
    }

    @Test
    void scannerFindsEachNeedle() {
        for (String needle : NEEDLES) {
            byte[] bytes = ("Lx;" + needle + "chart/Chartable;").getBytes(StandardCharsets.ISO_8859_1);
            assertEquals(List.of(needle), hits(bytes));
        }
        assertTrue(hits("java/util/Vector".getBytes(StandardCharsets.ISO_8859_1)).isEmpty());
    }

    @Test
    void mainClassesReferenceNoLegacyPackages() throws Exception {
        Path dir = mainClassesDir();
        List<Path> files = classFiles(dir);
        assertTrue(files.contains(dir.resolve("xmminer/xmclient/XMMiner.class")), dir.toString());
        List<String> offenders = new ArrayList<>();
        for (Path f : files) {
            List<String> h = hits(Files.readAllBytes(f));
            if (!h.isEmpty()) {
                offenders.add(dir.relativize(f) + " " + h);
            }
        }
        assertFalse(files.isEmpty());
        assertEquals(List.of(), offenders);
    }
}
