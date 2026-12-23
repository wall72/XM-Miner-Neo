package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261223-rest-table-vnode AC-2 (REQ-4, D-10)
// 이름은 한 경로 조각이어야 하고, 실제 경로가 <minerdir>/xmminer/user 안이어야 합니다. 검사는 파일을 만들지 않습니다.
class ProjectNamePolicyTest {

    // 거절해야 하는 조각입니다. null, 빈 값, ., .., 구분자(/, \), 드라이브(:), NUL과 제어 문자, DEL.
    private static final List<String> BAD = java.util.Arrays.asList(null, "", ".", "..", "a/b", "a\\b", "C:x", "/abs",
            "a\u0000b", "a\u0001b", "a\nb", "a\u007fb");

    // 허용해야 하는 조각입니다. 한글, 따옴표, 점이 들어간 이름도 한 조각이면 됩니다.
    private static final List<String> GOOD = List.of("prj", "arc1", "프로젝트", "\"q\"", "a.b", "..a", "a..", "...");

    private static Path userRoot(Path home) throws IOException {
        return Files.createDirectories(home.resolve("xmminer/user"));
    }

    private static List<Path> tree(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.sorted().toList();
        }
    }

    @Test
    void rejectsNamesThatAreNotOnePathSegment(@TempDir Path home) throws IOException {
        Path root = userRoot(home);
        List<Path> before = tree(home);
        for (String bad : BAD) {
            assertThrows(InvalidNameException.class, () -> ProjectNamePolicy.check(root, bad, "arc1"),
                    "project " + String.valueOf(bad).replace('\u0000', '0'));
            assertThrows(InvalidNameException.class, () -> ProjectNamePolicy.check(root, "prj", bad),
                    "meta " + String.valueOf(bad).replace('\u0000', '0'));
        }
        assertEquals(before, tree(home), "files created by rejected checks");
    }

    @Test
    void acceptsOneSegmentNamesEvenWhenTheProjectDoesNotExistYet(@TempDir Path home) throws IOException {
        Path root = userRoot(home);
        List<Path> before = tree(home);
        for (String good : GOOD) {
            assertDoesNotThrow(() -> ProjectNamePolicy.check(root, good, "arc1"), good);
            assertDoesNotThrow(() -> ProjectNamePolicy.check(root, "prj", good), good);
        }
        // 앱 홈 자체가 아직 없어도 가장 깊은 기존 조상으로 판단합니다.
        assertDoesNotThrow(() -> ProjectNamePolicy.check(home.resolve("missing/xmminer/user"), "prj", "arc1"));
        assertEquals(before, tree(home), "files created by accepted checks");
    }

    @Test
    void rejectsProjectSymlinkThatPointsOutside(@TempDir Path home, @TempDir Path outside) throws IOException {
        Path root = userRoot(home);
        Files.createSymbolicLink(root.resolve("evil"), outside);
        assertThrows(InvalidNameException.class, () -> ProjectNamePolicy.check(root, "evil", "arc1"));
        // 가리키는 곳이 없는(끊어진) 링크도 거절합니다. 레거시 mkdir가 링크를 따라가 밖에 폴더를 만들 수 있습니다.
        Files.createSymbolicLink(root.resolve("dangling"), outside.resolve("not-yet"));
        assertThrows(InvalidNameException.class, () -> ProjectNamePolicy.check(root, "dangling", "arc1"));
        assertEquals(List.of(outside), tree(outside), "files created outside");
    }

    @Test
    void rejectsMetaFileOrMetaFolderSymlinkThatPointsOutside(@TempDir Path home, @TempDir Path outside)
            throws IOException {
        Path root = userRoot(home);
        Path meta = Files.createDirectories(root.resolve("prj/meta"));
        Path target = Files.writeString(outside.resolve("x.meta"), "[NUMBER_OF_ROWS]1\n");
        Files.createSymbolicLink(meta.resolve("arc9.meta"), target);
        assertThrows(InvalidNameException.class, () -> ProjectNamePolicy.check(root, "prj", "arc9"));

        Files.createDirectories(root.resolve("prj2"));
        Files.createSymbolicLink(root.resolve("prj2/meta"), outside);
        assertThrows(InvalidNameException.class, () -> ProjectNamePolicy.check(root, "prj2", "x"));
    }

    @Test
    void acceptsSymlinksThatStayInsideAndARootReachedThroughALink(@TempDir Path home, @TempDir Path links)
            throws IOException {
        Path root = userRoot(home);
        Files.createDirectories(root.resolve("real/meta"));
        Files.createSymbolicLink(root.resolve("alias"), root.resolve("real"));
        assertDoesNotThrow(() -> ProjectNamePolicy.check(root, "alias", "arc1"));

        Path linkedHome = Files.createSymbolicLink(links.resolve("home"), home);
        assertDoesNotThrow(() -> ProjectNamePolicy.check(linkedHome.resolve("xmminer/user"), "real", "arc1"));
    }

    @Test
    void userPathIsTheLegacyProjectPathUnderMinerdir(@TempDir Path home) {
        String previous = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        try {
            // 레거시 판독기가 쓰는 root_path와 같은 꼴입니다(CXMMetaDataReader: minerdir + "/xmminer/user/").
            assertEquals(home + "/xmminer/user/", ProjectNamePolicy.userPath());
            assertEquals(home.resolve("xmminer/user"), ProjectNamePolicy.userRoot());
        } finally {
            if (previous == null) {
                System.clearProperty("minerdir");
            } else {
                System.setProperty("minerdir", previous);
            }
        }
    }
}
