package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3 (REQ-5)
// C4.5 M노드(XMBMNodeC45)의 트리 생성과 규칙 생성 결과를 고정합니다.
// _par 키와 결과 arc 메타는 클라이언트(XMMNodeC45DLG.WriteParameter, MakeMetaFileForLearnData)와 같은 순서로 씁니다.
// 규칙 생성은 규칙이 100개를 넘으면 XMCRules.NewRule이 새 배열 칸을 채우지 않아 NPE로 끝나므로(레거시 결함),
// 규칙이 적게 나오는 입력 열 두 개로 고정합니다.
class C45CharacterizationTest {

    private static final String MODEL = "c45m";
    private static final String CLASS = "class";

    private static XmTestProject prepare(Path tmp) {
        XmTestProject p = new XmTestProject(tmp, "prj");
        assertTrue(p.extractCsv("c45_data_adult.csv", 1, XmTestProject.types("age", "INTEGER", "fnlwgt", "INTEGER",
                "education-num", "INTEGER", "capital-gain", "INTEGER", "capital-loss", "INTEGER", "hours-per-week",
                "INTEGER"), true, "yyyy-MM-dd") > 0);
        return p;
    }

    private static void writeParameters(XMBMNodeC45 node, String project, boolean treeGen, String[] inputs,
            String[] inputTypes) {
        writeParameters(node, project, treeGen, inputs, inputTypes, "2");
    }

    private static void writeParameters(XMBMNodeC45 node, String project, boolean treeGen, String[] inputs,
            String[] inputTypes, String minObs) {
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
        node.Write_setProfile("MINOBS", minObs);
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
        writeResultArcMeta(node, project, "arc2", columns);
        writeResultArcMeta(node, project, "arc3", columns);
    }

    private static void writeResultArcMeta(XMBMNodeC45 node, String project, String resultArc, String[] columns) {
        int inputs = columns.length - 1;
        node.Read_setFileStatus(project, "arc1");
        node.Write_setFileStatus(project, resultArc);
        node.Write_setProfile("DATA_FILE", resultArc);
        node.Write_setProfile("NUMBER_OF_ROWS", node.Read_getProfile("NUMBER_OF_ROWS"));
        node.Write_setProfile("NUMBER_OF_COLUMNS", Integer.toString(inputs + 2));
        String[] list = new String[inputs + 2];
        String[] index = new String[inputs + 2];
        for (int i = 0; i <= inputs; i++) {
            list[i] = columns[i];
            index[i] = Integer.toString(i + 1);
        }
        list[inputs + 1] = "Estimate_Value";
        index[inputs + 1] = Integer.toString(inputs + 2);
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

    private static String dump(XmTestProject p, XMBMNodeC45 node, boolean tree) {
        TableDump d = new TableDump();
        if (tree) {
            int size = node.GetTreeSize();
            d.section("tree view (" + size + ")");
            // 트리 문자열은 가지 줄이 공백으로 끝나므로, 줄 끝 공백이 골든에 남지 않도록 대괄호로 감쌉니다.
            for (int i = 0; i < size; i++) {
                d.line(node.GetIndentNum(i) + " [" + node.GetTreeString(i) + "]");
            }
        }
        d.rows(p.name(), "arc2", false);
        d.rows(p.name(), "arc3", false);
        d.tree(p.projectDir(), Set.of());
        return d.toString();
    }

    @Test
    void treeLearnAndTest(@TempDir Path tmp) {
        try (XmTestProject p = prepare(tmp)) {
            XMBMNodeC45 node = new XMBMNodeC45();
            writeParameters(node, p.name(), true, new String[] {"age", "workclass", "education", "sex",
                "hours-per-week"}, new String[] {"INTEGER", "STRING", "STRING", "STRING", "INTEGER"});
            node.Setm_sProjectName(p.name());
            node.Setms_modelname(MODEL);
            assertEquals(1, node.GetPBMin());
            assertEquals(50, node.GetPBMax());
            assertEquals(0, node.Run());
            assertTrue(Files.isRegularFile(p.projectDir().resolve("data/" + MODEL + ".tree")));
            assertEquals(p.userDir() + "/", XmTestProject.readMetaValue(p.meta(MODEL + "_par"), "PROJECT_PASS"));
            Golden.assertMatches("c45/tree.txt", dump(p, node, true));
        }
    }

    private static XMBMNodeC45 runTree(XmTestProject p, String minObs) {
        XMBMNodeC45 node = new XMBMNodeC45();
        writeParameters(node, p.name(), true, new String[] {"age", "workclass", "education", "sex",
            "hours-per-week"}, new String[] {"INTEGER", "STRING", "STRING", "STRING", "INTEGER"}, minObs);
        node.Setm_sProjectName(p.name());
        node.Setms_modelname(MODEL);
        node.GetPBMin();
        node.GetPBMax();
        assertEquals(0, node.Run());
        return node;
    }

    private static List<String> treeLines(XMBMNodeC45 node) {
        int size = node.GetTreeSize();
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            lines.add(node.GetIndentNum(i) + " [" + node.GetTreeString(i) + "]");
        }
        return lines;
    }

