package xmminer.xmclient.xmlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;

import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.SymbolAxis;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.CandlestickRenderer;
import org.jfree.chart.renderer.xy.ClusteredXYBarRenderer;
import org.jfree.chart.renderer.xy.HighLowRenderer;
import org.jfree.chart.renderer.xy.StackedXYBarRenderer;
import org.jfree.chart.renderer.xy.XYAreaRenderer;
import org.jfree.chart.renderer.xy.XYItemRenderer;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.title.TextTitle;
import org.jfree.chart.title.Title;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.data.general.PieDataset;
import org.jfree.data.xy.OHLCDataset;
import org.jfree.data.xy.TableXYDataset;
import org.jfree.data.xy.XYDataset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// SPEC-20261222-client-build-jfreechart AC-5, AC-6, AC-7
// 대응표는 SPEC D-2(렌더러), D-3(PIE 합), D-4(HILO 묶음)입니다.
class XMChartFactoryTest {

    private static final int POINTS = 6;

    // 행 0 = X, 행 1..n = Y 계열, 열 = 점(XMChartDataModel과 같은 모양)
    static final class StubChartable implements XMChartable {
        final String type;
        final List<List<Object>> rows;
        final String[] pointLabels;

        StubChartable(String type, List<List<Object>> rows, String[] pointLabels) {
            this.type = type;
            this.rows = rows;
            this.pointLabels = pointLabels;
        }

        public String GetChartType() { return type; }
        public Object getDataItem(int row, int column) { return rows.get(row).get(column); }
        public Vector getRow(int row) { return row < rows.size() ? new Vector<Object>(rows.get(row)) : null; }
        public int getNumRows() { return rows.size(); }
        public String[] getPointLabels() { return pointLabels; }
        public String getSeriesName(int row) { return "S" + row; }
        public String getSeriesLabel(int row) { return getSeriesName(row); }
        public String getName() { return type; }
    }

    // X는 1..6, Y 계열 s(0부터)의 점 i는 high > close > open > low가 되도록 잡은 값입니다.
    static StubChartable stub(String type, int ySeries) {
        List<List<Object>> rows = new ArrayList<>();
        List<Object> x = new ArrayList<>();
        for (int i = 0; i < POINTS; i++) {
            x.add(String.valueOf(i + 1));
        }
        rows.add(x);
        int[] base = {40, 10, 20, 30, 25, 35};
        for (int s = 0; s < ySeries; s++) {
            List<Object> y = new ArrayList<>();
            for (int i = 0; i < POINTS; i++) {
                y.add(String.valueOf(base[s % base.length] + i));
            }
            rows.add(y);
        }
        return new StubChartable(type, rows, null);
    }

    static double num(StubChartable m, int row, int column) {
        return Double.parseDouble(m.rows.get(row).get(column).toString());
    }

    static XMChartModel model(XMChartable c1, XMChartable c2) {
        XMChartModel m = new XMChartModel(c1, c2);
        m.SetAxisTitle("XT", "YT", null, null);
        m.SetAxisAnnotations("Value", "Value", "Value", "Value");
        m.SetBAxisGrid(true, false, false, false);
        return m;
    }

    static void renders(JFreeChart chart) {
        BufferedImage image = chart.createBufferedImage(400, 300);
        assertEquals(400, image.getWidth());
        assertEquals(300, image.getHeight());
    }

