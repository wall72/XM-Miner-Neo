package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-7, AC-8 (REQ-9)
// 신경망 M노드(XMBMNodeNeuralNetwork)는 가중치를 Random(currentTimeMillis)로 초기화하므로 골든 대신 불변식을 검사합니다.
// 작은 ENDINGEPOCH로 xor.csv를 학습하고 같은 arc로 테스트한 뒤: Run()이 0이고, 결과 arc 행 수가 테스트 행 수와 같고,
// 결과 열이 입력 열과 출력 열이며, GetTSSValue()가 유한하고 0 이상입니다.
// _par 키는 클라이언트(XMMNodeNeuralDialog)가 쓰는 키와 순서를 따릅니다.
class NeuralNetworkInvariantTest {

    private static final String NETWORK = "nnm";

    @Test
    void learnAndTestKeepShapeAndFiniteError(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long rows = p.extractCsv("xor.csv", 1, XmTestProject.types("x1", "INTEGER", "x2", "INTEGER", "x3",
                    "INTEGER"), true, "yyyy-MM-dd");
            assertEquals(4, rows);
            XMBMNodeNeuralNetwork node = new XMBMNodeNeuralNetwork();
            String par = NETWORK + "_par";
            String prj = p.name();
            node.setProfile(prj, par, "PROJECT_NAME", prj);
            node.setProfile(prj, par, "PROJECT_PATH", p.userDir() + "/");
            node.setProfile(prj, par, "NETWORK_NAME", NETWORK);
            node.setProfile(prj, par, "METHODLEARN", "true");
            node.setProfile(prj, par, "METHODTEST", "true");
            node.setProfile(prj, par, "LEARNDATA", "arc1");
            node.setProfile(prj, par, "TESTDATA", "arc1");
            node.setProfile(prj, par, "LEARNRESULT", "arc2");
            node.setProfile(prj, par, "TESTRESULT", "arc3");
            node.setProfile(prj, par, "ERRORCRITERIA", "0.1");
            node.setProfile(prj, par, "ENDINGEPOCH", "20");
            node.setProfile(prj, par, "LEARNINGRATE", "0.5");
            node.setProfile(prj, par, "MOMENTUMRATE", "0.9");
            node.setProfile(prj, par, "HIDDENLAYERNUM", "1");
            node.setProfiles(prj, par, "HIDDENNODE", new String[] {"3"});
            node.setProfile(prj, par, "NUMBER_OF_LEARN_DATA_SET", Long.toString(rows));
            node.setProfile(prj, par, "NUMBER_OF_TEST_DATA_SET", Long.toString(rows));
            node.setProfiles(prj, par, "INPUT_COLUMN_LIST", new String[] {"x1", "x2"});
            node.setProfiles(prj, par, "OUTPUT_COLUMN_LIST", new String[] {"x3"});
            node.setProfiles(prj, par, "INPUT_COLUMN_TYPE", new String[] {"INTEGER", "INTEGER"});
            node.setProfiles(prj, par, "OUTPUT_COLUMN_TYPE", new String[] {"INTEGER"});
            node.setProfiles(prj, par, "INPUT_TRANS_METHOD", new String[] {"Normalize", "Normalize"});
            node.setProfiles(prj, par, "OUTPUT_TRANS_METHOD", new String[] {"Normalize"});
            node.setSchema(prj, par);
            node.setParameterFileName(par);
            node.setProjectName(prj, "arc3");
            node.GetPBMin();
            node.GetPBMax();
            assertEquals(0, node.Run());

            for (String arc : new String[] {"arc2", "arc3"}) {
                assertEquals(Long.toString(rows), XmTestProject.readMetaValue(p.meta(arc), "NUMBER_OF_ROWS"),
                        arc + " NUMBER_OF_ROWS");
                assertEquals("x1^x2^x3", XmTestProject.readMetaValue(p.meta(arc), "COLUMN_LIST"), arc + " 열");
            }
            List<String> result = TableDump.readRows(prj, "arc3");
            assertEquals(rows, result.size(), "테스트 결과 행 수");
            for (String r : result) {
                assertEquals(3, r.split("\\|", -1).length, "결과 행의 열 수: " + r);
            }
            float tss = node.GetTSSValue();
            assertTrue(Float.isFinite(tss) && tss >= 0f, "TSS가 유한한 0 이상 값이 아닙니다: " + tss);
        }
    }
}
