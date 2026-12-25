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
import xmminer.xmserver.xmlib.XMBCORBATable;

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

    // SPEC-20261224-model-node-defects AC-2 (REQ-5)
    // STRING으로 읽은 fnlwgt를 One of N으로 바꾸면 입력 노드가 299개를 넘습니다. 학습과 테스트 arc는 따로입니다.
    // 수정 전에는 300으로 고정한 층 배열에서 ArrayIndexOutOfBoundsException이 나 Run()이 -1이었습니다.
    @Test
    void oneOfNInputOverLegacyNodeLimitLearnsAndTests(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long learnRows = extractAdult(p, 1);
            long testRows = extractAdult(p, 4);
            XMBMNodeNeuralNetwork node = new XMBMNodeNeuralNetwork();
            String[] methods = {"Normalize", "One of N Codes"};
            String par = writeAdultParameters(node, p, "arc1", "arc4", learnRows, testRows,
                    new String[] {"age", "fnlwgt"}, new String[] {"INTEGER", "STRING"}, methods);
            int run = runNode(node, p, par);
            // 신경망 메타는 학습 정규화 때 생기므로 실행 뒤에 노드 수를 셉니다.
            int inputNodes = inputNodeCount(p, "arc1", methods);
            assertTrue(inputNodes > 299, "입력 노드 수가 옛 한도를 넘지 않습니다: " + inputNodes);
            assertEquals(0, run);
            assertResultRows(p, "arc3", testRows);
        }
    }

    // SPEC-20261224-model-node-defects AC-3 (REQ-6)
    // One of N 열 둘을 학습과 같은 arc로 테스트합니다. 수정 전에는 테스트 모드가 학습의 고유값 파일을 지운 뒤
    // 자기 자신을 복사해 INPUT_COLUMN_SIZE가 -1이 되고, 입력 노드 수(-1 + -1)로 배열을 잡다
    // NegativeArraySizeException이 나 Run()이 -1이었습니다.
    @Test
    void oneOfNTestOnLearnArcKeepsUniqueValues(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long rows = extractAdult(p, 1);
            XMBMNodeNeuralNetwork node = new XMBMNodeNeuralNetwork();
            String par = writeAdultParameters(node, p, "arc1", "arc1", rows, rows,
                    new String[] {"workclass", "education"}, new String[] {"STRING", "STRING"},
                    new String[] {"One of N Codes", "One of N Codes"});
            assertEquals(0, runNode(node, p, par));
            assertResultRows(p, "arc3", rows);
            String sizes = XmTestProject.readMetaValue(p.meta("arc1_neural_network"), "INPUT_COLUMN_SIZE");
            assertTrue(sizes != null && !List.of(sizes.split("\\^", -1)).contains("-1"),
                    "INPUT_COLUMN_SIZE에 -1이 있습니다: " + sizes);
        }
    }

    // SPEC-20261224-model-node-defects AC-9 (REQ-9)
    // 파일 노드를 Run하기 전에 신경망 속성을 설정하면 클라이언트(XMMNodeNeuralDialog)가 파일 노드 임시 메타의 행 수
    // (옛 판은 머리 줄을 포함해 1 많았음)를 _par NUMBER_OF_LEARN/TEST_DATA_SET에 넣고, 서버 setSchema가 그 값을
    // 결과 arc 메타 NUMBER_OF_ROWS로 씁니다. 수정 전에는 결과 메타가 행 수+1로 남아 행이 뒤섞였습니다.
    @Test
    void resultMetasCountWrittenRowsWhenParameterRowsAreOff(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long rows = extractAdult(p, 1);
            assertEquals(Long.toString(rows), XmTestProject.readMetaValue(p.meta("arc1"), "NUMBER_OF_ROWS"));
            XMBMNodeNeuralNetwork node = new XMBMNodeNeuralNetwork();
            String[] inputs = {"age"};
            String par = writeAdultParameters(node, p, "arc1", "arc1", rows + 1, rows + 1, inputs,
                    new String[] {"INTEGER"}, new String[] {"Normalize"});
            assertEquals(0, runNode(node, p, par));

            String[] input2 = queryRows(p, "arc1", inputs)[1];
            String[] resultColumns = {"age", "class"};
            for (String arc : new String[] {"arc2", "arc3"}) {
                assertEquals(Long.toString(rows), XmTestProject.readMetaValue(p.meta(arc), "NUMBER_OF_ROWS"),
                        arc + " NUMBER_OF_ROWS");
                assertEquals(String.join("^", resultColumns), XmTestProject.readMetaValue(p.meta(arc),
                        "COLUMN_LIST"), arc + " 열");
                String[][] result = queryRows(p, arc, resultColumns);
                assertEquals(rows, result.length, arc + " 행 수");
                for (int i = 0; i < result.length; i++) {
                    assertEquals(resultColumns.length, result[i].length, arc + " " + (i + 1) + "번째 행의 열 수");
                }
                for (int c = 0; c < inputs.length; c++) {
                    assertEquals(input2[c], result[1][c], arc + " 2번째 행의 " + inputs[c]);
                }
            }
        }
    }

    // 결과 V노드처럼 CORBA 표(XMBCORBATable)로 메타의 행 수만큼 읽습니다.
    private static String[][] queryRows(XmTestProject p, String arc, String[] columns) {
        XMBCORBATable t = new XMBCORBATable();
        assertEquals(0, t.Initialize(p.userDir() + "/", p.name(), arc, 0));
        t.SetQueryColumns(columns);
        String[][] rows = t.GetRows(0, t.GetNumberOfRows());
        t.Finalize();
        assertTrue(rows != null, arc + " 행");
        return rows;
    }

    private static long extractAdult(XmTestProject p, int arcId) {
        long rows = p.extractCsv("c45_data_adult.csv", arcId, XmTestProject.types("age", "INTEGER"), true,
                "yyyy-MM-dd");
        assertTrue(rows > 0, "arc" + arcId + " 추출 실패");
        return rows;
    }

    // ENDINGEPOCH 1로 학습을 한 번만 돌려 실행 시간을 줄입니다. 출력은 class(One of N)입니다.
    private static String writeAdultParameters(XMBMNodeNeuralNetwork node, XmTestProject p, String learnArc,
            String testArc, long learnRows, long testRows, String[] inputs, String[] inputTypes,
            String[] inputMethods) {
        String par = NETWORK + "_par";
        String prj = p.name();
        node.setProfile(prj, par, "PROJECT_NAME", prj);
        node.setProfile(prj, par, "PROJECT_PATH", p.userDir() + "/");
        node.setProfile(prj, par, "NETWORK_NAME", NETWORK);
        node.setProfile(prj, par, "METHODLEARN", "true");
        node.setProfile(prj, par, "METHODTEST", "true");
        node.setProfile(prj, par, "LEARNDATA", learnArc);
        node.setProfile(prj, par, "TESTDATA", testArc);
        node.setProfile(prj, par, "LEARNRESULT", "arc2");
        node.setProfile(prj, par, "TESTRESULT", "arc3");
        node.setProfile(prj, par, "ERRORCRITERIA", "0.1");
        node.setProfile(prj, par, "ENDINGEPOCH", "1");
        node.setProfile(prj, par, "LEARNINGRATE", "0.5");
        node.setProfile(prj, par, "MOMENTUMRATE", "0.9");
        node.setProfile(prj, par, "HIDDENLAYERNUM", "1");
        node.setProfiles(prj, par, "HIDDENNODE", new String[] {"2"});
        node.setProfile(prj, par, "NUMBER_OF_LEARN_DATA_SET", Long.toString(learnRows));
        node.setProfile(prj, par, "NUMBER_OF_TEST_DATA_SET", Long.toString(testRows));
        node.setProfiles(prj, par, "INPUT_COLUMN_LIST", inputs);
        node.setProfiles(prj, par, "OUTPUT_COLUMN_LIST", new String[] {"class"});
        node.setProfiles(prj, par, "INPUT_COLUMN_TYPE", inputTypes);
        node.setProfiles(prj, par, "OUTPUT_COLUMN_TYPE", new String[] {"STRING"});
        node.setProfiles(prj, par, "INPUT_TRANS_METHOD", inputMethods);
        node.setProfiles(prj, par, "OUTPUT_TRANS_METHOD", new String[] {"One of N Codes"});
        return par;
    }

    private static int runNode(XMBMNodeNeuralNetwork node, XmTestProject p, String par) {
        node.setSchema(p.name(), par);
        node.setParameterFileName(par);
        node.setProjectName(p.name(), "arc3");
        node.GetPBMin();
        node.GetPBMax();
        return node.Run();
    }

    // 학습 뒤 신경망 메타의 열별 노드 수를 더합니다(XMNNFile.getInNodeNum처럼 One of N은 INPUT_COLUMN_SIZE, 나머지는 1).
    private static int inputNodeCount(XmTestProject p, String learnArc, String[] methods) {
        String[] sizes = XmTestProject.readMetaValue(p.meta(learnArc + "_neural_network"), "INPUT_COLUMN_SIZE")
                .split("\\^", -1);
        int nodes = 0;
        for (int i = 0; i < methods.length; i++) {
            nodes += "One of N Codes".equals(methods[i]) ? Integer.parseInt(sizes[i]) : 1;
        }
        return nodes;
    }

    private static void assertResultRows(XmTestProject p, String arc, long expected) {
        List<String> result = TableDump.readRows(p.name(), arc);
        assertEquals(expected, result.size(), arc + " 행 수");
        for (String r : result) {
            assertEquals(3, r.split("\\|", -1).length, "결과 행의 열 수: " + r);
        }
    }
}
