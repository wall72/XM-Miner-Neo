
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmlib;

import java.io.*;
import java.awt.*;
import javax.swing.*;
import java.awt.event.*;
import javax.swing.table.*;

import xmminer.xmclient.xmlib.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.CsvLine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDialogTable extends JDialog
{
  private static final Logger logger = LoggerFactory.getLogger(XMDialogTable.class);

  JPanel panelMain = new JPanel();
  BorderLayout borderLayoutMain = new BorderLayout();
  JScrollPane scrollPaneCenter;
  JTable tableCenter;
  JMenuBar jMenuBar1 = new JMenuBar();
  JMenu jMenu1 = new JMenu();
  JMenuItem jMenuItem1 = new JMenuItem();
  JMenuItem jMenuItem2 = new JMenuItem();
  JMenuItem jMenuItem3 = new JMenuItem();
  JMenuItem jMenuItem4 = new JMenuItem();
  private XMTableModel tm;
  JFrame m_frame;
  String m_projectpath;
  String m_projectname;
  int m_id;

  public XMDialogTable(Frame frame, String title, AbstractTableModel tableModel, boolean modal, String projectpath, String projectname, int id)
  {
    super(frame, title, modal);

	m_frame = (JFrame)frame;
	m_projectpath = projectpath;
	m_projectname = projectname;
	m_id = id;

    tableCenter = new JTable(tableModel);
	tm = (XMTableModel)tableModel;

    try
    {
      jbInit();
      pack();
    }
    catch(Exception ex)
    {
      logger.error("XMDialogTable initialization failed", ex);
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
	jMenuItem4.setText(xmminer.xmclient.XMText.get("lib.menu.saveServer"));
    jMenuItem4.addActionListener(new java.awt.event.ActionListener()
    {
      public void actionPerformed(ActionEvent e)
	  {
        jMenuItem4_actionPerformed(e);
	  }
    });
    jMenuBar1.add(jMenu1);
    jMenu1.add(jMenuItem1);
	jMenu1.add(jMenuItem4);
    jMenu1.add(jMenuItem2);
    jMenu1.addSeparator();
	jMenu1.add(jMenuItem3);
    panelMain.add(jMenuBar1, BorderLayout.NORTH);
    scrollPaneCenter.getViewport().add(tableCenter, null);
    panelMain.add(scrollPaneCenter, BorderLayout.CENTER);
    getContentPane().add(panelMain);
  }
  
  // CSV 한 줄입니다. 구분 문자, ", 개행이 든 값만 "로 감쌉니다(SPEC-20261230-file-extractor-fixes REQ-4).
  public static String csvLine(Object[] cells){
	StringBuilder line = new StringBuilder();
	for(int i=0; i<cells.length; i++){
	  if(i>0) line.append(",");
	  line.append(CsvLine.quote(String.valueOf(cells[i]), ","));
	}
	return line.toString();
  }

  void jMenuItem1_actionPerformed(ActionEvent e){
	String[][] m_AllRows;
    String c = "\n";
    byte[] enter = c.getBytes();

	try{
	File dir = new File(m_projectpath+m_projectname+"/out");
	if (!dir.exists()) dir.mkdir();
    FileOutputStream FOS = new FileOutputStream(m_projectpath+m_projectname+"/out/client_table"+m_id+".csv");
	
	FOS.write(csvLine(tm.GetAllCols()).getBytes());
	FOS.write(enter);

    m_AllRows = tm.GetAllRows();
	for(int i=0; i<m_AllRows.length; i++){
      FOS.write(csvLine(m_AllRows[i]).getBytes());
      FOS.write(enter);
	}
    FOS.close();
	}catch(IOException ie){ logger.error("jMenuItem1_actionPerformed failed", ie); }
  }

  void jMenuItem2_actionPerformed(ActionEvent e){
    ((JXMScrollPane)scrollPaneCenter).Print();
  }

  void jMenuItem3_actionPerformed(ActionEvent e)
  {
    dispose();
  }

  void jMenuItem4_actionPerformed(ActionEvent e)
  {
    tm.SaveAllRows();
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