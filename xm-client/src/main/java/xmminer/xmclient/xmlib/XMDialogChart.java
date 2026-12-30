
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

public class XMDialogChart extends JDialog
{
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
      ex.printStackTrace();
    }
  }

  void jbInit() throws Exception
  {
    panelMain.setLayout(borderLayoutMain);
    scrollPaneCenter = new JXMScrollPane(m_frame);

    // 머리글·바닥글·축 제목·격자·범례는 XMChartFactory가 넣고, 끌어서 확대는 ChartPanel이 합니다.
    JPanel panelCharts = CreateChartStack(XMChartFactory.CreateCharts(m_chartModel));

    jMenu1.setText("File");
    jMenuItem1.setText("Print");
    jMenuItem1.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        jMenuItem1_actionPerformed(e);
      }
    });
    jMenuItem2.setText("Close");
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
    JPanel stack = new JPanel(new GridLayout(0, 1));
    for (JFreeChart chart : charts)
    {
      stack.add(new ChartPanel(chart));
    }
    return(stack);
  }

  public static Rectangle WorkArea(Rectangle screen, Insets insets)
  {
    return(new Rectangle(screen));
  }

  public static Rectangle WindowBounds(String widthText, String heightText, Rectangle workArea)
  {
    int width, height;
    try
    {
      width = Integer.parseInt(widthText);
      height = Integer.parseInt(heightText);
    }
    catch (Exception exception)
    {
      width = height = 0;
    }
    return(new Rectangle(0, 0, width, height));
  }

  void jMenuItem1_actionPerformed(ActionEvent e)
  {
    ((JXMScrollPane)scrollPaneCenter).Print();
  }

  void jMenuItem2_actionPerformed(ActionEvent e)
  {
    dispose();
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