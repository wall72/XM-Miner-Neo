package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    private static BufferedImage paintArc(XMGraph graph, int scale, Rectangle clip) {
        BufferedImage image = blankImage();
        Graphics2D g = image.createGraphics();
        g.setClip(clip);
        graph.GetArcAt(0).Paint(null, g, scale, g.getClipBounds());
        g.dispose();
        return image;
    }

    // 부분 repaint 결과는 clip 영역 안에서 전체 렌더링과 같아야 합니다.
    private static void assertClipMatchesFull(XMGraph graph, int scale, Rectangle clip) {
        BufferedImage full = paintArc(graph, scale, new Rectangle(0, 0, SIZE, SIZE));
        BufferedImage partial = paintArc(graph, scale, clip);

        int black = 0;
        for (int y = clip.y; y < clip.y + clip.height; y++) {
            for (int x = clip.x; x < clip.x + clip.width; x++) {
                assertEquals(full.getRGB(x, y), partial.getRGB(x, y), "(" + x + "," + y + ")");
                if (full.getRGB(x, y) == BLACK) {
                    black++;
                }
            }
        }
        assertTrue(black > 0, "clip 영역에 그릴 것이 있어야 합니다");
    }

    @Test
    void clipTouchingOnlyArrowHeadOfHorizontalArcIsRepainted() {
        assertClipMatchesFull(connected(node("a", 10, 40), node("b", 110, 40)), SCALE,
                new Rectangle(95, 52, 20, 10));
    }

    @Test
    void clipWithoutArrowTipOfHorizontalArcIsRepainted() {
        assertClipMatchesFull(connected(node("a", 10, 40), node("b", 110, 40)), SCALE,
                new Rectangle(95, 40, 14, 20));
    }

    @Test
    void clipTouchingOnlyArrowHeadOfVerticalArcIsRepainted() {
        assertClipMatchesFull(connected(node("a", 40, 10), node("b", 40, 110)), SCALE,
                new Rectangle(52, 95, 10, 20));
    }

    @Test
    void clipTouchingOnlySelectionRectIsRepainted() {
        // 배율 200에서 선은 y=24이고 시작점의 선택 표시는 y=18..29입니다.
        XMNode from = node("a", 1, 1);
        XMNode to = node("b", 30, 1);
        from.m_dim = new Dimension(10, 10);
        to.m_dim = new Dimension(10, 10);
        XMGraph graph = connected(from, to);
        graph.m_scale = 200;
        ((XMArc) graph.GetArcAt(0)).m_bSelected = true;

        assertClipMatchesFull(graph, 200, new Rectangle(39, 18, 12, 4));
    }

    // 길이 0인 선은 시작점 한 픽셀 외에는 아무것도 그리지 않아야 합니다.
    private static void assertNoArrowHead(XMNode from, XMNode to, Point point) {
        BufferedImage image = paintArc(connected(from, to), SCALE, new Rectangle(0, 0, SIZE, SIZE));

        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (x != point.x || y != point.y) {
                    assertEquals(WHITE, image.getRGB(x, y), "(" + x + "," + y + ")");
                }
            }
        }
    }

    @Test
    void verticallyTouchingNodesHaveNoArrowHead() {
        assertNoArrowHead(node("a", 40, 40), node("b", 40, 60), new Point(50, 60));
    }

    @Test
    void horizontallyTouchingNodesHaveNoArrowHead() {
        assertNoArrowHead(node("a", 40, 40), node("b", 60, 40), new Point(60, 50));
    }
}