    static Class<? extends XYItemRenderer> expectedRenderer(String type) {
        switch (type) {
            case "PLOT":
            case "SCATTER_PLOT":
                return XYLineAndShapeRenderer.class;
            case "BAR":
                return ClusteredXYBarRenderer.class;
            case "STACKING_BAR":
                return StackedXYBarRenderer.class;
            case "AREA":
                return XYAreaRenderer.class;
            case "HILO":
            case "HILO_OPEN_CLOSE":
                return HighLowRenderer.class;
            case "CANDLE":
                return CandlestickRenderer.class;
            default:
                throw new IllegalArgumentException(type);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"PLOT", "SCATTER_PLOT", "BAR", "STACKING_BAR", "AREA", "HILO", "HILO_OPEN_CLOSE", "CANDLE"})
    void xyTypesUseMappedRendererAndOverlayChart2(String type) {
        StubChartable c1 = stub(type, 4);
        StubChartable c2 = stub("PLOT", 1);
        List<JFreeChart> charts = XMChartFactory.CreateCharts(model(c1, c2));

        assertEquals(1, charts.size());
        XYPlot plot = assertInstanceOf(XYPlot.class, charts.get(0).getPlot());
        assertEquals(expectedRenderer(type), plot.getRenderer(0).getClass());
        assertEquals(XYLineAndShapeRenderer.class, plot.getRenderer(1).getClass());

        XYDataset d0 = plot.getDataset(0);
        assertNotNull(d0);
        switch (type) {
            case "HILO":
            case "HILO_OPEN_CLOSE":
            case "CANDLE": {
                int group = type.equals("HILO") ? 2 : 4;
                OHLCDataset ohlc = assertInstanceOf(OHLCDataset.class, d0);
                assertEquals((c1.getNumRows() - 1) / group, ohlc.getSeriesCount());
                for (int g = 0; g < ohlc.getSeriesCount(); g++) {
                    assertEquals(POINTS, ohlc.getItemCount(g));
                    for (int i = 0; i < POINTS; i++) {
                        int r = 1 + g * group;
                        assertEquals(num(c1, 0, i), ohlc.getXValue(g, i));
                        assertEquals(num(c1, r, i), ohlc.getHighValue(g, i));
                        assertEquals(num(c1, r + 1, i), ohlc.getLowValue(g, i));
                        if (group == 4) {
                            assertEquals(num(c1, r + 2, i), ohlc.getOpenValue(g, i));
                            assertEquals(num(c1, r + 3, i), ohlc.getCloseValue(g, i));
                        }
                    }
                }
                break;
            }
            default:
                assertEquals(c1.getNumRows() - 1, d0.getSeriesCount());
                for (int s = 0; s < d0.getSeriesCount(); s++) {
                    assertEquals(c1.getSeriesName(s), d0.getSeriesKey(s));
                    assertEquals(POINTS, d0.getItemCount(s));
                    for (int i = 0; i < POINTS; i++) {
                        assertEquals(num(c1, 0, i), d0.getXValue(s, i));
                        assertEquals(num(c1, s + 1, i), d0.getYValue(s, i));
                    }
                }
        }

        XYDataset d1 = plot.getDataset(1);
        assertEquals(c2.getNumRows() - 1, d1.getSeriesCount());
        assertEquals(num(c2, 1, 0), d1.getYValue(0, 0));
        renders(charts.get(0));
    }

    @Test
    void stackingBarUsesTableDataset() {
        XYPlot plot = (XYPlot) XMChartFactory.CreateCharts(model(stub("STACKING_BAR", 3), null)).get(0).getPlot();
        assertInstanceOf(TableXYDataset.class, plot.getDataset(0));
    }

    @Test
    void plotDrawsLinesAndScatterDrawsShapesOnly() {
        XYLineAndShapeRenderer plot = (XYLineAndShapeRenderer) ((XYPlot) XMChartFactory
                .CreateCharts(model(stub("PLOT", 2), null)).get(0).getPlot()).getRenderer(0);
        assertTrue(plot.getDefaultLinesVisible());
        assertTrue(plot.getDefaultShapesVisible());
        XYLineAndShapeRenderer scatter = (XYLineAndShapeRenderer) ((XYPlot) XMChartFactory
                .CreateCharts(model(stub("SCATTER_PLOT", 2), null)).get(0).getPlot()).getRenderer(0);
        assertFalse(scatter.getDefaultLinesVisible());
        assertTrue(scatter.getDefaultShapesVisible());
    }

    @Test
    void hiloHidesOpenCloseTicksAndHiloOpenCloseShowsThem() {
        HighLowRenderer hilo = (HighLowRenderer) ((XYPlot) XMChartFactory
                .CreateCharts(model(stub("HILO", 2), null)).get(0).getPlot()).getRenderer(0);
        assertFalse(hilo.getDrawOpenTicks());
        assertFalse(hilo.getDrawCloseTicks());
        HighLowRenderer hiloOpenClose = (HighLowRenderer) ((XYPlot) XMChartFactory
                .CreateCharts(model(stub("HILO_OPEN_CLOSE", 4), null)).get(0).getPlot()).getRenderer(0);
        assertTrue(hiloOpenClose.getDrawOpenTicks());
        assertTrue(hiloOpenClose.getDrawCloseTicks());
    }

