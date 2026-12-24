package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261224-rest-mnode-c45 AC-6 (REQ-11)
// 규칙 방식의 학습·테스트는 성공하면 0, 실패하면 1을 돌려줍니다.
class C45RuleReturnTest {

    private static final String MODEL = "c45m";

    private static void parameters(XMBMNodeC45 node, String project, boolean learn, String testData) {
        node.Write_setFileStatus(project, MODEL + "_par");
        node.Write_setProfile("PROJECT_PASS", "replaced");
        node.Write_setProfile("TREEGEN", "false");
        node.Write_setProfile("METHODLEARN", Boolean.toString(learn));
        node.Write_setProfile("METHODTEST", Boolean.toString(!learn));
        node.Write_setProfile("LEARNDATA", "arc1");
        node.Write_setProfile("TESTDATA", testData);
        node.Write_setProfile("LEARNRESULT", "arc2");
        node.Write_setProfile("TESTRESULT", "arc3");
        node.Write_setProfile("MINOBS", "2");
        node.Write_setProfile("CF", "0.25");
        node.Write_setProfile("SUBSET", "false");
        node.Write_setProfile("GAINRATIO", "false");
        node.Write_setProfile("REDUNDANCY", "1");
        node.Write_setProfile("SIGTHRESH", "0.05");
        node.Write_setProfile("SIGTEST", "false");
        node.Write_setProfiles("COLUMN_LIST", new String[] {"workclass", "sex", "class"});
        node.Write_setProfiles("COLUMN_TYPE", new String[] {"STRING", "STRING", "STRING"});
        node.Write_close();
    }

    private static void resultMeta(XMBMNodeC45 node, String project, String arc) {
        node.Read_setFileStatus(project, "arc1");
        node.Write_setFileStatus(project, arc);
        node.Write_setProfile("DATA_FILE", arc);
        node.Write_setProfile("NUMBER_OF_ROWS", node.Read_getProfile("NUMBER_OF_ROWS"));
        node.Write_setProfile("NUMBER_OF_COLUMNS", "4");
        node.Write_setProfiles("COLUMN_LIST", new String[] {"workclass", "sex", "class", "Estimate_Value"});
        node.Write_setProfiles("COLUMN_INDEX", new String[] {"1", "2", "3", "4"});
        node.Write_setProfile("ROW_INDEX", arc);
        node.Write_setProfile("PREVIOUS_NODE", "XMMNODEC45");
        for (String column : new String[] {"workclass", "sex", "class"}) {
            node.Write_setProfile(column, node.Read_getProfile(column));
        }
        node.Write_setProfile("Estimate_Value", node.Read_getProfile("class"));
        node.Write_close();
        node.Read_close();
    }

    private static int run(XMBMNodeC45 node, String project) {
        node.Setm_sProjectName(project);
        node.Setms_modelname(MODEL);
        node.GetPBMin();
        node.GetPBMax();
        return node.Run();
    }

    @Test
    void ruleLearnAndRuleTestReturnZeroOnSuccessAndOneOnFailure(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("c45_data_adult.csv", 1, XmTestProject.types("age", "INTEGER", "fnlwgt",
                    "INTEGER", "education-num", "INTEGER", "capital-gain", "INTEGER", "capital-loss", "INTEGER",
                    "hours-per-week", "INTEGER"), true, "yyyy-MM-dd") > 0);
            XMBMNodeC45 node = new XMBMNodeC45();
            parameters(node, p.name(), true, "arc1");
            node.Write_setFileStatus(p.name(), MODEL + "_par");
            node.Write_setProfile("METHODSTATUS", "0");
            node.Write_close();
            resultMeta(node, p.name(), "arc2");
            resultMeta(node, p.name(), "arc3");

            assertEquals(0, run(node, p.name()), "rule learn");
            assertTrue(Files.isRegularFile(p.projectDir().resolve("data/" + MODEL + ".rule")));

            parameters(node, p.name(), false, "arc1");
            assertEquals(0, run(node, p.name()), "rule test");
            assertTrue(Files.isRegularFile(p.data("arc3")));

            parameters(node, p.name(), false, "arc9");
            assertEquals(1, run(node, p.name()), "rule test without data");
        }
    }
}
