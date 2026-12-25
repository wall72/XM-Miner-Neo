package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

// SPEC-20261225-file-node-row-count AC-4 (REQ-6, REQ-7)
// 색인 갱신은 DATA_FILE이 설정 때와 다른 입력을 거절합니다. 같은 원본의 정상 흐름에서는 DATA_FILE이 같습니다.
class ColumnSelectDataFileTest {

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

    private void extract(int arc) {
        assertTrue(project.extractCsv("cosmetic.csv", arc,
                XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER"), true, "yyyy-MM-dd") > 0);
    }

    private void select(String in, String out) {
        XMBDNodeColumnSelect node = new XMBDNodeColumnSelect();
        assertEquals(0, node.setFileStatus(project.name(), in, out));
        String[] columns = node.getColumnList();
        node.setNewColumnList(new String[] {columns[0], columns[1]});
        node.close();
    }

    private int refresh(String in, String out) {
        return new XMBDNodeColumnSelect().refreshRowIndex(project.name(), in, out);
    }

    private String dataFile(String arc) {
        return XmTestProject.readMetaValue(project.meta(arc), "DATA_FILE");
    }

    // 출력이 입력과 같은 DATA_FILE을 가리키고 갱신이 성공해야 합니다.
    private void assertRefreshes(String in, String out, String source) {
        assertEquals(source, dataFile(in), in);
        assertEquals(source, dataFile(out), out);
        assertEquals(0, refresh(in, out), in + " -> " + out);
        assertEquals(TableDump.readRows(project.name(), in).size(),
                TableDump.readRows(project.name(), out).size(), out);
    }

    @Test
    void theSameFileRunAgain() {
        extract(1);
        select("arc1", "arc2");
        extract(1);
        assertRefreshes("arc1", "arc2", "arc1");
    }

    private void sample() {
        XMBDNodeSampling edit = new XMBDNodeSampling();
        assertEquals(0, edit.setFileStatus(project.name(), "arc1", "arc2", "edit"));
        edit.setSamplingNumber(5);
        edit.setSelectedIndex(0);
        edit.setCheckBoxValue(0);
        edit.close();
        XMBDNodeSampling run = new XMBDNodeSampling();
        assertEquals(0, run.setFileStatus(project.name(), "arc1", "arc2", "run"));
        run.GetPBMin();
        run.GetPBMax();
        assertEquals(0, run.Run());
    }

    @Test
    void sampledInput() {
        extract(1);
        sample();
        select("arc2", "arc3");
        assertRefreshes("arc2", "arc3", "arc1");
        extract(1);
        sample();
        assertRefreshes("arc2", "arc3", "arc1");
    }

    private void partition() {
        XMBDNodePartitioning edit = new XMBDNodePartitioning();
        assertEquals(0, edit.setFileStatus(project.name(), "arc1", "arc2", "arc3", "edit"));
        edit.setSelectedIndex(0);
        edit.setTrainingNumber(12);
        edit.setValidationNumber(8);
        edit.close();
        XMBDNodePartitioning run = new XMBDNodePartitioning();
        assertEquals(0, run.setFileStatus(project.name(), "arc1", "arc2", "arc3", "run"));
        run.GetPBMin();
        run.GetPBMax();
        assertEquals(0, run.Run());
    }

    @Test
    void partitionedInput() {
        extract(1);
        partition();
        select("arc2", "arc4");
        select("arc3", "arc5");
        extract(1);
        partition();
        assertRefreshes("arc2", "arc4", "arc1");
        assertRefreshes("arc3", "arc5", "arc1");
    }

    private void query() {
        XMBDNodeDataQuery node = new XMBDNodeDataQuery();
        assertEquals(0, node.setFileStatus(project.name(), "arc1", "arc2"));
        node.setQueryArray(new String[] {"3C>0"}, new int[] {0}, new String[] {" "}, new String[] {"1"});
        node.setReadStatus(0, 2);
        node.getData();
        node.setTransStatus(1);
        node.GetPBMin();
        node.GetPBMax();
        assertEquals(0, node.Run());
        node.newRowSet(true);
        node.saveMetaData();
    }

    @Test
    void queriedInput() {
        extract(1);
        query();
        select("arc2", "arc3");
        assertRefreshes("arc2", "arc3", "arc1");
        extract(1);
        query();
        assertRefreshes("arc2", "arc3", "arc1");
    }

    private void calculate() {
        XMBDNodeCalculate node = new XMBDNodeCalculate();
        node.setFileStatus(project.name(), "arc1");
        node.setCalColumnList(new String[] {"\"age\""});
        node.setCalColumnType(new String[] {"INTEGER"});
        node.setCalOptionList("\"age\"", new int[] {1, 0, 0, 0, 0});
        node.GetPBMin();
        node.GetPBMax();
        assertEquals(0, node.Run());
        node.close();
    }

    @Test
    void calculatedInput() {
        extract(1);
        calculate();
        select("arc1", "arc2");
        extract(1);
        calculate();
        assertRefreshes("arc1", "arc2", "arc1");
    }

    @Test
    void selectedInput() {
        extract(1);
        select("arc1", "arc2");
        select("arc2", "arc3");
        extract(1);
        assertEquals(0, refresh("arc1", "arc2"));
        assertRefreshes("arc2", "arc3", "arc1");
    }

    // 다른 원본 노드로 바꿔 연결하고 Properties 없이 Run한 경우입니다.
    @Test
    void anInputFromAnotherSourceIsRefused() throws IOException {
        extract(1);
        extract(7);
        select("arc1", "arc2");
        byte[] meta = Files.readAllBytes(project.meta("arc2"));
        Files.write(project.index("arc2.nidx"), new byte[] {9});

        assertEquals(1, refresh("arc7", "arc2"));

        assertArrayEquals(meta, Files.readAllBytes(project.meta("arc2")));
        assertArrayEquals(new byte[] {9}, Files.readAllBytes(project.index("arc2.nidx")));
    }
}
