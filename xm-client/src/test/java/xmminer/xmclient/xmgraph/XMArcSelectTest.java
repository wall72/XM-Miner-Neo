package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Dimension;
import java.awt.Point;

import org.junit.jupiter.api.Test;

// 클릭 선택(XMGraph.GetArcAt)은 수직·수평·대각선 화살표에서 모두 동작해야 합니다.
// 배율 48에서는 노드 좌표가 화면 좌표와 같습니다.
class XMArcSelectTest {

    private static XMNode node(String name, int x, int y) {
        XMNode node = new GraphFixtures.FakeNode(name, 0);
        node.m_pos = new Point(x, y);
        node.m_dim = new Dimension(20, 20);
        return node;
    }

    private static XMGraph connected(XMNode from, XMNode to) {
        XMGraph graph = GraphFixtures.graph(from, to);
        GraphFixtures.connect(graph, from, to);
        graph.m_scale = 48;
        return graph;
    }

    private static void assertSelected(XMGraph graph, int x, int y) {
        assertSame(graph.GetArcAt(0), graph.GetArcAt(new Point(x, y)), "(" + x + "," + y + ")");
    }

    private static void assertNotSelected(XMGraph graph, int x, int y) {
        assertNull(graph.GetArcAt(new Point(x, y)), "(" + x + "," + y + ")");
    }

    @Test
    void verticalArcIsSelectable() {
        // 선: (50,30)-(50,110)
        XMGraph graph = connected(node("a", 40, 10), node("b", 40, 110));

        assertSelected(graph, 50, 70);
        assertSelected(graph, 54, 70);
        assertSelected(graph, 46, 70);
        assertNotSelected(graph, 55, 70);
        assertNotSelected(graph, 45, 70);
        assertNotSelected(graph, 50, 130);
    }

    @Test
    void horizontalArcIsSelectable() {
        // 선: (30,50)-(110,50)
        XMGraph graph = connected(node("a", 10, 40), node("b", 110, 40));

        assertSelected(graph, 70, 50);
        assertSelected(graph, 70, 54);
        assertNotSelected(graph, 70, 55);
        assertNotSelected(graph, 130, 50);
    }

    @Test
    void diagonalArcIsSelectable() {
        // 선: (30,20)-(110,90)
        XMGraph graph = connected(node("a", 10, 10), node("b", 110, 80));

        assertSelected(graph, 70, 55);
        assertSelected(graph, 70, 57);
        assertNotSelected(graph, 100, 30);
    }
}
