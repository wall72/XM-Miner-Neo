package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20261224-model-node-defects AC-8 (REQ-8)
// 파일 노드를 Run하기 전에 C4.5 속성을 설정하면 클라이언트(XMMNodeC45DLG.MakeMetaFileForLearnData/TestData)가
// 파일 노드 임시 메타의 행 수를 결과 arc 메타에 복사합니다. 옛 판의 임시 값은 머리 줄을 포함해 1 많았고, 지금도
// 설정 뒤 원본이 바뀌면 추출 행 수와 다를 수 있습니다.
// 이 테스트는 결과 arc 메타의 NUMBER_OF_ROWS를 추출 행 수+1로 미리 써서 그 상태를 재현합니다.
// 수정 전에는 결과 메타가 행 수+1로 남아 CXMDataQuerier가 .nidx 항목 크기를 잘못 계산해 행이 뒤섞였습니다.
// _par 키와 결과 arc 메타는 C45CharacterizationTest와 같은 순서로 씁니다.
class C45ResultRowCountTest {

    private static final String MODEL = "c45m";
    private static final String CLASS = "class";

    @Test
    void treeResultMetasCountWrittenRows(@TempDir Path tmp) {
        assertResultRowCount(tmp, true, new String[] {"age", "workclass", "education", "sex", "hours-per-week"},
                new String[] {"INTEGER", "STRING", "STRING", "STRING", "INTEGER"});
    }

    // 규칙 생성은 규칙이 100개를 넘으면 NPE로 끝나므로(레거시 결함) 규칙이 적게 나오는 입력 열 두 개로 실행합니다.
    @Test
    void ruleResultMetasCountWrittenRows(@TempDir Path tmp) {
        assertResultRowCount(tmp, false, new String[] {"workclass", "sex"}, new String[] {"STRING", "STRING"});
    }

    private static void assertResultRowCount(Path tmp, boolean treeGen, String[] inputs, String[] inputTypes) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long rows = p.extractCsv("c45_data_adult.csv", 1, XmTestProject.types("age", "INTEGER", "fnlwgt",
                    "INTEGER", "education-num", "INTEGER", "capital-gain", "INTEGER", "capital-loss", "INTEGER",
                    "hours-per-week", "INTEGER"), true, "yyyy-MM-dd");
            assertTrue(rows > 1, "추출 행 수: " + rows);
            assertEquals(Long.toString(rows), XmTestProject.readMetaValue(p.meta("arc1"), "NUMBER_OF_ROWS"));
            XMBMNodeC45 node = new XMBMNodeC45();
            String[] columns = writeParameters(node, p.name(), treeGen, inputs, inputTypes, rows + 1);
            assertEquals(Long.toString(rows + 1), XmTestProject.readMetaValue(p.meta("arc2"), "NUMBER_OF_ROWS"));
            node.Setm_sProjectName(p.name());
            node.Setms_modelname(MODEL);
            node.GetPBMin();
            node.GetPBMax();
            assertEquals(0, node.Run());

