package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.Component;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JMenuItem;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;

// SPEC-20261230-ui-language AC-4, AC-5 (REQ-6, REQ-7, REQ-8, REQ-9)
class XMNodeLanguageTest {

    // 저장 픽스처의 노드 13종 순서(고유 ID 0~12)대로의 기본 이름입니다.
    private static final List<String> ENGLISH = List.of("File Extract", "DB Extract", "Sampling", "Partitioning",
            "Calculate", "Column Select", "Data Query", "Regression", "Association", "Sequence", "C45", "NN", "Data");
    private static final List<String> KOREAN = List.of("파일추출", "DB추출", "데이터 추출", "데이터 분할", "컬럼 생성",
            "컬럼 선택", "데이터 선택", "회귀분석", "연관규칙", "순차패턴규칙", "C4.5", "인공신경망", "데이터");

    @AfterEach
    void english() {
        XMText.setLanguage(0);
    }

    private static List<XMNode> nodes() throws IOException, ClassNotFoundException {
        try (InputStream in = XMNodeLanguageTest.class.getResourceAsStream("/xmminer/xmclient/saved-by-c11d.xmf");
                ObjectInputStream objects = new ObjectInputStream(in)) {
            XMGraph graph = (XMGraph) objects.readObject();
            List<XMNode> nodes = new ArrayList<>();
            for (int i = 0; i < graph.GetNodeSize(); i++) {
                nodes.add((XMNode) graph.GetUniqueNode(i));
            }
            return nodes;
        }
    }

    private static List<String> names(List<XMNode> nodes) {
        return nodes.stream().map(XMNode::GetName).toList();
    }

    @Test
    void defaultNamesFollowTheLanguage() throws Exception {
        List<XMNode> nodes = nodes();
        nodes.forEach(node -> node.SetName(null));

        XMText.setLanguage(0);
        assertEquals(ENGLISH, names(nodes));
        XMText.setLanguage(1);
        assertEquals(KOREAN, names(nodes));
    }

    @Test
    void renamedNodesKeepTheirNames() throws Exception {
        List<XMNode> nodes = nodes();
        for (int i = 0; i < nodes.size(); i++) {
            nodes.get(i).SetName("mine " + i);
        }
        List<String> renamed = names(nodes);

        XMText.setLanguage(1);
        assertEquals(renamed, names(nodes));
    }

