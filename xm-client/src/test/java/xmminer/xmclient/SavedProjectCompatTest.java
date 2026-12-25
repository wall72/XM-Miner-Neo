package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.InputStream;
import java.io.ObjectInputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;

// SPEC-20261225-rest-cutover AC-7 (REQ-7)
// saved-by-c11d.xmf는 이 변경 전 코드(112c609)의 XMMinerFrame.writeProject가 저장한 파일입니다. 노드 13종
// 전부와 연결 10개를 담습니다. 다시 만들지 않습니다(새 코드로 만들면 호환을 확인하지 못합니다).
class SavedProjectCompatTest {

    private static final String FIXTURE = "saved-by-c11d.xmf";

    // 고치기 전 판이 저장한 그대로의 값입니다: 노드 클래스, 고유 ID, 이름, 위치.
    private static final List<String> NODES = List.of(
            "xmxnode.xmxnodefile.XMXNodeFile 0 file-node 40,50",
            "xmxnode.xmxnodedb.XMXNodeDB 1 DB Extract 100,60",
            "xmdnode.xmdnodesampling.XMDNodeSampling 2 sampling-node 160,70",
            "xmdnode.xmdnodepartitioning.XMDNodePartitioning 3 Partitioning 220,80",
            "xmdnode.xmdnodecalculate.XMDNodeCalculate 4 Calculate 280,90",
            "xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect 5 Column Select 340,100",
            "xmdnode.xmdnodedataquery.XMDNodeDataQuery 6 Data Query 400,110",
            "xmmnode.xmmnoderegression.XMMNodeRegression 7 Regression 460,120",
            "xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule 8 Association 520,130",
            "xmmnode.xmmnodesequencerule.XMMNodeSequenceRule 9 Sequence 580,140",
            "xmmnode.xmmnodec45.XMMNodeC45 10 C45 640,150",
            "xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork 11 NN 700,160",
            "XMVNode 12 Data 760,170");

    // 연결: 시작 노드 ID -> 끝 노드 ID.
    private static final List<String> ARCS = List.of(
            "0->2", "1->6", "2->3", "2->5", "3->7", "3->10", "5->11", "6->8", "6->9", "4->12");

    private static Object value(Object owner, Class<?> declaring, String name) throws Exception {
        Field f = declaring.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    private static XMGraph open() throws Exception {
        try (InputStream in = SavedProjectCompatTest.class.getResourceAsStream(FIXTURE)) {
            assertNotNull(in, FIXTURE);
            try (ObjectInputStream objects = new ObjectInputStream(in)) {
                return (XMGraph) objects.readObject();
            }
        }
    }

    @Test
    void savedProjectOpensWithTheSameNodesAndArcs() throws Exception {
        XMGraph graph = open();

        List<String> nodes = new ArrayList<>();
        for (int i = 0; i < graph.GetNodeSize(); i++) {
            XMNode node = (XMNode) graph.GetNodeAt(i);
            nodes.add(node.getClass().getName().substring("xmminer.xmclient.xmgraph.".length()) + " "
                    + node.GetUniqueId() + " " + node.GetName() + " " + node.m_pos.x + "," + node.m_pos.y);
        }
        assertEquals(NODES, nodes);

        Class<?> arcClass = Class.forName("xmminer.xmclient.xmgraph.XMArc");
        List<String> arcs = new ArrayList<>();
        for (int i = 0; i < graph.GetArcSize(); i++) {
            XMGraphElement arc = graph.GetArcAt(i);
            XMGraphElement from = (XMGraphElement) value(arc, arcClass, "m_fromNode");
            XMGraphElement to = (XMGraphElement) value(arc, arcClass, "m_toNode");
            // 연결은 사본이 아니라 그래프의 노드 객체를 가리켜야 합니다.
            assertEquals(from, graph.GetUniqueNode(from.GetUniqueId()));
            assertEquals(to, graph.GetUniqueNode(to.GetUniqueId()));
            arcs.add(from.GetUniqueId() + "->" + to.GetUniqueId());
        }
        assertEquals(ARCS, arcs);
    }

    // 노드의 대화상자 필드는 기본 직렬화 대상이라 저장본에 화면 객체가 섞일 수 있습니다. 그래서 XMMinerFrame의
    // 직렬화 버전도 112c609가 계산하던 값이어야 합니다.
    @Test
    void frameKeepsTheSerialVersionOfTheSavingBuild() {
        assertEquals(-3291480481749689583L,
                java.io.ObjectStreamClass.lookup(XMMinerFrame.class).getSerialVersionUID());
    }

    @Test
    void savedProjectKeepsNodeSettings() throws Exception {
        XMGraph graph = open();

        Object file = graph.GetUniqueNode(0);
        Object info = value(file, file.getClass(), "info");
        assertEquals(";", value(info, info.getClass(), "delimiter"));
        assertEquals(3, value(info, info.getClass(), "numberOfColumns"));
        Object sampling = graph.GetUniqueNode(2);
        assertEquals(17, value(sampling, sampling.getClass(), "sampling_number"));
        Object neural = graph.GetUniqueNode(11);
        assertEquals(321, value(neural, neural.getClass(), "m_EndingEpoch"));
    }
}
