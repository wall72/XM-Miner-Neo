package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRule;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// 연관 규칙 M노드(XMBMNodeAssociationRule)의 규칙 행을 고정합니다. 규칙 행은 Hashtable 순서로 나오므로 정렬합니다(D-3).
// _asso_par 키는 클라이언트(assoInputDialog)와 같고, PROJECT_PATH는 노드가 minerdir 기준으로 바꿔 씁니다.
// AssoRule.java:47의 "\\" 경로는 쓰기와 읽기가 같은 문자열이라 동작하므로 그대로 고정합니다(Non-goal).
class AssociationRuleCharacterizationTest {

    private static final String MODEL = "asm";

    @Test
    void transactionTableRules(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("asso.csv", 1, XmTestProject.types("TID", "INTEGER"), true, "yyyy-MM-dd") > 0);
            XMBMNodeAssociationRule node = new XMBMNodeAssociationRule();
            String par = MODEL + "_asso_par";
            String rule = MODEL + "_asso_rule";
            node.setProfile(p.name(), par, "PROJECT_NAME", p.name());
            node.setProfile(p.name(), par, "PROJECT_PATH", "client-value-is-replaced");
            node.setProfile(p.name(), par, "METAFILE_NAME", "arc1");
            node.setProfile(p.name(), par, "MODEL_NAME", MODEL);
            node.setProfile(p.name(), par, "MIN_SUP_TYPE", "0");
            node.setProfile(p.name(), par, "MIN_SUP", "2");
            node.setProfile(p.name(), par, "NUMBER_OF_TRANS", "27");
            node.setProfile(p.name(), par, "MIN_CONF", "0.5");
            node.setProfile(p.name(), par, "DB_TYPE", "2");
            node.setProfile(p.name(), par, "TRANSID_FLD", "TID");
            node.setProfile(p.name(), par, "TARGET_FLD", "Items");
            node.setSchema(p.name(), rule);
            node.setParameterFileName(par);
            node.setProjectName(p.name(), rule);
            assertEquals(1, node.GetPBMin());
            assertEquals(100, node.GetPBMax());
            assertEquals(0, node.Run());
            assertEquals(6, node.getTransNumber());
            assertEquals("true", node.getIsRuleComplete(p.name(), par));
            String rows = XmTestProject.readMetaValue(p.meta(rule), "NUMBER_OF_ROWS");
            assertNotNull(rows, rule + " 메타에 NUMBER_OF_ROWS가 없습니다");
            assertTrue(Integer.parseInt(rows) > 0, "연관 규칙이 하나도 없습니다");
            TableDump d = new TableDump();
            d.rows(p.name(), rule, true);
            d.tree(p.userDir(), Set.of(rule + ".data", rule + ".cidx", rule + ".ridx", MODEL + "_asso_trans.data",
                    MODEL + "_asso_trans.cidx", MODEL + "_asso_trans.ridx"));
            Golden.assertMatches("association/asso.txt", d.toString());
        }
    }
}
