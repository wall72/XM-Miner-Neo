package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// 데이터 질의 D노드(XMBDNodeDataQuery)의 질의 결과와 저장(save) 실행이 남기는 행 인덱스를 고정합니다.
// 질의 문자열 형식은 서버 파서(XMDNodeUserSetDataQuery.translateInfix)를 따릅니다: "3C>5"는 "열 > 5"입니다.
class DataQueryCharacterizationTest {

    @Test
    void saveRowsMatchingQuery(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("regresssion.csv", 1, XmTestProject.types("x", "INTEGER", "y", "INTEGER"), true,
                    "yyyy-MM-dd") > 0);
            XMBDNodeDataQuery q = new XMBDNodeDataQuery();
            assertEquals(0, q.setFileStatus(p.name(), "arc1", "arc2"));
            q.setQueryArray(new String[] {"3C>5"}, new int[] {0}, new String[] {" "}, new String[] {"1"});
            TableDump d = new TableDump();
            q.setReadStatus(0, 2);
            d.section("selected");
            for (String[] r : q.getData()) {
                d.line(String.join("|", r));
            }
            q.setReadStatus(0, 3);
            d.section("not selected");
            for (String[] r : q.getData()) {
                d.line(String.join("|", r));
            }
            q.setTransStatus(1);
            assertEquals(1, q.GetPBMin());
            assertEquals(10, q.GetPBMax());
            assertEquals(0, q.Run());
            q.newRowSet(true);
            q.saveMetaData();
            d.rows(p.name(), "arc2", false);
            d.tree(p.projectDir(), Set.of());
            Golden.assertMatches("dataquery/regresssion.txt", d.toString());
        }
    }
}
