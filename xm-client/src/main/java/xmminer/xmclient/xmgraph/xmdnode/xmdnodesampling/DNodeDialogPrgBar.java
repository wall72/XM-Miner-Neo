
//Title:        Your Product Name
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Your Name
//Company:      Your Company
//Description:  Your description

package xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling;

import java.awt.*;
import javax.swing.*;
import java.awt.event.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DNodeDialogPrgBar extends JDialog {
  private static final Logger logger = LoggerFactory.getLogger(DNodeDialogPrgBar.class);

  // @cc:careful 옛 저장본에 든 값입니다(SPEC-20261225-open-project-guard REQ-6).
  private static final long serialVersionUID = -3102498916982629965L;
  XMDNodeSampling cs;

  JPanel panel1 = new JPanel();
  BorderLayout borderLayout1 = new BorderLayout();
  JProgressBar jProgressBar1 = new JProgressBar();
  JPanel jPanel1 = new JPanel();
  BorderLayout borderLayout2 = new BorderLayout();
  JButton jButton1 = new JButton();
  JScrollPane jScrollPane1 = new JScrollPane();
  JTextArea jTextArea1 = new JTextArea();

  public DNodeDialogPrgBar(Frame frame, String title, boolean modal, XMDNodeSampling ics) {
    super(frame, title, modal);
    cs = ics;
    try  {
      jbInit();
      pack();
    }
    catch(Exception ex) {
      logger.error("DNodeDialogPrgBar initialization failed", ex);
    }
  }

 /* public DNodeDialogPrgBar() {
    this(null, "", false, );
  } */

  void jbInit() throws Exception {
    panel1.setLayout(borderLayout1);
    borderLayout1.setVgap(5);
    jPanel1.setLayout(borderLayout2);
    jButton1.setText(xmminer.xmclient.XMText.get("dnode.cancel"));
    jButton1.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton1_actionPerformed(e);
      }
    });
    borderLayout2.setHgap(5);
    jProgressBar1.setPreferredSize(new Dimension(300, 30));
    jTextArea1.setBackground(new Color(204, 204, 204));
    this.setResizable(false);
    // 열린 뒤 콘텐츠가 잘리면 창을 키웁니다(SPEC-20261224-legacy-progress-tree-ui REQ-7, D-6).
    xmminer.xmclient.xmlib.XMDialogFit.install(this);
    getContentPane().add(panel1);
    panel1.add(jProgressBar1, BorderLayout.NORTH);
    panel1.add(jPanel1, BorderLayout.CENTER);
    jPanel1.add(jButton1, BorderLayout.EAST);
    jPanel1.add(jScrollPane1, BorderLayout.CENTER);
    jScrollPane1.getViewport().add(jTextArea1, null);
    panel1.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
  }

  void jButton1_actionPerformed(ActionEvent e)
  {
     cs.StopRunning();
  }
}

