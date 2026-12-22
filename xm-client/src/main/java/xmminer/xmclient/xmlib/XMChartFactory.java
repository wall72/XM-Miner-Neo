package xmminer.xmclient.xmlib;

import java.awt.*;
import java.util.*;
import java.util.List;

import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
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
import org.jfree.chart.title.LegendTitle;
import org.jfree.chart.title.TextTitle;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.data.DomainOrder;
import org.jfree.data.general.DefaultPieDataset;
import org.jfree.data.xy.AbstractXYDataset;
import org.jfree.data.xy.CategoryTableXYDataset;
import org.jfree.data.xy.OHLCDataset;
import org.jfree.data.xy.XYDataset;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;

// XMChartModel로 JFreeChart 차트를 만듭니다. JCChart MultiChart를 대신합니다.
// 종류별 렌더러·데이터셋은 SPEC-20261222-client-build-jfreechart D-2, PIE는 D-3, HILO 묶음은 D-4를 따릅니다.
// PIE가 아닌 Chart 1·2는 한 XYPlot의 dataset 0·1로 겹치고 축을 공유하며, PIE는 따로 차트를 만듭니다.
// 숫자로 읽히지 않는 점과 계열이 모자란 묶음은 건너뜁니다(REQ-7).
public final class XMChartFactory
{
  static final Font FONT = new Font("Dialog", Font.PLAIN, 12);
  static final String POINT_LABELS = "Point_Labels";

  private XMChartFactory()
  {
  }

  public static List<JFreeChart> CreateCharts(XMChartModel chartModel)
  {
    List<JFreeChart> charts = new ArrayList<JFreeChart>();
    List<JFreeChart> pies = new ArrayList<JFreeChart>();
    XYPlot plot = null;
    for (int n = 0; n < 2; n++)
    {
      XMChartable data = chartModel.GetChartDataModel(n);
      if (data == null || data.getNumRows() < 2)
      {
        continue;
      }
      String type = ChartType(data);
      if (type.equals("PIE"))
      {
        pies.add(Decorate(new JFreeChart(null, FONT, CreatePiePlot(data), true), chartModel));
        continue;
      }
      if (plot == null)
      {
        plot = CreateXYPlot(chartModel);
      }
      XYDataset dataset = CreateDataset(type, data);
      if (dataset != null)
      {
        // 렌더러를 먼저 넣습니다. 렌더러가 없는 dataset은 renderer 0을 빌려 쓰므로,
        // STACKING_BAR의 렌더러가 다른 종류의 데이터셋을 읽다 ClassCastException이 납니다.
        plot.setRenderer(n, CreateRenderer(type));
        plot.setDataset(n, dataset);
      }
    }
    if (plot != null || pies.isEmpty())
    {
      charts.add(Decorate(new JFreeChart(null, FONT, (plot == null) ? CreateXYPlot(chartModel) : plot, true), chartModel));
    }
    charts.addAll(pies);
    return(charts);
  }

  static String ChartType(XMChartable data)
  {
    String type = data.GetChartType();
    return((type == null) ? "PLOT" : type.toUpperCase(Locale.ROOT));
  }

  static JFreeChart Decorate(JFreeChart chart, XMChartModel chartModel)
  {
    String text;
    chart.setBackgroundPaint(Color.lightGray);
    chart.getPlot().setBackgroundPaint(Color.lightGray);
    if ((text = chartModel.GetHeaderText()) != null)
    {
      chart.setTitle(new TextTitle(text, FONT));
    }
    if ((text = chartModel.GetFooterText()) != null)
    {
      TextTitle footer = new TextTitle(text, FONT);
      footer.setPosition(RectangleEdge.BOTTOM);
      chart.addSubtitle(footer);
    }
    LegendTitle legend = chart.getLegend();
    if (legend != null)
    {
      legend.setPosition(RectangleEdge.RIGHT);
      legend.setBackgroundPaint(Color.lightGray);
      legend.setItemFont(FONT);
    }
    return(chart);
  }

