package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import java.awt.*;
import javax.swing.*;
import java.awt.event.*;
import java.sql.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

public class DBLogin_Dialog extends JDialog {

  //start member variables declaration
  DBExt_Client_Module _DCM;
  boolean checkboolean = true;
  String m_projectname;
  //end of member variables declaration

  JPanel panel1 = new JPanel();
  BorderLayout borderLayout1 = new BorderLayout();
  JPanel jPanel1 = new JPanel();
  JPanel jPanel2 = new JPanel();
  JButton jButton1 = new JButton();
  JButton jButton2 = new JButton();
  JPanel jPanel3 = new JPanel();
  GridLayout gridLayout1 = new GridLayout();
  JPanel jPanel4 = new JPanel();
  JPanel jPanel5 = new JPanel();
  JPanel jPanel6 = new JPanel();
  JLabel jLabel1 = new JLabel();
  // 드라이버 줄은 Oracle 고정 표시입니다(SPEC-20261223-oracle19c-only REQ-2, D-2).
  JLabel jLabelDriver = new JLabel("Oracle");
  JLabel jLabel2 = new JLabel();
  JTextField jTextField1 = new JTextField();
  JLabel jLabel3 = new JLabel();
  JTextField jTextField2 = new JTextField();
  JLabel jLabel4 = new JLabel();
  JPasswordField jPasswordField1 = new JPasswordField();
  JButton jButton4 = new JButton();

  // Login_info[0]에 남기는 드라이버 이름입니다. 서버는 이 값을 보지 않고 늘 Oracle로 접속합니다(D-3).
  static final String ORACLE_DRIVER = "oracle.jdbc.OracleDriver";

  // New를 누를 때의 URL 틀: 서비스 이름 형식(D-1). SID·기술자 형식도 받습니다.
  static final String URL_TEMPLATE = "jdbc:oracle:thin:@//127.0.0.1:1521/ORCL";

  // 접속 실패 문구(REQ-4). 드라이버 오류 문구는 URL이나 자격 증명을 담을 수 있어 보이지 않습니다.
  static final String LOGIN_FAILED = "Could not connect to the database. Check the URL, login ID and password.";

  //Constructor
  public DBLogin_Dialog(JFrame frame, String title, boolean modal, DBExt_Client_Module d, String projectname) {
    super(frame, title, modal);
    _DCM = d;
    m_projectname = projectname;

    try {
      jbInit();
    }
    catch (Exception e) {
      e.printStackTrace();
    }
    pack();
  }

