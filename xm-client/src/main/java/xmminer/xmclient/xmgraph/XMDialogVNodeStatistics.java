
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmgraph;

import java.io.*;
import java.awt.*;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.event.*;

import xmminer.xmclient.xmlib.XMDialogTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDialogVNodeStatistics extends JDialog
{
  private static final Logger logger = LoggerFactory.getLogger(XMDialogVNodeStatistics.class);

  JPanel panelMain = new JPanel();
  BorderLayout borderLayoutMain = new BorderLayout();
  JScrollPane scrollPaneCenter;
  JTable tableCenter;
  JMenuBar jMenuBar1 = new JMenuBar();
  JMenu jMenu1 = new JMenu();
  JMenuItem jMenuItem1 = new JMenuItem();
  JMenuItem jMenuItem2 = new JMenuItem();
  JMenuItem jMenuItem3 = new JMenuItem();

  JFrame m_frame;
  String m_projectpath;
  String m_projectname;
  int m_id;
  TableModelStatistics tm;

  public XMDialogVNodeStatistics(Frame frame, String title, String data[][], boolean modal, String projectpath, String projectname, int id)
  {
    super(frame, title, modal);
	m_frame = (JFrame)frame;
	m_projectpath = projectpath;
	m_projectname = projectname;
	m_id = id;
	tm = new TableModelStatistics(data);
    tableCenter = new JTable(tm);
    try
    {
      jbInit();
      pack();
    }
    catch(Exception ex)
    {
      logger.error("XMDialogVNodeStatistics initialization failed", ex);
    }
  }

  void jbInit() throws Exception
  {
    scrollPaneCenter = new JXMScrollPane(m_frame);
    panelMain.setLayout(borderLayoutMain);
    jMenu1.setText(xmminer.xmclient.XMText.get("lib.menu.file"));
    jMenuItem1.setText(xmminer.xmclient.XMText.get("lib.menu.saveClient"));
    jMenuItem1.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        jMenuItem1_actionPerformed(e);
      }
    });
    jMenuItem2.setText(xmminer.xmclient.XMText.get("lib.menu.printDots"));
    jMenuItem2.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        jMenuItem2_actionPerformed(e);
      }
    });
    jMenuItem3.setText(xmminer.xmclient.XMText.get("lib.menu.close"));
    jMenuItem3.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
      {
        jMenuItem3_actionPerformed(e);
      }
    });
	jMenuBar1.add(jMenu1);
    jMenu1.add(jMenuItem1);
    jMenu1.add(jMenuItem2);
    jMenu1.addSeparator();
    jMenu1.add(jMenuItem3);
    panelMain.add(jMenuBar1, BorderLayout.NORTH);
    scrollPaneCenter.getViewport().add(tableCenter, null);
    panelMain.add(scrollPaneCenter, BorderLayout.CENTER);
    getContentPane().add(panelMain);
  }

  void jMenuItem1_actionPerformed(ActionEvent e){
    String c = "\n";
    byte[] enter = c.getBytes();

	try{
	File dir = new File(m_projectpath+m_projectname+"/out");
	if (!dir.exists()) dir.mkdir();
    FileOutputStream FOS = new FileOutputStream(m_projectpath+m_projectname+"/out/client_stat"+m_id+".csv");

	FOS.write(XMDialogTable.csvLine(tm.m_columnNames).getBytes());
	FOS.write(enter);

	for(int i=0; i<tm.m_data.length; i++){
      FOS.write(XMDialogTable.csvLine(tm.m_data[i]).getBytes());
      FOS.write(enter);
	}
    FOS.close();
	}catch(IOException ie){ logger.error("jMenuItem1_actionPerformed failed", ie); }
  }

  void jMenuItem2_actionPerformed(ActionEvent e)
  {
    ((JXMScrollPane)scrollPaneCenter).Print();
  }

  void jMenuItem3_actionPerformed(ActionEvent e)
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
      java.awt.PrintJob job = toolkit.getPrintJob(m_frame, xmminer.xmclient.XMMiner.TITLE, null);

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

class TableModelStatistics extends AbstractTableModel
{
  final String m_columnNames[] =
  {
    "Column",
    "Average",
    "Variance",
    "Minimum",
    "Maximum"
  };

  Object m_data[][];

  public TableModelStatistics(String data[][])
  {
    super();
    m_data = data;
  }

  public int getColumnCount()
  {
    return(m_columnNames.length);
  }

  public int getRowCount()
  {
    return(m_data.length);
  }

  // m_columnNames는 CSV 머리줄이라 영문으로 두고 화면 머리글만 번역합니다.
  public String getColumnName(int col)
  {
    return(xmminer.xmclient.XMText.get("lib.stat." + m_columnNames[col].toLowerCase(java.util.Locale.ROOT)));
  }

  public Object getValueAt(int row, int col)
  {
    return(m_data[row][col]);
  }

  public Class getColumnClass(int c)
  {
    return(getValueAt(0, c).getClass());
  }

  public boolean isCellEditable(int row, int column)
  {
    return(false);
  }

  public void setValueAt(Object value, int row, int col){
  }
}