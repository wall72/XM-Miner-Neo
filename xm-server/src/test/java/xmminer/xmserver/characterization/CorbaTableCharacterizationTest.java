package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// CORBA 표(XMBCORBATable)의 행 읽기와 F표(XMBCORBAFTable)의 고윳값 집계를 고정합니다. 고윳값은 정렬합니다(D-3).
class CorbaTableCharacterizationTest {

    @Test
    void tableReadsRowsAndPages(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER"),
                    true, "yyyy-MM-dd") > 0);
            XMBCORBATable t = new XMBCORBATable();
            assertEquals(0, t.Initialize(p.userDir() + "/", p.name(), "arc1", 7));
            TableDump d = new TableDump();
            d.line("rows " + t.GetNumberOfRows());
            d.line("columns " + String.join("|", t.GetColumnNames()));
            d.line("profile NUMBER_OF_COLUMNS " + t.GetProfile("NUMBER_OF_COLUMNS"));
            d.line("profiles \"age\" " + String.join("|", t.GetProfiles("\"age\"")));
            t.SetQueryColumns(new String[] {"\"job\"", "\"age\""});
            d.section("GetRows(5, 3)");
            for (String[] r : t.GetRows(5, 3)) {
                d.line(String.join("|", r));
            }
            d.section("GetRows(18, 10)");
            for (String[] r : t.GetRows(18, 10)) {
                d.line(String.join("|", r));
            }
            d.line("GetRows(20, 1) " + (t.GetRows(20, 1) == null ? "null" : "rows"));
            d.section("GetAllRows");
            for (String[] r : t.GetAllRows()) {
                d.line(String.join("|", r));
            }
            t.SaveAllRows();
            t.Finalize();
            d.textFile(p.projectDir().resolve("out/server_table7.csv"), false);
            Golden.assertMatches("corba/table.txt", d.toString());
        }
    }

    @Test
    void fTableCountsUniqueValues(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER"),
                    true, "yyyy-MM-dd") > 0);
            XMBCORBAFTable f = new XMBCORBAFTable();
            assertEquals(0, f.Initialize(p.name(), "arc1"));
            f.InitializeRunning();
            TableDump d = new TableDump();
            for (String column : new String[] {"\"job\"", "\"age\""}) {
                assertEquals(XMGEStatus.RUN_SUCCESS, f.Run(column));
                List<String> values = new ArrayList<>();
                for (String[] uv : f.GetUniqueValueCount(column)) {
                    values.add(String.join("|", uv));
                }
                d.section("unique " + column + " (" + values.size() + ")");
                for (String v : TableDump.sorted(values)) {
                    d.line(v);
                }
            }
            f.Finalize();
            // 고윳값 표 파일은 Hashtable 순서로 쓰이므로 바이트 대신 크기만 남깁니다(D-3).
            d.tree(p.projectDir(), Set.of("arc1_2.data", "arc1_2.cidx", "arc1_2.ridx", "arc1_4.data", "arc1_4.cidx",
                    "arc1_4.ridx"));
            Golden.assertMatches("corba/ftable.txt", d.toString());
        }
    }
}