  static XYPlot CreateXYPlot(XMChartModel chartModel)
  {
    String[] labels = null;
    if (POINT_LABELS.equalsIgnoreCase(chartModel.GetXAxisAnnotations()))
    {
      for (int n = 0; n < 2 && labels == null; n++)
      {
        XMChartable data = chartModel.GetChartDataModel(n);
        labels = (data == null) ? null : data.getPointLabels();
      }
    }
    NumberAxis xAxis = (labels == null) ? new NumberAxis(chartModel.GetXAxisTitle()) : new SymbolAxis(chartModel.GetXAxisTitle(), labels);
    xAxis.setAutoRangeIncludesZero(false);
    NumberAxis yAxis = new NumberAxis(chartModel.GetYAxisTitle());
    xAxis.setLabelFont(FONT);
    yAxis.setLabelFont(FONT);

    XYPlot plot = new XYPlot(null, xAxis, yAxis, null);
    BasicStroke stroke = new BasicStroke(1.0f);
    plot.setDomainGridlinesVisible(chartModel.GetBXAxisGrid());
    plot.setRangeGridlinesVisible(chartModel.GetBYAxisGrid());
    plot.setDomainGridlinePaint(Color.black);
    plot.setRangeGridlinePaint(Color.black);
    plot.setDomainGridlineStroke(stroke);
    plot.setRangeGridlineStroke(stroke);
    return(plot);
  }

  static XYItemRenderer CreateRenderer(String type)
  {
    switch (type)
    {
      case "SCATTER_PLOT":
        return(new XYLineAndShapeRenderer(false, true));
      case "BAR":
        return(new ClusteredXYBarRenderer());
      case "STACKING_BAR":
        return(new StackedXYBarRenderer());
      case "AREA":
        return(new XYAreaRenderer());
      case "HILO":
      case "HILO_OPEN_CLOSE":
      {
        HighLowRenderer renderer = new HighLowRenderer();
        renderer.setDrawOpenTicks(type.equals("HILO_OPEN_CLOSE"));
        renderer.setDrawCloseTicks(type.equals("HILO_OPEN_CLOSE"));
        return(renderer);
      }
      case "CANDLE":
      {
        CandlestickRenderer renderer = new CandlestickRenderer();
        renderer.setDrawVolume(false);
        return(renderer);
      }
      default:
        return(new XYLineAndShapeRenderer(true, true));
    }
  }

  // null을 돌려주면 그 차트의 데이터셋을 넣지 않습니다.
  static XYDataset CreateDataset(String type, XMChartable data)
  {
    double[] x = Numbers(data.getRow(0), -1);
    int nY = data.getNumRows() - 1;
    switch (type)
    {
      case "HILO":
        return(CreateOHLCDataset(data, x, nY, 2));
      case "HILO_OPEN_CLOSE":
      case "CANDLE":
        return(CreateOHLCDataset(data, x, nY, 4));
      case "STACKING_BAR":
      {
        CategoryTableXYDataset dataset = new CategoryTableXYDataset();
        for (int s = 0; s < nY; s++)
        {
          double[] y = Numbers(data.getRow(s + 1), x.length);
          for (int i = 0; i < x.length; i++)
          {
            if (Double.isFinite(x[i]) && Double.isFinite(y[i]))
            {
              dataset.add(x[i], y[i], SeriesKey(data, s));
            }
          }
        }
        return((dataset.getSeriesCount() > 0) ? dataset : null);
      }
      default:
      {
        XYSeriesCollection dataset = new XYSeriesCollection();
        for (int s = 0; s < nY; s++)
        {
          double[] y = Numbers(data.getRow(s + 1), x.length);
          XYSeries series = new XYSeries(SeriesKey(data, s), false, true);
          for (int i = 0; i < x.length; i++)
          {
            if (Double.isFinite(x[i]) && Double.isFinite(y[i]))
            {
              series.add(x[i], y[i]);
            }
          }
          dataset.addSeries(series);
        }
        return((dataset.getSeriesCount() > 0) ? dataset : null);
      }
    }
  }

  // HILO는 (high, low), HILO_OPEN_CLOSE·CANDLE은 (high, low, open, close)로 Y 계열을 묶고 남는 계열은 버립니다(D-4).
  static XYDataset CreateOHLCDataset(XMChartable data, double[] x, int nY, int group)
  {
    XMOHLCDataset dataset = new XMOHLCDataset();
    for (int g = 0; g + group <= nY; g += group)
    {
      double[][] y = new double[group][];
      for (int k = 0; k < group; k++)
      {
        y[k] = Numbers(data.getRow(g + k + 1), x.length);
      }
      List<double[]> items = new ArrayList<double[]>();
      for (int i = 0; i < x.length; i++)
      {
        boolean valid = Double.isFinite(x[i]);
        for (int k = 0; k < group; k++)
        {
          valid = valid && Double.isFinite(y[k][i]);
        }
        if (valid)
        {
          items.add(new double[] {x[i], y[0][i], y[1][i],
                                  (group == 4) ? y[2][i] : Double.NaN, (group == 4) ? y[3][i] : Double.NaN});
        }
      }
      dataset.Add(SeriesKey(data, g), items);
    }
    return((dataset.getSeriesCount() > 0) ? dataset : null);
  }

