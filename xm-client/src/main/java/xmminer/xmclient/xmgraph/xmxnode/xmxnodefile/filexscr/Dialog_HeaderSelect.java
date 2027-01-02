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

public class Dialog_HeaderSelect extends JDialog {
  private static final Logger logger = LoggerFactory.getLogger(Dialog_HeaderSelect.class);

  JPanel panel1 = new JPanel();
  HeaderSelectPanel panel2 = null; //new HeaderSelectPanel();
  JButton button_ok = new JButton();
  JButton button_cancel = new JButton();
  Border border1;
  JPanel jPanel1 = new JPanel();
  GridBagLayout gridBagLayout1 = new GridBagLayout();
  GridBagLayout gridBagLayout2 = new GridBagLayout();
  TitledBorder titledBorder1;

  CorbaAgent agent = null;
  InputFrame frame = null;

  public Dialog_HeaderSelect(JFrame fr, InputFrame f, String title, boolean modal, CorbaAgent a, Point loc, ModifyPanel panel) {
    super(fr, title, modal);
    try {
      frame = f;
      agent = a;
      panel2 = new HeaderSelectPanel(agent, loc, panel);
      jbInit();
    }
    catch (Exception e) {
      logger.error("Dialog_HeaderSelect initialization failed", e);
    }

    pack();
  }

  private void jbInit() throws Exception {
    border1 = BorderFactory.createRaisedBevelBorder();
    titledBorder1 = new TitledBorder("");
    jPanel1.setLayout(gridBagLayout2);
    button_ok.setFont(new java.awt.Font("Dialog", 0, 12));
    button_ok.setBorder(BorderFactory.createRaisedBevelBorder());
    button_ok.setMinimumSize(new Dimension(90, 30));
    button_ok.setPreferredSize(new Dimension(90, 30));
    button_ok.setText(XMText.get("file.ok"));
    button_ok.addActionListener(new Dialog_HeaderSelect_button_ok_actionAdapter(this));
    button_cancel.setFont(new java.awt.Font("Dialog", 0, 12));
    button_cancel.setBorder(BorderFactory.createRaisedBevelBorder());
    button_cancel.setMaximumSize(new Dimension(90, 30));
    button_cancel.setMinimumSize(new Dimension(90, 30));
    button_cancel.setPreferredSize(new Dimension(90, 30));
    button_cancel.setText(XMText.get("file.cancel"));
    button_cancel.addActionListener(new Dialog_HeaderSelect_button_cancel_actionAdapter(this));
    this.addWindowListener(new Dialog_HeaderSelect_this_windowAdapter(this));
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
      if (addOkValues(frame.inputValues, panel2.hdrfileExist, panel2.delimiterSelect,
              panel2.getHeaderFile(), panel2.getColumnDelimiter())) {
          dispose();
      } else {
          CXMDialog.errorDialog(new JPanel(), XMText.get("file.head.needTarget"));
      }
  }// end of button_ok_actionPerformed

  // 확인 결과를 결과 목록에 넣고, 입력 검사를 통과했는지 돌려줍니다(SPEC-20261223-file-data-encoding REQ-9).
  // 대화상자 없이 테스트하려고 정적 메서드로 뺐습니다. OK는 검사를 통과한 뒤에만 넣습니다.
  // 예전에는 검사 전에 넣어서, 거부 뒤 취소하면 [OK, CANCEL]이 남고 ModifyPanel이 get(2)에서 죽었습니다.
  static boolean addOkValues(java.util.List values, boolean hdrfileExist, boolean delimiterSelect,
          Object headerFile, String delimiter)
  {
      if (hdrfileExist) {
          values.add(new String("OK"));
          values.add(new String("HEADERFILE"));
          values.add(headerFile);
          return true;
      } else if (delimiterSelect) {
          values.add(new String("OK"));
          values.add(new String("DELIMITER"));
          values.add(delimiter);
          return true;
      }
      return false;
  }

  // Cancel
  void button_cancel_actionPerformed(ActionEvent e)
  {
      frame.inputValues.add(new String("CANCEL"));
      dispose();
  }

  void this_windowClosing(WindowEvent e) {
    dispose();
  }
}

class Dialog_HeaderSelect_button_ok_actionAdapter implements ActionListener {
  Dialog_HeaderSelect adaptee;

  Dialog_HeaderSelect_button_ok_actionAdapter(Dialog_HeaderSelect adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.button_ok_actionPerformed(e);
  }
}

class Dialog_HeaderSelect_button_cancel_actionAdapter implements ActionListener {
  Dialog_HeaderSelect adaptee;

  Dialog_HeaderSelect_button_cancel_actionAdapter(Dialog_HeaderSelect adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.button_cancel_actionPerformed(e);
  }
}

class Dialog_HeaderSelect_this_windowAdapter extends WindowAdapter {
  Dialog_HeaderSelect adaptee;

  Dialog_HeaderSelect_this_windowAdapter(Dialog_HeaderSelect adaptee) {
    this.adaptee = adaptee;
  }

  public void windowClosing(WindowEvent e) {
    adaptee.this_windowClosing(e);
  }
}