    // SPEC-20261224-legacy-progress-tree-ui AC-2 (REQ-2)
    // Run하지 않은 새 객체도 프로젝트·모델 이름만으로 <minerdir>/xmminer/user/<project>/data/<model>.tree를 읽습니다.
    @Test
    void treeViewFromFreshObject(@TempDir Path tmp) {
        try (XmTestProject p = prepare(tmp)) {
            List<String> expected = treeLines(runTree(p, "2"));
            assertFalse(expected.isEmpty());
            XMBMNodeC45 fresh = new XMBMNodeC45();
            fresh.Setm_sProjectName(p.name());
            fresh.Setms_modelname(MODEL);
            List<String> actual = assertDoesNotThrow(() -> treeLines(fresh));
            assertEquals(expected, actual);
        }
    }

    // SPEC-20261224-legacy-progress-tree-ui AC-2 (REQ-3)
    // 트리 파일을 읽지 못하면 비어 있는 트리 보기로 NPE를 내지 않고, 파일 경로를 담은 예외로 알립니다.
    @Test
    void treeViewOfUnknownModelFailsClearly(@TempDir Path tmp) {
        try (XmTestProject p = prepare(tmp)) {
            XMBMNodeC45 fresh = new XMBMNodeC45();
            fresh.Setm_sProjectName(p.name());
            fresh.Setms_modelname("nosuchmodel");
            IllegalStateException e = assertThrows(IllegalStateException.class, fresh::GetTreeSize);
            assertTrue(e.getMessage().contains("nosuchmodel.tree"), e.getMessage());
        }
    }

    // SPEC-20261224-legacy-progress-tree-ui AC-3 (REQ-4)
    // MINOBS가 행 수보다 크면 C4.5는 뿌리를 잎 하나로 둡니다. 그 트리는 들여쓰기 0의 한 줄입니다.
    @Test
    void singleLeafTree(@TempDir Path tmp) {
        try (XmTestProject p = prepare(tmp)) {
            XMBMNodeC45 node = runTree(p, "100000");
            int size = assertDoesNotThrow(node::GetTreeSize);
            assertEquals(1, size);
            assertEquals(0, node.GetIndentNum(0));
            assertTrue(node.GetTreeString(0).startsWith("   "), node.GetTreeString(0));
        }
    }

    @Test
    void ruleLearnAndTest(@TempDir Path tmp) {
        try (XmTestProject p = prepare(tmp)) {
            XMBMNodeC45 node = new XMBMNodeC45();
            writeParameters(node, p.name(), false, new String[] {"workclass", "sex"},
                    new String[] {"STRING", "STRING"});
            node.Setm_sProjectName(p.name());
            node.Setms_modelname(MODEL);
            node.GetPBMin();
            node.GetPBMax();
            assertEquals(0, node.Run());
            assertTrue(Files.isRegularFile(p.projectDir().resolve("data/" + MODEL + ".rule")));
            Golden.assertMatches("c45/rule.txt", dump(p, node, false));
        }
    }
}