    @Test
    void pieIsSeparateChartWithOneSlicePerSeriesSummingPoints() {
        StubChartable pie = stub("PIE", 3);
        List<JFreeChart> charts = XMChartFactory.CreateCharts(model(pie, stub("BAR", 2)));

        assertEquals(2, charts.size());
        XYPlot xy = assertInstanceOf(XYPlot.class, charts.get(0).getPlot());
        assertNull(xy.getDataset(0));
        assertEquals(ClusteredXYBarRenderer.class, xy.getRenderer(1).getClass());
        PiePlot<?> piePlot = assertInstanceOf(PiePlot.class, charts.get(1).getPlot());
        PieDataset<?> data = piePlot.getDataset();
        assertEquals(pie.getNumRows() - 1, data.getItemCount());
        for (int s = 0; s < data.getItemCount(); s++) {
            double sum = 0;
            for (int i = 0; i < POINTS; i++) {
                sum += num(pie, s + 1, i);
            }
            assertEquals(pie.getSeriesName(s), data.getKey(s));
            assertEquals(sum, data.getValue(s).doubleValue());
        }
        renders(charts.get(0));
        renders(charts.get(1));
    }

    @Test
    void onlyPieGivesOnlyPieChart() {
        List<JFreeChart> charts = XMChartFactory.CreateCharts(model(stub("PIE", 2), null));
        assertEquals(1, charts.size());
        assertInstanceOf(PiePlot.class, charts.get(0).getPlot());
    }

    @Test
    void headerFooterAxisTitlesGridAndLegendAreApplied() {
        XMChartModel m = model(stub("PLOT", 2), null);
        m.SetHeaderText("Header");
        m.SetFooterText("Footer");
        JFreeChart chart = XMChartFactory.CreateCharts(m).get(0);
        Font font = new Font("Dialog", Font.PLAIN, 12);

        assertEquals("Header", chart.getTitle().getText());
        assertEquals(font, chart.getTitle().getFont());
        TextTitle footer = null;
        for (int i = 0; i < chart.getSubtitleCount(); i++) {
            Title t = chart.getSubtitle(i);
            if (t instanceof TextTitle && "Footer".equals(((TextTitle) t).getText())) {
                footer = (TextTitle) t;
            }
        }
        assertNotNull(footer);
        assertEquals(RectangleEdge.BOTTOM, footer.getPosition());
        assertEquals(font, footer.getFont());

        XYPlot plot = (XYPlot) chart.getPlot();
        assertEquals("XT", plot.getDomainAxis().getLabel());
        assertEquals("YT", plot.getRangeAxis().getLabel());
        assertEquals(font, plot.getDomainAxis().getLabelFont());
        assertTrue(plot.isDomainGridlinesVisible());
        assertFalse(plot.isRangeGridlinesVisible());
        assertEquals(Color.black, plot.getDomainGridlinePaint());
        assertEquals(new BasicStroke(1.0f), plot.getDomainGridlineStroke());
        assertEquals(Color.lightGray, chart.getBackgroundPaint());
        assertEquals(Color.lightGray, plot.getBackgroundPaint());
        assertEquals(RectangleEdge.RIGHT, chart.getLegend().getPosition());
        renders(chart);

        m.SetBAxisGrid(false, true, false, false);
        XYPlot flipped = (XYPlot) XMChartFactory.CreateCharts(m).get(0).getPlot();
        assertFalse(flipped.isDomainGridlinesVisible());
        assertTrue(flipped.isRangeGridlinesVisible());
    }

    @Test
    void noHeaderOrFooterWhenTextIsNull() {
        JFreeChart chart = XMChartFactory.CreateCharts(model(stub("PLOT", 1), null)).get(0);
        assertNull(chart.getTitle());
        for (int i = 0; i < chart.getSubtitleCount(); i++) {
            assertFalse(chart.getSubtitle(i) instanceof TextTitle);
        }
    }

    @Test
    void chart2WithoutYSeriesAddsNoDataset() {
        XYPlot plot = (XYPlot) XMChartFactory.CreateCharts(model(stub("PLOT", 2), stub("BAR", 0))).get(0).getPlot();
        assertNotNull(plot.getDataset(0));
        assertNull(plot.getDataset(1));
    }

