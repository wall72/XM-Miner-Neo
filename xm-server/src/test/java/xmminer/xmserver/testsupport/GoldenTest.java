package xmminer.xmserver.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.AssertionFailedError;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-4, REQ-5, REQ-6, REQ-7, REQ-8)
// 골든 비교 지원 코드 자체의 동작을 확인합니다.
class GoldenTest {

    @Test
    void normalizeTurnsCrlfIntoLfAndKeepsOneTrailingNewline() {
        assertEquals("a\nb\n", Golden.normalize("a\r\nb\r\n\r\n"));
        assertEquals("a\nb\n", Golden.normalize("a\nb"));
        assertEquals("\n", Golden.normalize(""));
    }

    @Test
    void crlfGoldenMatchesLfDump(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("g.txt"), "x\r\ny\r\n", StandardCharsets.UTF_8);
        Golden.check(dir, "g.txt", "x\ny", false);
    }

    @Test
    void mismatchNamesFirstDifferingLine(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("g.txt"), "same\nold\ntail\n", StandardCharsets.UTF_8);
        AssertionFailedError e = assertThrows(AssertionFailedError.class,
                () -> Golden.check(dir, "g.txt", "same\nnew\ntail\n", false));
        assertTrue(e.getMessage().contains("처음 다른 줄 2"), e.getMessage());
        assertTrue(e.getMessage().contains("expected: old"), e.getMessage());
        assertTrue(e.getMessage().contains("actual:   new"), e.getMessage());
    }

    @Test
    void extraLineIsAMismatch(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("g.txt"), "a\n", StandardCharsets.UTF_8);
        AssertionFailedError e = assertThrows(AssertionFailedError.class,
                () -> Golden.check(dir, "g.txt", "a\nx\n", false));
        assertTrue(e.getMessage().contains("처음 다른 줄 2"), e.getMessage());
    }

    @Test
    void missingGoldenFailsAndWritesNothing(@TempDir Path dir) throws Exception {
        assertThrows(AssertionFailedError.class, () -> Golden.check(dir, "sub/g.txt", "a\n", false));
        try (var s = Files.list(dir)) {
            assertEquals(0, s.count());
        }
    }

    @Test
    void updateModeWritesNormalizedGolden(@TempDir Path dir) throws Exception {
        Golden.check(dir, "sub/g.txt", "a\r\nb", true);
        assertEquals("a\nb\n", Files.readString(dir.resolve("sub/g.txt"), StandardCharsets.UTF_8));
        Golden.check(dir, "sub/g.txt", "a\nb\n", false);
    }

    @Test
    void sortedOrdersLinesWithoutChangingInput() {
        List<String> in = List.of("[b]2", "[a]1", "[c]3");
        assertEquals(List.of("[a]1", "[b]2", "[c]3"), TableDump.sorted(in));
        assertEquals("[b]2", in.get(0));
    }

    @Test
    void metaDumpIsSorted(@TempDir Path dir) throws Exception {
        Path meta = dir.resolve("arc1.meta");
        Files.writeString(meta, "[Z]1\r\n[A]2\n", StandardCharsets.UTF_8);
        assertEquals("## meta arc1.meta\n[A]2\n[Z]1\n", new TableDump().meta(meta).toString());
    }

    @Test
    void fixtureRefusesToStartWithoutSampleDirectory(@TempDir Path dir) {
        String saved = System.getProperty("xm.samples.dir");
        String minerdir = System.getProperty("minerdir");
        try {
            System.clearProperty("xm.samples.dir");
            assertThrows(IllegalStateException.class, () -> new XmTestProject(dir, "p"));
            assertEquals(minerdir, System.getProperty("minerdir"));
            assertFalse(Files.exists(dir.resolve("src")));
        } finally {
            if (saved != null) {
                System.setProperty("xm.samples.dir", saved);
            }
        }
    }

    @Test
    void fixtureSetsAndRestoresMinerdir(@TempDir Path dir) {
        String before = System.getProperty("minerdir");
        try (XmTestProject p = new XmTestProject(dir, "p")) {
            assertEquals(dir.toAbsolutePath().toString(), System.getProperty("minerdir"));
            assertTrue(Files.isDirectory(p.projectDir().resolve("meta")));
            assertTrue(Files.isRegularFile(dir.resolve("xmminer/xmlib/xmlibmeta/datatype.meta")));
            assertTrue(Files.isRegularFile(p.sourceDir().resolve("regresssion.csv")));
        }
        assertEquals(before, System.getProperty("minerdir"));
    }

    @Test
    void treeMasksTemporaryMinerdirInTextLines(@TempDir Path dir) throws Exception {
        try (XmTestProject p = new XmTestProject(dir, "p")) {
            Files.writeString(p.meta("par"), "[PROJECT_PATH]" + p.userDir() + "/\n", StandardCharsets.UTF_8);
            String dump = new TableDump().tree(p.projectDir(), java.util.Set.of()).toString();
            assertTrue(dump.contains("  [PROJECT_PATH]<minerdir>/xmminer/user/\n"), dump);
            assertFalse(dump.contains(dir.toAbsolutePath().toString()), dump);
        }
    }
}
