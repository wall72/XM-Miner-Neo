package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.*;

import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Dialog_HeaderSet extends JDialog {
  private static final Logger logger = LoggerFactory.getLogger(Dialog_HeaderSet.class);

  JPanel panel1 = new JPanel();
  HeaderSetPanel panel2 = null;
  JButton button_ok = new JButton();
  JButton button_cancel = new JButton();
  Border border1;
  JPanel jPanel1 = new JPanel();
  GridBagLayout gridBagLayout1 = new GridBagLayout();
  GridBagLayout gridBagLayout2 = new GridBagLayout();
  TitledBorder titledBorder1;

  CorbaAgent agent = null;
  InputFrame frame = null;

  public Dialog_HeaderSet(JFrame fr, InputFrame f, String title, boolean modal, CorbaAgent a, XMXNodeFileInfo i) {
    super(fr, title, modal);
    try {
      frame = f;
      agent = a;
      panel2 = new HeaderSetPanel(agent, i);
      jbInit();
    }
    catch (Exception e) {
      logger.error("Dialog_HeaderSet initialization failed", e);
    }

    pack();
  }

  private void jbInit() throws Exception {
    border1 = BorderFactory.createRaisedBevelBorder();
    titledBorder1 = new TitledBorder("");
    jPanel1.setLayout(gridBagLayout2);
    button_ok.setFont(new java.awt.Font("Dialog", 0, 12));
    button_ok.setBorder(BorderFactory.createEtchedBorder());
    button_ok.setMinimumSize(new Dimension(90, 30));
    button_ok.setPreferredSize(new Dimension(90, 30));
    button_ok.setText(XMText.get("file.ok"));
    button_ok.addActionListener(new Dialog_HeaderSet_button_ok_actionAdapter(this));
    button_cancel.setFont(new java.awt.Font("Dialog", 0, 12));
    button_cancel.setBorder(BorderFactory.createEtchedBorder());
    button_cancel.setMaximumSize(new Dimension(90, 30));
    button_cancel.setMinimumSize(new Dimension(90, 30));
    button_cancel.setPreferredSize(new Dimension(90, 30));
    button_cancel.setText(XMText.get("file.cancel"));
    button_cancel.addActionListener(new Dialog_HeaderSet_button_cancel_actionAdapter(this));
    this.addWindowListener(new Dialog_HeaderSet_this_windowAdapter(this));
    panel1.setLayout(gridBagLayout1);
    panel1.setPreferredSize(new Dimension(700, 500));
    jPanel1.setBorder(BorderFactory.createEtchedBorder());
    jPanel1.setPreferredSize(new Dimension(700, 55));
    this.setResizable(false);
    panel1.add(panel2, new GridBagConstraints(0, 0, 1, 1, 1.0, 1.0
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    panel1.add(jPanel1, new GridBagConstraints(0, 1, 1, 1, 1.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel1.add(button_ok, new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.EAST, GridBagConstraints.NONE, new Insets(10, 490, 10, 0), 0, 0));
    jPanel1.add(button_cancel, new GridBagConstraints(2, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.NORTH, GridBagConstraints.NONE, new Insets(10, 5, 10, 20), 0, 0));
    getContentPane().add(panel1);
  }// end of jbInit

  // OK
  void button_ok_actionPerformed(ActionEvent e)
  {
      panel2.reflectModifiedInfo();
      frame.inputValues.add(new String("OK"));
      frame.inputValues.add(this.panel2.info);
      dispose();
  }

  // Cancel
  void button_cancel_actionPerformed(ActionEvent e) {
      cancel(frame.inputValues, panel2);
      dispose();
  }

  // 대화상자 없이 테스트하려고 정적 메서드로 뺐습니다(InputFrame은 창이라 화면 없이는 만들 수 없습니다).
  static void cancel(java.util.Vector values, HeaderSetPanel panel)
  {
      panel.revert();
      values.add(new String("CANCEL"));
  }

  // X로 닫으면 취소와 같습니다(SPEC-20261230-file-extractor-fixes REQ-13).
  void this_windowClosing(WindowEvent e) {
    button_cancel_actionPerformed(null);
  }
}

class Dialog_HeaderSet_button_ok_actionAdapter implements ActionListener {
  Dialog_HeaderSet adaptee;

  Dialog_HeaderSet_button_ok_actionAdapter(Dialog_HeaderSet adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.button_ok_actionPerformed(e);
  }
}

class Dialog_HeaderSet_button_cancel_actionAdapter implements ActionListener {
  Dialog_HeaderSet adaptee;

  Dialog_HeaderSet_button_cancel_actionAdapter(Dialog_HeaderSet adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.button_cancel_actionPerformed(e);
  }
}

class Dialog_HeaderSet_this_windowAdapter extends WindowAdapter {
  Dialog_HeaderSet adaptee;

  Dialog_HeaderSet_this_windowAdapter(Dialog_HeaderSet adaptee) {
    this.adaptee = adaptee;
  }

  public void windowClosing(WindowEvent e) {
    adaptee.this_windowClosing(e);
  }
}
