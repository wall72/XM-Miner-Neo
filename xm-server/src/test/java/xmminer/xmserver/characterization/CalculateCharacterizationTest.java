package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// 계산 D노드(XMBDNodeCalculate)의 열 통계와 _filtering 메타를 고정합니다.
class CalculateCharacterizationTest {

    @Test
    void numericAndNominalStatistics(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER",
                    "\"visit\"", "FLOAT"), true, "yyyy-MM-dd") > 0);
            String[] columns = {"\"age\"", "\"visit\"", "\"job\""};
            String[] types = {"INTEGER", "REAL", "STRING"};
            XMBDNodeCalculate c = new XMBDNodeCalculate();
            c.setFileStatus(p.name(), "arc1");
            c.setCalColumnList(columns);
            c.setCalColumnType(types);
            c.setCalOptionList("\"age\"", new int[] {1, 1, 1, 0, 1});
            c.setCalOptionList("\"visit\"", new int[] {1, 1, 1, 0, 1});
            c.setCalOptionList("\"job\"", new int[] {0, 0, 0, 1, 1});
            assertEquals(1, c.GetPBMin());
            assertEquals(20 * columns.length, c.GetPBMax());
            assertEquals(0, c.Run());
            TableDump d = new TableDump();
            for (String col : columns) {
                d.line("result " + col + " " + String.join("|", c.getResultValue(col)));
            }
            c.close();
            // 고윳값 표 파일은 Hashtable 순서로 쓰이므로 바이트 대신 크기만 남깁니다(D-3).
            d.tree(p.projectDir(), Set.of("arc1_2.data", "arc1_2.cidx", "arc1_2.ridx"));
            Golden.assertMatches("calculate/cosmetic.txt", d.toString());
        }
    }
}