    @Test
    void frequencyChartUsesPointLabelsOnXAxis() {
        String[] labels = {"a", "b", "c", "d", "e", "f"};
        StubChartable s = stub("BAR", 1);
        StubChartable c1 = new StubChartable("BAR", s.rows, labels);
        XMChartModel m = model(c1, new StubChartable("PLOT", new ArrayList<>(), null));
        m.SetAxisAnnotations("Point_Labels", "Value", "Value", "Value");
        JFreeChart chart = XMChartFactory.CreateCharts(m).get(0);
        SymbolAxis axis = assertInstanceOf(SymbolAxis.class, ((XYPlot) chart.getPlot()).getDomainAxis());
        assertEquals(Arrays.asList(labels), Arrays.asList(axis.getSymbols()));
        assertEquals("XT", axis.getLabel());
        renders(chart);
    }

    @Test
    void skipsNonNumericPoints() {
        StubChartable c = stub("PLOT", 2);
        c.rows.get(1).set(1, "abc");
        c.rows.get(1).set(2, null);
        c.rows.get(1).set(3, "");
        c.rows.get(0).set(4, "x?");
        c.rows.get(2).set(5, Integer.valueOf(7));
        XYPlot plot = (XYPlot) XMChartFactory.CreateCharts(model(c, null)).get(0).getPlot();
        XYDataset d = plot.getDataset(0);
        assertEquals(POINTS - 4, d.getItemCount(0));
        assertEquals(POINTS - 1, d.getItemCount(1));
        assertEquals(7.0, d.getYValue(1, d.getItemCount(1) - 1));
        renders(XMChartFactory.CreateCharts(model(c, null)).get(0));
    }

    @Test
    void skipsNonNumericPointsInHiloGroupsAndPie() {
        StubChartable candle = stub("CANDLE", 4);
        candle.rows.get(3).set(0, "n/a");
        OHLCDataset ohlc = (OHLCDataset) ((XYPlot) XMChartFactory.CreateCharts(model(candle, null)).get(0).getPlot()).getDataset(0);
        assertEquals(POINTS - 1, ohlc.getItemCount(0));

        StubChartable pie = stub("PIE", 2);
        for (int i = 0; i < POINTS; i++) {
            pie.rows.get(1).set(i, "-");
        }
        pie.rows.get(2).set(0, "bad");
        JFreeChart chart = XMChartFactory.CreateCharts(model(pie, null)).get(0);
        PieDataset<?> data = ((PiePlot<?>) chart.getPlot()).getDataset();
        assertEquals(1, data.getItemCount());
        double sum = 0;
        for (int i = 1; i < POINTS; i++) {
            sum += num(pie, 2, i);
        }
        assertEquals(sum, data.getValue(0).doubleValue());
        renders(chart);
    }

    @Test
    void skipsGroupsWhenTooFewSeries() {
        // HILO는 2개, CANDLE·HILO_OPEN_CLOSE는 4개가 한 묶음이고 남는 계열은 버립니다(D-4).
        XYPlot hilo1 = (XYPlot) XMChartFactory.CreateCharts(model(stub("HILO", 1), null)).get(0).getPlot();
        assertNull(hilo1.getDataset(0));
        XYPlot candle3 = (XYPlot) XMChartFactory.CreateCharts(model(stub("CANDLE", 3), null)).get(0).getPlot();
        assertNull(candle3.getDataset(0));
        XYPlot hilo3 = (XYPlot) XMChartFactory.CreateCharts(model(stub("HILO", 3), null)).get(0).getPlot();
        assertEquals(1, hilo3.getDataset(0).getSeriesCount());
        XYPlot candle5 = (XYPlot) XMChartFactory.CreateCharts(model(stub("CANDLE", 5), null)).get(0).getPlot();
        assertEquals(1, candle5.getDataset(0).getSeriesCount());
        renders(XMChartFactory.CreateCharts(model(stub("HILO_OPEN_CLOSE", 3), stub("PLOT", 1))).get(0));
    }

    @Test
    void skipsEverythingAndStillGivesOneEmptyChart() {
        List<JFreeChart> charts = XMChartFactory.CreateCharts(model(stub("PLOT", 0), null));
        assertEquals(1, charts.size());
        renders(charts.get(0));
    }
}