  void jbInit() throws Exception {
    panel1.setLayout(borderLayout1);
    jButton1.setActionCommand("CANCEL_Btn");
    jButton1.setText("Cancel");
    jButton1.addActionListener(new DBLogin_Dialog_jButton1_actionAdapter(this));
    jButton2.setMaximumSize(new Dimension(73, 29));
    jButton2.setMinimumSize(new Dimension(73, 29));
    jButton2.setPreferredSize(new Dimension(73, 29));
    jButton2.setActionCommand("OK_Btn");
    jButton2.setText("OK");
    jButton2.addActionListener(new DBLogin_Dialog_jButton2_actionAdapter(this));
    jPanel1.setLayout(gridLayout1);
    gridLayout1.setRows(4);
    jLabel1.setBackground(Color.darkGray);
    jLabel1.setFont(new java.awt.Font("Dialog", 1, 12));
    jLabel1.setHorizontalAlignment(SwingConstants.RIGHT);
    jLabel1.setHorizontalTextPosition(SwingConstants.LEFT);
    jLabel1.setText("Driver Name");
    jLabel2.setBackground(Color.darkGray);
    jLabel2.setFont(new java.awt.Font("Dialog", 1, 12));
    jLabel2.setMaximumSize(new Dimension(69, 18));
    jLabel2.setMinimumSize(new Dimension(69, 18));
    jLabel2.setPreferredSize(new Dimension(69, 18));
    jLabel2.setHorizontalAlignment(SwingConstants.RIGHT);
    jLabel2.setHorizontalTextPosition(SwingConstants.LEFT);
    jLabel2.setText("URL");
    jTextField1.setBorder(BorderFactory.createLoweredBevelBorder());
    jTextField1.setMaximumSize(new Dimension(280, 24));
    jTextField1.setMinimumSize(new Dimension(280, 24));
    jTextField1.setPreferredSize(new Dimension(280, 24));
    jTextField1.setText(URL_TEMPLATE);
    jLabel3.setBackground(Color.darkGray);
    jLabel3.setFont(new java.awt.Font("Dialog", 1, 12));
    jLabel3.setMaximumSize(new Dimension(69, 18));
    jLabel3.setMinimumSize(new Dimension(69, 18));
    jLabel3.setPreferredSize(new Dimension(69, 18));
    jLabel3.setHorizontalAlignment(SwingConstants.RIGHT);
    jLabel3.setHorizontalTextPosition(SwingConstants.LEFT);
    jLabel3.setText("Login ID");
    jTextField2.setBorder(BorderFactory.createLoweredBevelBorder());
    jTextField2.setMaximumSize(new Dimension(280, 24));
    jTextField2.setMinimumSize(new Dimension(280, 24));
    jTextField2.setPreferredSize(new Dimension(280, 24));
    jTextField2.setText("");
    jLabel4.setBackground(Color.darkGray);
    jLabel4.setFont(new java.awt.Font("Dialog", 1, 12));
    jLabel4.setMaximumSize(new Dimension(69, 18));
    jLabel4.setMinimumSize(new Dimension(69, 18));
    jLabel4.setPreferredSize(new Dimension(69, 18));
    jLabel4.setHorizontalAlignment(SwingConstants.RIGHT);
    jLabel4.setHorizontalTextPosition(SwingConstants.LEFT);
    jLabel4.setText("Password");
    jPasswordField1.setText("");
    jPasswordField1.setPreferredSize(new Dimension(280, 24));
    jPasswordField1.setMaximumSize(new Dimension(280, 24));
    jPasswordField1.setBorder(BorderFactory.createLoweredBevelBorder());
    jPasswordField1.setMinimumSize(new Dimension(280, 24));
    jLabelDriver.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabelDriver.setMaximumSize(new Dimension(280, 24));
    jLabelDriver.setMinimumSize(new Dimension(280, 24));
    jLabelDriver.setPreferredSize(new Dimension(240, 24));
    jPanel1.setBorder(BorderFactory.createEtchedBorder());
    jPanel2.setBackground(SystemColor.activeCaptionBorder);
    panel1.setMaximumSize(new Dimension(400, 200));
    panel1.setMinimumSize(new Dimension(400, 200));
    panel1.setPreferredSize(new Dimension(400, 200));
    jButton4.setPreferredSize(new Dimension(59, 29));
    jButton4.setText("New");
    jButton4.addActionListener(new DBLogin_Dialog_jButton4_actionAdapter(this));
    jPanel3.setPreferredSize(new Dimension(350, 39));
    jPanel6.setMinimumSize(new Dimension(350, 34));
    jPanel6.setPreferredSize(new Dimension(360, 34));
    getContentPane().add(panel1);
    panel1.add(jPanel1, BorderLayout.CENTER);
    jPanel1.add(jPanel3, null);
    jPanel3.add(jLabel1, null);
    jPanel3.add(jLabelDriver, null);
    jPanel3.add(jButton4, null);
    jPanel1.add(jPanel6, null);
    jPanel6.add(jLabel2, null);
    jPanel6.add(jTextField1, null);
    jPanel1.add(jPanel5, null);
    jPanel5.add(jLabel3, null);
    jPanel5.add(jTextField2, null);
    jPanel1.add(jPanel4, null);
    jPanel4.add(jLabel4, null);
    jPanel4.add(jPasswordField1, null);
    panel1.add(jPanel2, BorderLayout.SOUTH);
    jPanel2.add(jButton2, null);
    jPanel2.add(jButton1, null);

    setResizable(false);

    // 드라이버 콤보와 드라이버별 기본값(M*·O*) 저장 줄은 없앴습니다(SPEC-20261223-oracle19c-only REQ-2, D-2).
    // 저장된 Login_info의 드라이버 이름은 보지 않습니다(D-3).
    try{
	  String[] LoginInfo = _DCM.XnodeDBMetaDataReads("Login_info", m_projectname);
      if(LoginInfo[0] != null){
        jTextField1.setText(LoginInfo[1]);
        jTextField1.setEditable(false);
        jTextField2.setText(LoginInfo[2]);
        jTextField2.setEditable(false);
        jPasswordField1.setText("");
      }
	}catch(Exception e){}

    jTextField1.setEditable(false);
    jTextField2.setEditable(false);
  }

