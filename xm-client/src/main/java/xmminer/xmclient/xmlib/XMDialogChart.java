
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmlib;

import java.awt.*;
import java.awt.event.*;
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
  // 차트를 위에서 아래로 쌓습니다. PIE는 따로 한 칸을 씁니다(XMChartFactory).
  JPanel panelCharts = new JPanel(new GridLayout(0, 1));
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
    for (JFreeChart chart : XMChartFactory.CreateCharts(m_chartModel))
    {
      panelCharts.add(new ChartPanel(chart));
    }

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