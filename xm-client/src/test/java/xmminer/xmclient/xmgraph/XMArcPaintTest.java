package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.junit.jupiter.api.Test;

// 수평·수직 화살표는 경계 사각형의 높이 또는 너비가 0이어도 그려져야 합니다.
// 배율 48에서는 노드 좌표가 화면 좌표와 같습니다.
class XMArcPaintTest {

    private static final int SCALE = 48;
    private static final int SIZE = 200;
    private static final int BLACK = Color.BLACK.getRGB();
    private static final int WHITE = Color.WHITE.getRGB();

    private static XMNode node(String name, int x, int y) {
        XMNode node = new GraphFixtures.FakeNode(name, 0);
        node.m_pos = new Point(x, y);
        node.m_dim = new Dimension(20, 20);
        return node;
    }

    private static XMGraph connected(XMNode from, XMNode to) {
        XMGraph graph = GraphFixtures.graph(from, to);
        GraphFixtures.connect(graph, from, to);
        graph.m_scale = SCALE;
        return graph;
    }

    private static BufferedImage blankImage() {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, SIZE, SIZE);
        g.dispose();
        return image;
    }

    // 선 가운데 픽셀과, 선에서 3픽셀 떨어진 화살촉 내부 픽셀을 검사합니다.
    private static void assertArcDrawn(XMNode from, XMNode to, Point middle, Point arrowHead) {
        XMGraph graph = connected(from, to);
        BufferedImage image = blankImage();
        Graphics2D g = image.createGraphics();
        g.setClip(0, 0, SIZE, SIZE);

        int result = graph.GetArcAt(0).Paint(null, g, SCALE, g.getClipBounds());
        g.dispose();

        assertEquals(0, result);
        assertEquals(BLACK, image.getRGB(middle.x, middle.y), "선 가운데");
        assertEquals(BLACK, image.getRGB(arrowHead.x, arrowHead.y), "화살촉");
    }

    @Test
    void horizontalLeftToRightIsDrawn() {
        assertArcDrawn(node("a", 10, 40), node("b", 110, 40), new Point(70, 50), new Point(100, 53));
    }

    @Test
    void horizontalRightToLeftIsDrawn() {
        assertArcDrawn(node("a", 110, 40), node("b", 10, 40), new Point(70, 50), new Point(40, 53));
    }

    @Test
    void verticalTopToBottomIsDrawn() {
        assertArcDrawn(node("a", 40, 10), node("b", 40, 110), new Point(50, 70), new Point(53, 100));
    }

    @Test
    void verticalBottomToTopIsDrawn() {
        assertArcDrawn(node("a", 40, 110), node("b", 40, 10), new Point(50, 70), new Point(53, 40));
    }

    @Test
    void graphPaintDrawsHorizontalArc() {
        XMGraph graph = connected(node("a", 10, 40), node("b", 110, 40));
        BufferedImage image = blankImage();
        Graphics2D g = image.createGraphics();
        g.setClip(0, 0, SIZE, SIZE);

        graph.Paint(null, g);
        g.dispose();

        assertEquals(BLACK, image.getRGB(70, 50), "선 가운데");
        assertEquals(BLACK, image.getRGB(100, 53), "화살촉");
    }

    // 그래픽스에는 clip을 걸지 않고 clipBounds만 멀리 두어, Paint의 판정 자체를 검사합니다.
    private static void assertArcSkipped(XMNode from, XMNode to, Rectangle clipBounds) {
        XMGraph graph = connected(from, to);
        BufferedImage image = blankImage();
        Graphics2D g = image.createGraphics();

        int result = graph.GetArcAt(0).Paint(null, g, SCALE, clipBounds);
        g.dispose();

        assertEquals(1, result);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                assertEquals(WHITE, image.getRGB(x, y), "(" + x + "," + y + ")");
            }
        }
    }

    @Test
    void horizontalArcOutsideClipIsSkipped() {
        assertArcSkipped(node("a", 10, 40), node("b", 110, 40), new Rectangle(0, 100, SIZE, 50));
    }

    @Test
    void verticalArcOutsideClipIsSkipped() {
        assertArcSkipped(node("a", 40, 10), node("b", 40, 110), new Rectangle(100, 0, 50, SIZE));
    }
}
