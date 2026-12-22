package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// 열 선택 D노드(XMBDNodeColumnSelect)가 다음 arc에 남기는 메타와 행을 고정합니다.
class ColumnSelectCharacterizationTest {

    @Test
    void keepsSelectedColumns(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER"),
                    true, "yyyy-MM-dd") > 0);
            XMBDNodeColumnSelect c = new XMBDNodeColumnSelect();
            assertEquals(0, c.setFileStatus(p.name(), "arc1", "arc2"));
            TableDump d = new TableDump();
            d.line("columns " + String.join("|", c.getColumnList()));
            d.line("types " + String.join("|", c.getColumnType()));
            d.line("calDialogOpen " + c.getCalDialogOpen());
            c.setNewColumnList(new String[] {"\"age\"", "\"job\"", "\"rank\""});
            c.close();
            d.meta(p.meta("arc1"));
            d.meta(p.meta("arc2"));
            d.rows(p.name(), "arc2", false);
            Golden.assertMatches("columnselect/cosmetic.txt", d.toString());
        }
    }

    @Test
    void missingPreviousArcIsRefused(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertEquals(1, new XMBDNodeColumnSelect().setFileStatus(p.name(), "arc9", "arc10"));
        }
    }
}
