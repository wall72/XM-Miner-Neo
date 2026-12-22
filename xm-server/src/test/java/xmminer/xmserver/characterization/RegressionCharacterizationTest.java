package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3, AC-4, AC-5 (REQ-5)
// 회귀 M노드(XMBMNodeRegression)의 계수, 제곱합, 추정값 arc를 고정합니다.
class RegressionCharacterizationTest {

    @Test
    void simpleLinearRegressionWithIntercept(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("regresssion.csv", 1, XmTestProject.types("x", "INTEGER", "y", "INTEGER"), true,
                    "yyyy-MM-dd") > 0);
            XMBMNodeRegression r = new XMBMNodeRegression();
            assertEquals(0, r.Initialize(p.name(), "arc1"));
            r.InitializeRunning();
            assertEquals(XMGEStatus.RUN_SUCCESS, r.Run("arc2", "y", new String[] {"x"}, true));
            TableDump d = new TableDump();
            d.section("B");
            for (double b : r.GetResultB()) {
                d.line(Double.toString(b));
            }
            d.section("SS");
            for (double s : r.GetResultSS()) {
                d.line(Double.toString(s));
            }
            r.Finalize();
            d.meta(p.meta("arc2"));
            d.rows(p.name(), "arc2", false);
            d.tree(p.projectDir(), Set.of());
            Golden.assertMatches("regression/regresssion.txt", d.toString());
        }
    }
}