  // PIE는 Y 계열마다 조각 하나, 값은 그 계열의 숫자인 점의 합입니다(D-3).
  static PiePlot<String> CreatePiePlot(XMChartable data)
  {
    DefaultPieDataset<String> dataset = new DefaultPieDataset<String>();
    for (int s = 0; s < data.getNumRows() - 1; s++)
    {
      Vector row = data.getRow(s + 1);
      double[] y = Numbers(row, (row == null) ? 0 : row.size());
      double sum = 0;
      int count = 0;
      for (int i = 0; i < y.length; i++)
      {
        if (Double.isFinite(y[i]))
        {
          sum += y[i];
          count++;
        }
      }
      if (count > 0)
      {
        dataset.setValue(SeriesKey(data, s), sum);
      }
    }
    PiePlot<String> plot = new PiePlot<String>(dataset);
    plot.setLabelFont(FONT);
    return(plot);
  }

  static String SeriesKey(XMChartable data, int s)
  {
    return(String.valueOf(data.getSeriesName(s)));
  }

  // 길이가 n인 배열(n < 0이면 row 길이)에 숫자를 담고, 숫자로 읽히지 않는 칸은 NaN으로 둡니다.
  static double[] Numbers(Vector row, int n)
  {
    int size = (row == null) ? 0 : row.size();
    double[] values = new double[(n < 0) ? size : n];
    for (int i = 0; i < values.length; i++)
    {
      values[i] = (i < size) ? Number(row.elementAt(i)) : Double.NaN;
    }
    return(values);
  }

  static double Number(Object value)
  {
    if (value instanceof Number)
    {
      return(((Number)value).doubleValue());
    }
    if (value == null)
    {
      return(Double.NaN);
    }
    try
    {
      return(Double.parseDouble(value.toString().trim()));
    }
    catch (NumberFormatException e)
    {
      return(Double.NaN);
    }
  }

  // 여러 묶음을 계열로 담는 OHLC 데이터셋입니다. 항목은 {x, high, low, open, close}이고 HILO는 open·close가 NaN입니다.
  static final class XMOHLCDataset extends AbstractXYDataset implements OHLCDataset
  {
    private final List<String> m_keys = new ArrayList<String>();
    private final List<List<double[]>> m_items = new ArrayList<List<double[]>>();

    void Add(String key, List<double[]> items)
    {
      m_keys.add(key);
      m_items.add(items);
    }

    public int getSeriesCount()
    {
      return(m_keys.size());
    }

    public Comparable getSeriesKey(int series)
    {
      return(m_keys.get(series));
    }

    public DomainOrder getDomainOrder()
    {
      return(DomainOrder.NONE);
    }

    public int getItemCount(int series)
    {
      return(m_items.get(series).size());
    }

    private double Value(int series, int item, int k)
    {
      return(m_items.get(series).get(item)[k]);
    }

    private static Number Box(double value)
    {
      return(Double.isNaN(value) ? null : Double.valueOf(value));
    }

    public Number getX(int series, int item)
    {
      return(Double.valueOf(getXValue(series, item)));
    }

    public double getXValue(int series, int item)
    {
      return(Value(series, item, 0));
    }

    public Number getY(int series, int item)
    {
      return(Double.valueOf(getYValue(series, item)));
    }

    public double getYValue(int series, int item)
    {
      double close = getCloseValue(series, item);
      return(Double.isNaN(close) ? getHighValue(series, item) : close);
    }

    public Number getHigh(int series, int item)
    {
      return(Box(getHighValue(series, item)));
    }

    public double getHighValue(int series, int item)
    {
      return(Value(series, item, 1));
    }

    public Number getLow(int series, int item)
    {
      return(Box(getLowValue(series, item)));
    }

    public double getLowValue(int series, int item)
    {
      return(Value(series, item, 2));
    }

    public Number getOpen(int series, int item)
    {
      return(Box(getOpenValue(series, item)));
    }

    public double getOpenValue(int series, int item)
    {
      return(Value(series, item, 3));
    }

    public Number getClose(int series, int item)
    {
      return(Box(getCloseValue(series, item)));
    }

    public double getCloseValue(int series, int item)
    {
      return(Value(series, item, 4));
    }

    public Number getVolume(int series, int item)
    {
      return(null);
    }

    public double getVolumeValue(int series, int item)
    {
      return(Double.NaN);
    }
  }
}
