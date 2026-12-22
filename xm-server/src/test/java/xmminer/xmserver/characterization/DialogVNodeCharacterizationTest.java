package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// 다이얼로그 V노드(XMBDialogVNode)의 열 통계(평균, 분산, 최소, 최대)를 고정합니다.
class DialogVNodeCharacterizationTest {

    @Test
    void statisticsOfNumericColumns(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER",
                    "\"visit\"", "FLOAT", "\"sending_mail\"", "INTEGER"), true, "yyyy-MM-dd") > 0);
            XMBDialogVNode v = new XMBDialogVNode();
            assertEquals(0, v.Initialize(p.name(), "arc1"));
            v.InitializeRunning();
            assertEquals(XMGEStatus.RUN_SUCCESS, v.Run());
            TableDump d = new TableDump();
            d.section("result");
            for (String[] r : v.GetResult()) {
                d.line(String.join("|", r));
            }
            v.Finalize();
            Golden.assertMatches("dialogvnode/cosmetic.txt", d.toString());
        }
    }

    @Test
    void noNumericColumnIsNoRun(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("asso.csv", 1, XmTestProject.types(), true, "yyyy-MM-dd") > 0);
            XMBDialogVNode v = new XMBDialogVNode();
            assertEquals(0, v.Initialize(p.name(), "arc1"));
            v.InitializeRunning();
            assertEquals(XMGEStatus.RUN_NORUN, v.Run());
            v.Finalize();
        }
    }
}
