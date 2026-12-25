package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.NextArcStatusRequest;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261225-file-node-row-count AC-4, AC-5 (REQ-6, REQ-7, REQ-8)
// refresh-row-index는 설정된 Column Select 출력의 .nidx와 NUMBER_OF_ROWS를 입력의 것으로 바꿉니다.
class ColumnSelectRefreshEndpointTest extends QueryNodeTestBase {

    private static final String OUTPUT_META = "[PREVIOUS_NODE]XMDNodeColumnSelect\n[NUMBER_OF_ROWS]9\n"
            + "[COLUMN_LIST]a^b\n[ROW_INDEX]arc2\n[a]INTEGER^한글\n";

    private String handle;
    private Path index;

    @BeforeEach
    void openHandle() throws IOException {
        index = Files.createDirectories(metaDir().resolveSibling("index"));
        handle = open(ApiPaths.COLUMNSELECTS);
    }

    private void meta(String arc, String text) throws IOException {
        Files.writeString(metaDir().resolve(arc + ".meta"), text, StandardCharsets.UTF_8);
    }

    private RawHttp.Response refresh(String project, String in, String out) throws IOException {
        return post(path(ApiPaths.COLUMNSELECTS, handle, ApiPaths.REFRESH_ROW_INDEX),
                new NextArcStatusRequest(project, in, out));
    }

