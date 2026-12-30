package xmminer.xmclient.xmlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.JScrollPane;

import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.XYPlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

// SPEC-20261230-column-info-chart-fixes AC-4 (REQ-8, REQ-9), AC-5 (REQ-10, REQ-11, REQ-12)
// XMDialogChart(JDialog)는 headless JVM에서 만들 수 없으므로 차트 묶음과 창 크기 계산을 확인합니다.
class XMDialogChartTest {

    private static final int MIN_W = XMDialogChart.MIN_CHART_WIDTH;
    private static final int MIN_H = XMDialogChart.MIN_CHART_HEIGHT;
    private static final int DEF_W = XMDialogChart.DEFAULT_WINDOW_WIDTH;
    private static final int DEF_H = XMDialogChart.DEFAULT_WINDOW_HEIGHT;
    // 기본 크기가 잘리지 않는 큰 작업 영역
    private static final Rectangle WIDE = new Rectangle(0, 0, 1920, 1080);

    private static JScrollPane scrollWith(int charts) {
        List<JFreeChart> list = new ArrayList<JFreeChart>();
        for (int i = 0; i < charts; i++) {
            list.add(new JFreeChart(new XYPlot()));
        }
        JScrollPane scroll = new JScrollPane(XMDialogChart.CreateChartStack(list));
        scroll.setBorder(null);
        return scroll;
    }

    private static JPanel resize(JScrollPane scroll, int width, int height) {
        scroll.setSize(width, height);
        // 화면에 붙지 않은 컨테이너는 validate()가 배치하지 않으므로 doLayout()을 차례로 부릅니다.
        // 두 번째 배치는 스크롤 막대가 생겨 좁아진 뷰포트를 반영합니다.
        for (int i = 0; i < 2; i++) {
            scroll.doLayout();
            scroll.getViewport().doLayout();
        }
        JPanel stack = (JPanel) scroll.getViewport().getView();
        stack.doLayout();
        return stack;
    }

    @Test
    void chartsGrowAndShrinkWithTheViewport() {
        JScrollPane scroll = scrollWith(1);
        for (Dimension size : new Dimension[] {
                new Dimension(1300, 1000), new Dimension(640, 420), new Dimension(900, 700) }) {
            JPanel stack = resize(scroll, size.width, size.height);
            assertEquals(size, stack.getSize());
            assertEquals(size, stack.getComponent(0).getSize());
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
        }
    }

    @Test
    void stackedChartsShareTheHeightWhenTheyFit() {
        JScrollPane scroll = scrollWith(2);
        JPanel stack = resize(scroll, 1000, 2 * MIN_H);
        assertEquals(new Dimension(1000, 2 * MIN_H), stack.getSize());
        for (Component chart : stack.getComponents()) {
            assertEquals(new Dimension(1000, MIN_H), chart.getSize());
        }
        assertFalse(scroll.getVerticalScrollBar().isVisible());
    }

    @Test
    void stackedChartsScrollVerticallyWhenOnePixelShort() {
        JScrollPane scroll = scrollWith(2);
        JPanel stack = resize(scroll, 1000, 2 * MIN_H - 1);
        assertTrue(scroll.getVerticalScrollBar().isVisible());
        assertFalse(scroll.getHorizontalScrollBar().isVisible());
        assertEquals(new Dimension(scroll.getViewport().getWidth(), 2 * MIN_H), stack.getSize());
        for (Component chart : stack.getComponents()) {
            assertEquals(MIN_H, chart.getHeight());
        }
    }

    @Test
    void chartsKeepTheirMinimumWidth() {
        JScrollPane scroll = scrollWith(1);
        JPanel stack = resize(scroll, MIN_W - 1, 700);
        assertEquals(MIN_W, stack.getWidth());
        assertTrue(scroll.getHorizontalScrollBar().isVisible());
    }

    @Test
    void preferredSizeForPackDoesNotDependOnTheNumberOfCharts() {
        // 스크롤 창 전체는 막대 너비만큼 넓어질 수 있으므로 뷰포트를 봅니다.
        assertEquals(XMDialogChart.PACK_VIEW_SIZE, scrollWith(1).getViewport().getPreferredSize());
        assertEquals(XMDialogChart.PACK_VIEW_SIZE, scrollWith(3).getViewport().getPreferredSize());
    }

    private static Dimension size(String width, String height, Rectangle area) {
        return XMDialogChart.WindowBounds(width, height, area).getSize();
    }

    @Test
    void windowUsesTheEnteredSize() {
        assertEquals(new Dimension(1280, 720), size("1280", "720", WIDE));
        assertEquals(new Dimension(1, 1), size("1", "1", WIDE));
    }

    @Test
    void windowIsClampedToTheWorkArea() {
        assertEquals(new Dimension(1920, 1080), size("1920", "1080", WIDE));
        assertEquals(new Dimension(1920, 1080), size("1921", "1081", WIDE));
        assertEquals(new Dimension(800, 600), size("5000", "5000", new Rectangle(0, 0, 800, 600)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "abc", "12.5", "0", "-1", "99999999999" })
    void windowFallsBackToTheDefaultSize(String bad) {
        assertEquals(new Dimension(DEF_W, DEF_H), size(bad, "700", WIDE));
        assertEquals(new Dimension(DEF_W, DEF_H), size("700", bad, WIDE));
    }

    @Test
    void defaultSizeIsClampedToo() {
        assertEquals(new Dimension(1024, 728), size("x", "x", new Rectangle(0, 0, 1024, 728)));
    }

    @Test
    void windowIsCentredInTheWorkArea() {
        assertEquals(new Rectangle(100 + 460, 40 + 90, 1000, 800),
                XMDialogChart.WindowBounds("1000", "800", new Rectangle(100, 40, 1920, 980)));
    }

    @Test
    void workAreaExcludesTheScreenInsets() {
        // 인자 순서: 위, 왼쪽, 아래, 오른쪽
        assertEquals(new Rectangle(1924, 30, 1910, 1005),
                XMDialogChart.WorkArea(new Rectangle(1920, 0, 1920, 1080), new Insets(30, 4, 45, 6)));
    }

    @Test
    void defaultWindowSizeIs1100By900() {
        assertEquals(1100, DEF_W);
        assertEquals(900, DEF_H);
    }

    // XMDialogVNode(JDialog)도 headless에서 만들 수 없으므로 소스를 훑습니다.
    @Test
    void dataNodeDialogUsesTheDefaultsAndTheCalculation() throws IOException {
        String code = Files.readString(
                Paths.get(System.getProperty("xm.client.src.dir"), "xmminer/xmclient/xmgraph/XMDialogVNode.java"),
                StandardCharsets.UTF_8);
        for (String chart : new String[] { "Charts", "FChart" }) {
            String field = "textFieldVNode" + chart + "CenterLeft1";
            assertTrue(code.contains(field + "Width.setText(String.valueOf(XMDialogChart.DEFAULT_WINDOW_WIDTH));"), field);
            assertTrue(code.contains(field + "Height.setText(String.valueOf(XMDialogChart.DEFAULT_WINDOW_HEIGHT));"), field);
            assertTrue(code.contains("XMDialogChart.WindowBounds(" + field + "Width.getText()"), field);
        }
    }
}