            String[] input2 = readRows(p, "arc1", columns)[1];
            for (String arc : new String[] {"arc2", "arc3"}) {
                assertEquals(Long.toString(rows), XmTestProject.readMetaValue(p.meta(arc), "NUMBER_OF_ROWS"),
                        arc + " NUMBER_OF_ROWS");
                String[][] result = readRows(p, arc, resultColumns(columns));
                assertEquals(rows, result.length, arc + " 행 수");
                for (int i = 0; i < result.length; i++) {
                    assertEquals(columns.length + 1, result[i].length, arc + " " + (i + 1) + "번째 행의 열 수");
                }
                for (int c = 0; c < columns.length; c++) {
                    assertEquals(input2[c], result[1][c], arc + " 2번째 행의 " + columns[c]);
                }
                assertNotNull(result[1][columns.length], arc + " 2번째 행의 추정값");
                assertFalse(result[1][columns.length].isEmpty(), arc + " 2번째 행의 추정값");
            }
        }
    }

    // 결과 V노드처럼 CORBA 표(XMBCORBATable)로 메타의 행 수만큼 읽습니다.
    private static String[][] readRows(XmTestProject p, String arc, String[] columns) {
        XMBCORBATable t = new XMBCORBATable();
        assertEquals(0, t.Initialize(p.userDir() + "/", p.name(), arc, 0));
        t.SetQueryColumns(columns);
        String[][] rows = t.GetRows(0, t.GetNumberOfRows());
        t.Finalize();
        assertNotNull(rows, arc + " 행");
        return rows;
    }

    private static String[] resultColumns(String[] columns) {
        String[] list = new String[columns.length + 1];
        System.arraycopy(columns, 0, list, 0, columns.length);
        list[columns.length] = "Estimate_Value";
        return list;
    }

    private static String[] writeParameters(XMBMNodeC45 node, String project, boolean treeGen, String[] inputs,
            String[] inputTypes, long resultRows) {
        node.Write_setFileStatus(project, MODEL + "_par");
        node.Write_setProfile("PROJECT_PASS", "client-value-is-replaced");
        node.Write_setProfile("TREEGEN", Boolean.toString(treeGen));
        node.Write_setProfile("METHODLEARN", "true");
        node.Write_setProfile("METHODTEST", "true");
        node.Write_setProfile("LEARNDATA", "arc1");
        node.Write_setProfile("TESTDATA", "arc1");
        node.Write_setProfile("LEARNRESULT", "arc2");
        node.Write_setProfile("TESTRESULT", "arc3");
        node.Write_setProfile("METHODSTATUS", "0");
        node.Write_setProfile("MINOBS", "2");
        node.Write_setProfile("CF", "0.25");
        node.Write_setProfile("SUBSET", "false");
        node.Write_setProfile("GAINRATIO", "false");
        node.Write_setProfile("REDUNDANCY", "1");
        node.Write_setProfile("SIGTHRESH", "0.05");
        node.Write_setProfile("SIGTEST", "false");
        String[] columns = new String[inputs.length + 1];
        String[] types = new String[inputs.length + 1];
        System.arraycopy(inputs, 0, columns, 0, inputs.length);
        System.arraycopy(inputTypes, 0, types, 0, inputs.length);
        columns[inputs.length] = CLASS;
        types[inputs.length] = "STRING";
        node.Write_setProfiles("COLUMN_LIST", columns);
        node.Write_setProfiles("COLUMN_TYPE", types);
        node.Write_close();
        writeResultArcMeta(node, project, "arc2", columns, resultRows);
        writeResultArcMeta(node, project, "arc3", columns, resultRows);
        return columns;
    }

    private static void writeResultArcMeta(XMBMNodeC45 node, String project, String resultArc, String[] columns,
            long resultRows) {
        int inputs = columns.length - 1;
        node.Read_setFileStatus(project, "arc1");
        node.Write_setFileStatus(project, resultArc);
        node.Write_setProfile("DATA_FILE", resultArc);
        node.Write_setProfile("NUMBER_OF_ROWS", Long.toString(resultRows));
        node.Write_setProfile("NUMBER_OF_COLUMNS", Integer.toString(inputs + 2));
        String[] list = resultColumns(columns);
        String[] index = new String[inputs + 2];
        for (int i = 0; i < index.length; i++) {
            index[i] = Integer.toString(i + 1);
        }
        node.Write_setProfiles("COLUMN_LIST", list);
        node.Write_setProfiles("COLUMN_INDEX", index);
        node.Write_setProfile("ROW_INDEX", resultArc);
        node.Write_setProfile("PREVIOUS_NODE", "XMMNODEC45");
        for (int i = 0; i <= inputs; i++) {
            node.Write_setProfile(columns[i], node.Read_getProfile(columns[i]));
        }
        node.Write_setProfile("Estimate_Value", node.Read_getProfile(CLASS));
        node.Write_close();
        node.Read_close();
    }
}