    // 앱 홈 안팎의 모든 파일과 그 내용입니다.
    private Map<Path, String> contents() throws IOException {
        Map<Path, String> all = new LinkedHashMap<>();
        for (Path f : tree()) {
            all.put(f, Files.isRegularFile(f) ? new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1) : "");
        }
        return all;
    }

    private void input(String rowIndex, String rows) throws IOException {
        List<String> lines = new ArrayList<>();
        if (rowIndex != null) {
            lines.add("[ROW_INDEX]" + rowIndex);
        }
        if (rows != null) {
            lines.add("[NUMBER_OF_ROWS]" + rows);
        }
        Files.write(metaDir().resolve("arc1.meta"), lines, StandardCharsets.UTF_8);
    }

    private void configuredOutput() throws IOException {
        meta("arc2", OUTPUT_META);
        Files.write(index.resolve("arc2.nidx"), new byte[] {9, 9});
    }

    @Test
    void replacesTheIndexAndTheRowCountAndKeepsTheOtherKeys() throws IOException {
        input("arc7", "3");
        Files.write(index.resolve("arc7.nidx"), new byte[] {1, 2, 3});
        configuredOutput();

        assertEquals(0, value(refresh(PROJECT, "arc1", "arc2")));

        assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(index.resolve("arc2.nidx")));
        assertEquals(OUTPUT_META.replace("[NUMBER_OF_ROWS]9", "[NUMBER_OF_ROWS]3"),
                Files.readString(metaDir().resolve("arc2.meta"), StandardCharsets.UTF_8));
        try (Stream<Path> files = Files.list(index)) {
            assertEquals(List.of("arc2.nidx", "arc7.nidx"),
                    files.map(f -> f.getFileName().toString()).sorted().toList(), "no leftovers");
        }
    }

    private void assertFailsAndChangesNothing(String label) throws IOException {
        Map<Path, String> before = contents();
        assertEquals(1, value(refresh(PROJECT, "arc1", "arc2")), label);
        assertEquals(before, contents(), label);
    }

    @Test
    void missingPartsFailAndChangeNothing() throws IOException {
        configuredOutput();
        Files.write(index.resolve("arc1.nidx"), new byte[] {1});
        assertFailsAndChangesNothing("no input meta");
        input(null, "3");
        assertFailsAndChangesNothing("no ROW_INDEX");
        input("arc1", null);
        assertFailsAndChangesNothing("no NUMBER_OF_ROWS");
        input("arc5", "3");
        assertFailsAndChangesNothing("no nidx");
    }

    @Test
    void rowIndexNamesThatLeaveTheIndexFolderFail() throws IOException {
        configuredOutput();
        Files.write(index.resolve("arc1.nidx"), new byte[] {1});
        // 검사가 없으면 읽히는 파일들을 만들어 둡니다.
        Files.write(index.resolve("...nidx"), new byte[] {1});
        Files.write(index.resolve("a\\b.nidx"), new byte[] {1});
        Files.createDirectories(index.resolve("sub"));
        Files.write(index.resolve("sub/x.nidx"), new byte[] {1});
        Files.write(outside.resolve("o.nidx"), new byte[] {1});
        Files.createSymbolicLink(index.resolve("link.nidx"), outside.resolve("o.nidx"));
        for (String bad : new String[] {"..", "sub/x", "../index/arc1", "a\\b", "link"}) {
            input(bad, "3");
            assertFailsAndChangesNothing(bad);
        }
    }

    @Test
    void aFailedCopyChangesNothing() throws IOException {
        input("arc1", "3");
        configuredOutput();
        // 읽을 수 없는 원본(폴더)입니다.
        Files.createDirectory(index.resolve("arc1.nidx"));
        assertFailsAndChangesNothing("source is a folder");
        // 출력 색인이 아직 없으면 폴더가 그대로 옮겨질 수 있습니다.
        Files.delete(index.resolve("arc2.nidx"));
        assertFailsAndChangesNothing("source is a folder, no target yet");
        Files.write(index.resolve("arc2.nidx"), new byte[] {9, 9});
        Files.delete(index.resolve("arc1.nidx"));
        Files.write(index.resolve("arc1.nidx"), new byte[] {1});
        // 쓸 수 없는 대상(비어 있지 않은 폴더)입니다.
        Files.delete(index.resolve("arc2.nidx"));
        Files.createDirectory(index.resolve("arc2.nidx"));
        Files.write(index.resolve("arc2.nidx/keep"), new byte[] {1});
        assertFailsAndChangesNothing("target is a folder");
    }

    @Test
    void namesThatAreNotOneSegmentAreRejected() throws IOException {
        input("arc1", "3");
        configuredOutput();
        for (String bad : new String[] {"..", "a/b", "a\\b", ""}) {
            for (NextArcStatusRequest req : List.of(new NextArcStatusRequest(bad, "arc1", "arc2"),
                    new NextArcStatusRequest(PROJECT, bad, "arc2"), new NextArcStatusRequest(PROJECT, "arc1", bad))) {
                Map<Path, String> before = contents();
                RawHttp.Response r = post(path(ApiPaths.COLUMNSELECTS, handle, ApiPaths.REFRESH_ROW_INDEX), req);
                assertEquals(400, r.status(), req + " " + r.body());
                assertEquals(ErrorCodes.INVALID_PATH, r.error().code(), String.valueOf(req));
                assertEquals(before, contents(), String.valueOf(req));
            }
        }
    }

    // SPEC-20261225-file-node-row-count AC-5 (REQ-8)
    @Test
    void anUnconfiguredOutputSucceedsAndChangesNothing() throws IOException {
        input("arc1", "3");
        Files.write(index.resolve("arc1.nidx"), new byte[] {1});
        Map<Path, String> before = contents();
        assertEquals(0, value(refresh(PROJECT, "arc1", "arc2")), "no output meta");
        assertEquals(before, contents());

        meta("arc2", "[PREVIOUS_NODE]XMDNodeDataQuery\n[NUMBER_OF_ROWS]9\n");
        before = contents();
        assertEquals(0, value(refresh(PROJECT, "arc1", "arc2")), "written by another node");
        assertEquals(before, contents());
    }

    private static void select(String project) {
        XMBDNodeColumnSelect node = new XMBDNodeColumnSelect();
        assertEquals(0, node.setFileStatus(project, "arc1", "arc2"));
        String[] columns = node.getColumnList();
        node.setNewColumnList(new String[] {columns[0], columns[2]});
        node.close();
    }

    private static List<String> firstAndThird(List<String> rows) {
        return rows.stream().map(r -> r.split("\\|", -1)).map(c -> c[0] + "|" + c[2]).toList();
    }

    // SPEC-20261225-file-node-row-count AC-4 (REQ-6): 원본이 바뀌어 다시 추출한 뒤에도 표가 정상입니다.
    @Test
    void theTableIsRightAfterAReExtraction() throws IOException {
        try (XmTestProject project = new XmTestProject(home, PROJECT)) {
            StringBuilder big = new StringBuilder("a,b,c,d\n");
            for (int i = 1; i <= 200; i++) {
                big.append(i).append(",x,y").append(i).append(",z\n");
            }
            Files.writeString(project.sourceDir().resolve("s.csv"), big);
            project.extractCsv("s.csv", 1, Map.of(), true, "yyyy-MM-dd");
            select(PROJECT);
            Files.writeString(project.sourceDir().resolve("s.csv"), "a,b,c,d\n7,p,q,r\n8,p,qq,r\n9,p,q,r\n");
            assertEquals(3, project.extractCsv("s.csv", 1, Map.of(), true, "yyyy-MM-dd"));

            assertEquals(0, value(refresh(PROJECT, "arc1", "arc2")));

            assertEquals(firstAndThird(TableDump.readRows(PROJECT, "arc1")), TableDump.readRows(PROJECT, "arc2"));
        }
    }
}
