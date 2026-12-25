package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;

// SPEC-20261225-file-node-row-count AC-3 (REQ-4, REQ-5)
// Column Select 설정 저장은 입력 메타의 ROW_INDEX가 가리키는 .nidx를 출력 arc의 .nidx로 복사합니다.
class ColumnSelectRowIndexTest {

    @TempDir
    Path tmp;

    private XmTestProject project;

    @BeforeEach
    void open() {
        project = new XmTestProject(tmp, "prj");
    }

    @AfterEach
    void close() {
        project.close();
    }

    private void extract() {
        assertEquals(true, project.extractCsv("cosmetic.csv", 1,
                XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER"), true, "yyyy-MM-dd") > 0);
    }

    // 대화상자처럼 첫 두 열을 고르고 저장합니다.
    private void select(String in, String out) {
        XMBDNodeColumnSelect node = new XMBDNodeColumnSelect();
        assertEquals(0, node.setFileStatus(project.name(), in, out));
        String[] columns = node.getColumnList();
        node.setNewColumnList(new String[] {columns[0], columns[1]});
        node.close();
    }

    private byte[] nidx(String arc) throws IOException {
        return Files.readAllBytes(project.index(arc + ".nidx"));
    }

    @Test
    void savingCopiesTheIndexThatTheInputPointsTo() throws IOException {
        extract();
        // Data Query 출력(arc2)은 자기 .nidx 없이 ROW_INDEX로 arc1을 가리킵니다.
        XMBDNodeDataQuery query = new XMBDNodeDataQuery();
        assertEquals(0, query.setFileStatus(project.name(), "arc1", "arc2"));
        query.saveMetaData();
        assertEquals("arc1", XmTestProject.readMetaValue(project.meta("arc2"), "ROW_INDEX"));
        assertFalse(Files.exists(project.index("arc2.nidx")));

        select("arc2", "arc3");

        assertArrayEquals(nidx("arc1"), nidx("arc3"));
        assertEquals("arc3", XmTestProject.readMetaValue(project.meta("arc3"), "ROW_INDEX"));
    }

    @Test
    void savingWhenTheIndexIsTheOutputKeepsIt() throws IOException {
        extract();
        byte[] before = nidx("arc1");
        Files.write(project.index("arc2.nidx"), before);
        String meta = Files.readString(project.meta("arc1")).replace("[ROW_INDEX]arc1", "[ROW_INDEX]arc2");
        Files.writeString(project.meta("arc1"), meta);

        select("arc1", "arc2");

        assertArrayEquals(before, nidx("arc2"));
    }

    // SPEC-20261225-file-node-row-count AC-3 (REQ-5)
    @Test
    void savingBeforeTheFileRunSavesOnlyTheSettings() throws IOException {
        extract();
        Files.delete(project.index("arc1.nidx"));

        select("arc1", "arc2");

        assertNotNull(XmTestProject.readMetaValue(project.meta("arc2"), "COLUMN_LIST"));
        assertEquals("arc2", XmTestProject.readMetaValue(project.meta("arc2"), "ROW_INDEX"));
        assertFalse(Files.exists(project.index("arc2.nidx")));
    }

    private void pointInputAt(String rowIndex) throws IOException {
        String meta = Files.readString(project.meta("arc1"))
                .replace("[ROW_INDEX]arc1", "[ROW_INDEX]" + rowIndex);
        Files.writeString(project.meta("arc1"), meta);
    }

    private void assertOnlySettingsSaved(String label) {
        select("arc1", "arc2");
        assertNotNull(XmTestProject.readMetaValue(project.meta("arc2"), "COLUMN_LIST"), label);
        assertFalse(Files.exists(project.index("arc2.nidx")), label);
    }

    // SPEC-20261225-file-node-row-count AC-3 (REQ-5): index 폴더 밖을 가리키는 ROW_INDEX는 복사하지 않습니다.
    @Test
    void savingDoesNotCopyARowIndexThatLeavesTheIndexFolder() throws IOException {
        extract();
        byte[] some = {1};
        // 검사가 없으면 읽히는 파일들입니다.
        Files.write(project.index("...nidx"), some);
        Files.createDirectories(project.projectDir().resolve("x"));
        Files.write(project.projectDir().resolve("x/evil.nidx"), some);
        Files.createDirectories(project.index("sub"));
        Files.write(project.index("sub/x.nidx"), some);
        Path outside = Files.write(tmp.resolve("outside.nidx"), some);
        Files.createSymbolicLink(project.index("link.nidx"), outside);
        String original = Files.readString(project.meta("arc1"));
        for (String bad : new String[] {"..", "../x/evil", "sub/x", "link"}) {
            Files.writeString(project.meta("arc1"), original);
            pointInputAt(bad);
            assertOnlySettingsSaved(bad);
        }
    }

    // 출력 .nidx가 링크이면 링크를 따라가 다른 파일을 덮지 않습니다.
    @Test
    void savingDoesNotWriteThroughAnOutputLink() throws IOException {
        extract();
        Path outside = Files.write(tmp.resolve("outside.nidx"), new byte[] {9});
        Files.createSymbolicLink(project.index("arc2.nidx"), outside);

        select("arc1", "arc2");

        assertArrayEquals(new byte[] {9}, Files.readAllBytes(outside));
    }

    @Test
    void savingAfterTheFileRunStillGivesAReadableTable() {
        extract();
        select("arc1", "arc2");
        assertEquals(TableDump.readRows(project.name(), "arc1").size(),
                TableDump.readRows(project.name(), "arc2").size());
    }
}