    private static List<String> menu(XMNode node) {
        XMGraph graph = new XMGraph();
        graph.AddNode(node);
        List<String> items = new ArrayList<>();
        for (Component c : node.CreatePopupMenu(null, graph).getComponents()) {
            if (c instanceof JMenuItem item) {
                items.add(item.getText());
            }
        }
        return items;
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    @Test
    void popupMenusFollowTheLanguage() throws Exception {
        List<XMNode> nodes = nodes();
        for (XMNode node : nodes) {
            XMText.setLanguage(0);
            List<String> english = menu(node);
            XMText.setLanguage(1);
            List<String> korean = menu(node);

            assertEquals(english.size(), korean.size());
            assertTrue(english.stream().noneMatch(XMNodeLanguageTest::hasHangul), english.toString());
            assertTrue(korean.stream().allMatch(XMNodeLanguageTest::hasHangul),
                    node.getClass().getSimpleName() + korean);
        }
    }

    @Test
    void theDataAndCommonMenusKeepTheirEnglishItems() throws Exception {
        List<XMNode> nodes = nodes();

        XMText.setLanguage(0);
        assertEquals(List.of("Properties", "Rename", "Connect"), menu(nodes.get(12)));
        assertEquals(List.of("Properties", "Rename", "Add Data", "Run alone", "Run to here"), menu(nodes.get(0)));
        XMText.setLanguage(1);
        assertEquals(List.of("설정", "이름 바꾸기", "연결"), menu(nodes.get(12)));
        assertEquals(List.of("설정", "이름 바꾸기", "데이터 추가", "단독 실행", "여기까지 실행"), menu(nodes.get(0)));
    }

    @Test
    void theUnconnectedDataNodeNoticeFollowsTheLanguage() throws Exception {
        XMVNode node = (XMVNode) nodes().get(12);
        XMGraph graph = new XMGraph();
        graph.AddNode(node);
        List<String> notices = new ArrayList<>();
        BiConsumer<JFrame, String> original = XMVNode.connectionNotice;
        XMVNode.connectionNotice = (owner, message) -> notices.add(message);
        try {
            XMText.setLanguage(0);
            node.Edit(null, graph);
            XMText.setLanguage(1);
            node.Edit(null, graph);
        } finally {
            XMVNode.connectionNotice = original;
        }

        assertEquals("No input node is connected.", notices.get(0));
        assertTrue(hasHangul(notices.get(1)), notices.get(1));
    }

    // XMNode·XMVNode의 나머지 안내는 headless에서 띄울 수 없어, 문구를 코드에 두지 않았는지 소스로 확인합니다.
    @Test
    void theNodeBaseClassesHoldNoNoticeText() throws Exception {
        for (String name : List.of("XMNode.java", "XMVNode.java")) {
            String code = Files.readString(Path.of(System.getProperty("xm.client.src.dir"),
                    "xmminer/xmclient/xmgraph", name)).replaceAll("//[^\n]*", "");
            for (String literal : List.of("\"Cannot get the schema", "\"No input node", "\"Data was not prepared",
                    "\"Initialization Error")) {
                assertFalse(code.contains(literal), name + " " + literal);
            }
        }
    }

    // 저장된 선택 이름과 지금 입력·출력 노드 이름으로 창을 열고, 콤보 네 개에서 고른 순번을 돌려줍니다.
    private static List<Integer> selected(String[] inputs, String[] outputs, String savedInput, String savedOutput) {
        XMMNodeNeuralNetwork node = NeuralNodeFields.node("unused");
        Class<?> type = XMMNodeNeuralNetwork.class;
        set(node, type, "m_InArcList", inputs);
        set(node, type, "m_OutArcList", outputs);
        set(node, type, "m_sSelectedLearnData", savedInput);
        set(node, type, "m_sSelectedTestData", savedInput);
        set(node, type, "m_sSelectedLearnOutput", savedOutput);
        set(node, type, "m_sSelectedTestOutput", savedOutput);
        NeuralNodeFields.Dialog dialog = NeuralNodeFields.open(node);
        return List.of("jComboBox_LearnInput", "jComboBox_TestInput", "jComboBox_LearnOutput", "jComboBox_TestOutput")
                .stream().map(box -> ((JComboBox<?>) NeuralNodeFields.dialog(dialog, box)).getSelectedIndex())
                .toList();
    }

    @Test
    void aSelectionSavedInEnglishIsFoundInKorean() {
        XMText.setLanguage(1);

        assertEquals(List.of(1, 1, 1, 1), selected(new String[] {"train", "데이터"}, new String[] {"out", "데이터"},
                "Data", "Data"));
    }

    @Test
    void aSelectionSavedInKoreanIsFoundInEnglish() {
        XMText.setLanguage(0);

        assertEquals(List.of(1, 1, 1, 1), selected(new String[] {"train", "Data"}, new String[] {"out", "Data"},
                "데이터", "데이터"));
    }

    @Test
    void anExactNameWinsOverTheOtherLanguageDefault() {
        assertEquals(List.of(1, 1, 1, 1), selected(new String[] {"데이터", "Data"}, new String[] {"데이터", "Data"},
                "Data", "Data"));
    }

    @Test
    void aRenamedNodeIsComparedAsItIs() {
        assertEquals(List.of(1, 1, 1, 1), selected(new String[] {"Data", "train"}, new String[] {"Data", "train"},
                "train", "train"));
    }

    @Test
    void anUnknownNameSelectsTheFirstNode() {
        assertEquals(List.of(0, 0, 0, 0), selected(new String[] {"a", "Data"}, new String[] {"b", "데이터"},
                "gone", "gone"));
        assertEquals(List.of(0, 0, 0, 0), selected(new String[] {"a", "b"}, new String[] {"c", "d"}, "Data", "데이터"));
        assertEquals(List.of(0, 0, 0, 0), selected(new String[] {"a", "Data"}, new String[] {"b", "Data"}, null, null));
    }
}