  void jButton2_actionPerformed(ActionEvent e) {
    Cursor oldCursor = getCursor();
    setCursor(new Cursor(Cursor.WAIT_CURSOR));
    _DCM.dbDisConnect();

    String[] LoginInfo = new String[4];
    LoginInfo[0] = ORACLE_DRIVER;
    LoginInfo[1] = jTextField1.getText();
    LoginInfo[2] = jTextField2.getText();
    LoginInfo[3] = new String(jPasswordField1.getPassword());
    String error = connectAndSave(_DCM, LoginInfo, checkboolean, m_projectname);
    setCursor(oldCursor);
    if(error == null) dispose();
    // 실패하면 대화상자를 연 채로 영문 오류를 보입니다(SPEC-20261223-oracle19c-only REQ-4).
    else JOptionPane.showMessageDialog(this, error, "DB Login", JOptionPane.ERROR_MESSAGE);
  }

  // 접속하고 성공하면 접속 정보를 메타에 저장합니다. 성공하면 null, 실패하면 오류 문구를 돌려줍니다.
  // 화면 없이 테스트하는 이음새입니다(SPEC-20261223-oracle19c-only Plan 2, AC-4).
  static String connectAndSave(DBExt_Client_Module dcm, String[] LoginInfo, boolean checkboolean, String projectname) {
    try{
      dcm.dbConnect(LoginInfo[0],LoginInfo[1],LoginInfo[2],LoginInfo[3]);
      dcm.XnodeDBMetaDataSave("DB_info",LoginInfo[0], projectname);
      dcm.XnodeDBMetaDataSave("Login_info",LoginInfo, projectname);

      if(checkboolean == false){
        dcm.XnodeDBMetaDataSave("colList", "nonenull", projectname);
        dcm.XnodeDBMetaDataSave("colType", "nonenull", projectname);
        dcm.XnodeDBMetaDataSave("tabList", "nonenull", projectname);
        dcm.XnodeDBMetaDataSave("treeNode", "2", projectname);
        dcm.XnodeDBMetaDataSave("sql", "nonenull", projectname);
      }
      return null;
    }catch(XNodeDBException xe){
      return LOGIN_FAILED;
    }
  }

  void jButton1_actionPerformed(ActionEvent e) {
    dispose();
  }

  void jButton4_actionPerformed(ActionEvent e) {
    jTextField1.setText(URL_TEMPLATE);
    jTextField1.setEditable(true);
    jTextField2.setText("");
    jTextField2.setEditable(true);
    jPasswordField1.setText("");
    checkboolean = false ;
  }
}

class DBLogin_Dialog_jButton2_actionAdapter implements java.awt.event.ActionListener {
  DBLogin_Dialog adaptee;

  DBLogin_Dialog_jButton2_actionAdapter(DBLogin_Dialog adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.jButton2_actionPerformed(e);
  }
}

class DBLogin_Dialog_jButton1_actionAdapter implements java.awt.event.ActionListener {
  DBLogin_Dialog adaptee;

  DBLogin_Dialog_jButton1_actionAdapter(DBLogin_Dialog adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.jButton1_actionPerformed(e);
  }
}

class DBLogin_Dialog_jButton4_actionAdapter implements java.awt.event.ActionListener {
  DBLogin_Dialog adaptee;

  DBLogin_Dialog_jButton4_actionAdapter(DBLogin_Dialog adaptee) {
    this.adaptee = adaptee;
  }

  public void actionPerformed(ActionEvent e) {
    adaptee.jButton4_actionPerformed(e);
  }
}