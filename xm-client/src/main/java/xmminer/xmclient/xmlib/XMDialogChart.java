
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmlib;

import java.awt.*;
import java.awt.event.*;
import java.util.List;
import javax.swing.*;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;

import xmminer.xmclient.xmlib.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDialogChart extends JDialog
{
  private static final Logger logger = LoggerFactory.getLogger(XMDialogChart.class);

  JPanel panelMain = new JPanel();
  BorderLayout borderLayoutMain = new BorderLayout();
  JScrollPane scrollPaneCenter;
  XMChartModel m_chartModel;
  public static final int DEFAULT_WINDOW_WIDTH = 1100;
  public static final int DEFAULT_WINDOW_HEIGHT = 900;
  static final int MIN_CHART_WIDTH = 480;
  static final int MIN_CHART_HEIGHT = 360;
  static final Dimension PACK_VIEW_SIZE = new Dimension(1024, 768);
  JFrame m_frame;
  JMenuBar jMenuBar1 = new JMenuBar();
  JMenu jMenu1 = new JMenu();
  JMenuItem jMenuItem1 = new JMenuItem();
  JMenuItem jMenuItem2 = new JMenuItem();

  public XMDialogChart(Frame frame, String title, XMChartModel chartModel, boolean modal)
  {
    super(frame, title, modal);

    m_frame = (JFrame)frame;
    m_chartModel = chartModel;

    try
    {
      jbInit();
      pack();
    }
    catch(Exception ex)
    {
      logger.error("XMDialogChart initialization failed", ex);
    }
  }

  void jbInit() throws Exception
  {
    panelMain.setLayout(borderLayoutMain);
    scrollPaneCenter = new JXMScrollPane(m_frame);

    // 머리글·바닥글·축 제목·격자·범례는 XMChartFactory가 넣고, 끌어서 확대는 ChartPanel이 합니다.
    JPanel panelCharts = CreateChartStack(XMChartFactory.CreateCharts(m_chartModel));

    jMenu1.setText(xmminer.xmclient.XMText.get("lib.menu.file"));
    jMenuItem1.setText(xmminer.xmclient.XMText.get("lib.menu.print"));
    jMenuItem1.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        jMenuItem1_actionPerformed(e);
      }
    });
    jMenuItem2.setText(xmminer.xmclient.XMText.get("lib.menu.close"));
    jMenuItem2.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        jMenuItem2_actionPerformed(e);
      }
    });
    jMenuBar1.add(jMenu1);
    jMenu1.add(jMenuItem1);
    jMenu1.addSeparator();
    jMenu1.add(jMenuItem2);
    panelMain.add(scrollPaneCenter, BorderLayout.CENTER);
    panelMain.add(jMenuBar1, BorderLayout.NORTH);
    scrollPaneCenter.getViewport().add(panelCharts, null);
    getContentPane().add(panelMain);
  }

  static JPanel CreateChartStack(List<JFreeChart> charts)
  {
    JPanel stack = new ChartStack();
    for (JFreeChart chart : charts)
    {
      ChartPanel panel = XMChartPanelText.create(chart);
      // ChartPanel의 기본 선호 크기(1024x768) 대신 차트당 최소 크기를 둡니다.
      panel.setPreferredSize(new Dimension(MIN_CHART_WIDTH, MIN_CHART_HEIGHT));
      stack.add(panel);
    }
    return(stack);
  }

  // 화면에서 작업 표시줄 같은 inset을 뺀 영역
  public static Rectangle WorkArea(GraphicsConfiguration screen)
  {
    return(WorkArea(screen.getBounds(), Toolkit.getDefaultToolkit().getScreenInsets(screen)));
  }

  static Rectangle WorkArea(Rectangle screen, Insets insets)
  {
    return(new Rectangle(screen.x + insets.left, screen.y + insets.top,
        screen.width - insets.left - insets.right, screen.height - insets.top - insets.bottom));
  }

  // 입력값의 크기를 작업 영역으로 자르고 가운데에 둡니다.
  // 한쪽이라도 숫자가 아니거나 0 이하이면 기본 크기를 씁니다.
  public static Rectangle WindowBounds(String widthText, String heightText, Rectangle workArea)
  {
    int width, height;
    try
    {
      width = Integer.parseInt(widthText);
      height = Integer.parseInt(heightText);
    }
    catch (NumberFormatException exception)
    {
      width = height = 0;
    }
    if (width <= 0 || height <= 0)
    {
      width = DEFAULT_WINDOW_WIDTH;
      height = DEFAULT_WINDOW_HEIGHT;
    }
    width = Math.min(width, workArea.width);
    height = Math.min(height, workArea.height);
    return(new Rectangle(workArea.x + (workArea.width - width) / 2,
        workArea.y + (workArea.height - height) / 2, width, height));
  }

  void jMenuItem1_actionPerformed(ActionEvent e)
  {
    ((JXMScrollPane)scrollPaneCenter).Print();
  }

  void jMenuItem2_actionPerformed(ActionEvent e)
  {
    dispose();
  }

  // 차트를 위에서 아래로 쌓고 뷰포트 크기를 따릅니다. 최소 크기의 합보다 뷰포트가 작을 때만 스크롤합니다.
  // PIE는 따로 한 칸을 씁니다(XMChartFactory).
  static class ChartStack extends JPanel implements Scrollable
  {
    ChartStack()
    {
      super(new GridLayout(0, 1));
    }

    public Dimension getPreferredScrollableViewportSize()
    {
      return(new Dimension(PACK_VIEW_SIZE));
    }

    public boolean getScrollableTracksViewportWidth()
    {
      return(getParent() instanceof JViewport && getParent().getWidth() >= getPreferredSize().width);
    }

    public boolean getScrollableTracksViewportHeight()
    {
      return(getParent() instanceof JViewport && getParent().getHeight() >= getPreferredSize().height);
    }

    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
    {
      return(16);
    }

    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
    {
      return((orientation == SwingConstants.VERTICAL) ? visible.height : visible.width);
    }
  }

  class JXMScrollPane extends JScrollPane{
    Frame m_frame;

    public JXMScrollPane(Frame frame)
    {
      super();
      m_frame = frame;
    }

	public void Print(){
      java.awt.Toolkit toolkit = this.getToolkit();
      java.awt.PrintJob job = toolkit.getPrintJob(m_frame, "XM-BRENIC/Miner V1.0", null);

      if(job == null) return;
      java.awt.Graphics g = job.getGraphics();
      g.translate(20, 20);
      java.awt.Dimension size = this.getSize();
      g.setClip(0, 0, size.width, size.height);

      this.print(g);

      g.dispose();
      job.end();
	}
  }
}