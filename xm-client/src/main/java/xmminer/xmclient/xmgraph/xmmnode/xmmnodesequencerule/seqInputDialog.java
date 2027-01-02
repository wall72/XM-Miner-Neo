package xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule;

import java.awt.*;
import javax.swing.*;
import java.io.*;
import javax.swing.border.*;
import javax.swing.table.TableColumn;
import javax.swing.event.*;
import java.awt.event.*;
import java.util.StringTokenizer;
import java.util.Vector;
import java.lang.Integer;
import xmminer.xmclient.XMText;
import org.slf4j.LoggerFactory;

public class seqInputDialog extends JDialog{
  JPanel panel1 = new JPanel();
  BorderLayout borderLayout1 = new BorderLayout();
  JPanel jPanel1 = new JPanel();
  JPanel jPanel3 = new JPanel();
  JPanel jPanel5 = new JPanel();
  ImageIcon imageBanner = new ImageIcon(xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.seqInputDialog.class.getResource("/xmminer/xmclient/images/seq_banner.jpg"));
  JLabel jLabel1 = new JLabel(imageBanner);
  JTabbedPane jTabbedPane1 = new JTabbedPane();
  BorderLayout borderLayout2 = new BorderLayout();
  JPanel jPanel6 = new JPanel();
  JPanel jPanel7 = new JPanel();
  JPanel jPanel8 = new JPanel();
  BorderLayout borderLayout3 = new BorderLayout();
  JPanel jPanel9 = new JPanel();
  JLabel jLabel2 = new JLabel();
  JTextField jTextField1 = new JTextField();
  JPanel jPanel10 = new JPanel();
  JButton jButton1 = new JButton();
  JButton jButton2 = new JButton();
  TitledBorder titledBorder1;
  TitledBorder titledBorder2;
  TitledBorder titledBorder3;
  TitledBorder titledBorder4;
  JLabel jLabel4 = new JLabel();
  JTextField jTextField2 = new JTextField();
  JComboBox jComboBox1 = new JComboBox();
  JLabel jLabel5 = new JLabel();
  JTextField jTextField3 = new JTextField();
  JComboBox jComboBox2 = new JComboBox();
  JPanel jPanel12 = new JPanel();
  TitledBorder titledBorder5;
  JPanel jPanel13 = new JPanel();
  JLabel jLabel6 = new JLabel();
  JLabel jLabel7 = new JLabel();
  JLabel jLabel8 = new JLabel();
  JLabel jLabel9 = new JLabel();
  FlowLayout flowLayout2 = new FlowLayout();
  JPanel jPanel14 = new JPanel();
  JPanel jPanel15 = new JPanel();
  JPanel jPanel16 = new JPanel();
  JButton jButton6 = new JButton();
  JButton jButton7 = new JButton();
  JLabel jLabel3 = new JLabel();
  JButton jButton8 = new JButton();
  JTextField jTextField4 = new JTextField();
  JLabel jLabel10 = new JLabel();
  JTextField jTextField5 = new JTextField();
  JLabel jLabel11 = new JLabel();
  JTextField jTextField6 = new JTextField();
  JScrollPane jScrollPane1 = new JScrollPane();
  JTable jTable1 = new JTable();   //table data input

  String modelName;     //모델명
  String projectName;
  String metaFile;
  String projectpath;

  int num_instances;  //DB의 row수
  int num_attributes; //DB의 Attributes수
  int transNumber;    //transaction 수
  int num_rows;       //table의 row수(= DB의 Attributes수)
  int num_columns;    //column수(3개)

  float min_sup = 0f;
  float min_conf = 0f;
  int min_sup_type;   //min_conf_type

  seqTableModel seqModel = new seqTableModel();  //table model

  String transIDFld, targetFld, timeFld;

  XMMNodeSequenceRule m_xmmsequence;

  JLabel jLabel12 = new JLabel();
  JLabel jLabel13 = new JLabel();
  JPanel jPanel11 = new JPanel();
  JLabel jLabel14 = new JLabel();
  JLabel jLabel15 = new JLabel();
  FlowLayout flowLayout4 = new FlowLayout();
  BorderLayout borderLayout4 = new BorderLayout();
  BorderLayout borderLayout5 = new BorderLayout();
  BorderLayout borderLayout6 = new BorderLayout();
  BorderLayout borderLayout7 = new BorderLayout();

  //constructor
  // 입력 메타를 읽지 못하면 던집니다. 반쯤 만든 창에서 저장할 수 없습니다(SPEC-20261225-rest-mnode-rules REQ-11).
  public seqInputDialog(Frame frame, String title, boolean modal, XMMNodeSequenceRule xmmnode,
      String project, String projectPath, String metaFileName) throws Exception {
    super(frame, title, modal);
    jbInit();
    load(xmmnode, project, projectPath, metaFileName);
    SwingUtilities.updateComponentTreeUI(this);
    pack();
  }


  public seqInputDialog(Frame frame, String title, boolean modal){
    super(frame, title, modal);

    try{
      jbInit();
      pack();
    }catch(Exception ex){
      // static 로거를 두면 적지 않은 serialVersionUID가 바뀝니다(SavedProjectCompatTest).
      LoggerFactory.getLogger(seqInputDialog.class).error("seqInputDialog initialization failed", ex);
    }
  }

  public seqInputDialog(){
    this(null, "", false);
  }

  void jbInit() throws Exception{
    titledBorder1 = new TitledBorder(XMText.get("mnode.db.select"));
    titledBorder2 = new TitledBorder(new EtchedBorder(EtchedBorder.RAISED,Color.white,new Color(142, 142, 142)),XMText.get("mnode.db.info"));
    titledBorder3 = new TitledBorder(new EtchedBorder(EtchedBorder.RAISED,Color.white,new Color(142, 142, 142)),XMText.get("mnode.db.fields"));
    titledBorder4 = new TitledBorder(new EtchedBorder(EtchedBorder.RAISED,Color.white,new Color(142, 142, 142)),XMText.get("mnode.db.variables"));
    titledBorder5 = new TitledBorder(new EtchedBorder(EtchedBorder.RAISED,Color.white,new Color(142, 142, 142)),XMText.get("mnode.db.transactionInfo"));
    panel1.setLayout(borderLayout1);
    jLabel1.setFont(new java.awt.Font("Dialog", 0, 18));
    jLabel1.setBorder(BorderFactory.createEtchedBorder());
    jPanel5.setLayout(borderLayout4);
    jPanel3.setLayout(borderLayout2);
    jPanel6.setLayout(borderLayout3);
    jLabel2.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel2.setText(XMText.get("mnode.modelName"));
    jTextField1.setPreferredSize(new Dimension(120, 22));
    jTextField1.setText("model01");
    jTextField1.addActionListener(new java.awt.event.ActionListener() {
      public void actionPerformed(ActionEvent e) {
        jTextField1_actionPerformed(e);
      }
    });
    jPanel9.setLayout(borderLayout5);
    jPanel10.setBorder(titledBorder4);
    jPanel10.setPreferredSize(new Dimension(520, 160));
    jButton1.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton1.setBorder(BorderFactory.createRaisedBevelBorder());
    jButton1.setPreferredSize(new Dimension(90, 29));
    jButton1.setText(XMText.get("mnode.ok"));
    jButton1.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jButton1_actionPerformed(e);
      }
    });
    jButton2.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton2.setBorder(BorderFactory.createRaisedBevelBorder());
    jButton2.setPreferredSize(new Dimension(90, 29));
    jButton2.setText(XMText.get("mnode.cancel"));
    jButton2.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jButton2_actionPerformed(e);
      }
    });
    jLabel4.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel4.setText(XMText.get("mnode.minSupport"));
    jLabel4.setPreferredSize(new Dimension(210, 18));
    jTextField2.setPreferredSize(new Dimension(100, 22));
    jTextField2.setText("20");
    jTextField2.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jTextField2_actionPerformed(e);
      }
    });
    jComboBox1.setFont(new java.awt.Font("Dialog", 0, 12));
    jComboBox1.setPreferredSize(new Dimension(70, 27));
    String items[] ={XMText.get("mnode.unit.count"), "%"};
    for (int i = 0; i < 2; i++) jComboBox1.addItem(items[i]);
    jComboBox1.setSelectedItem(XMText.get("mnode.unit.count"));
    jComboBox1.setEditable(false);

    jLabel5.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel5.setText(XMText.get("mnode.minConfidence"));
    jLabel5.setPreferredSize(new Dimension(210, 18));
    jTextField3.setPreferredSize(new Dimension(100, 22));
    jTextField3.setText("0.6");
    jTextField3.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jTextField3_actionPerformed(e);
      }
    });
    jComboBox2.setFont(new java.awt.Font("Dialog", 0, 12));
    jComboBox2.setPreferredSize(new Dimension(70, 27));
    jComboBox2.addItem("%");
    jComboBox2.setSelectedItem("%");
    jComboBox2.setEditable(false);

    jPanel12.setBorder(titledBorder2);
    jPanel12.setPreferredSize(new Dimension(520, 60));
    jPanel13.setBorder(titledBorder3);
    jPanel13.setPreferredSize(new Dimension(520, 195));
    jPanel13.setLayout(flowLayout2);
    jLabel6.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel6.setPreferredSize(new Dimension(80, 18));
    jLabel6.setText(XMText.get("mnode.instanceCount"));
    jLabel7.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel7.setPreferredSize(new Dimension(70, 18));
    jLabel8.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel8.setPreferredSize(new Dimension(70, 18));
    jLabel8.setText(XMText.get("mnode.columnCount"));
    jLabel9.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel9.setPreferredSize(new Dimension(70, 18));

    jPanel14.setPreferredSize(new Dimension(240, 160));
    jPanel14.setLayout(borderLayout7);
    jPanel15.setPreferredSize(new Dimension(50, 80));
    jPanel16.setPreferredSize(new Dimension(150, 160));
    jButton6.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton6.setPreferredSize(new Dimension(33, 22));
    jButton6.setMargin(new Insets(2, 2, 2, 2));
    jButton6.setText("→");
    jButton6.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jButton6_actionPerformed(e);
      }
    });
    jButton7.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton7.setPreferredSize(new Dimension(33, 22));
    jButton7.setMargin(new Insets(2, 2, 2, 2));
    jButton7.setText("→");
    jButton7.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jButton7_actionPerformed(e);
      }
    });
    jLabel3.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel3.setPreferredSize(new Dimension(110, 18));
    jLabel3.setHorizontalAlignment(SwingConstants.LEFT);
    jLabel3.setText(XMText.get("mnode.customerId"));
    jButton8.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton8.setPreferredSize(new Dimension(33, 22));
    jButton8.setMargin(new Insets(2, 2, 2, 2));
    jButton8.setText("→");
    jButton8.addActionListener(new java.awt.event.ActionListener(){
      public void actionPerformed(ActionEvent e){
        jButton8_actionPerformed(e);
      }
    });
    jTextField4.setPreferredSize(new Dimension(110, 22));
    jLabel10.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel10.setPreferredSize(new Dimension(110, 18));
    jLabel10.setHorizontalAlignment(SwingConstants.LEFT);
    jLabel10.setText(XMText.get("mnode.productField"));
    jTextField5.setPreferredSize(new Dimension(110, 22));
    jLabel11.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel11.setPreferredSize(new Dimension(110, 18));
    jLabel11.setToolTipText("");
    jLabel11.setHorizontalAlignment(SwingConstants.LEFT);
    jLabel11.setText(XMText.get("mnode.timeField"));
    jTextField6.setPreferredSize(new Dimension(110, 22));
    jScrollPane1.setPreferredSize(new Dimension(240, 150));

    jLabel12.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel12.setPreferredSize(new Dimension(95, 18));
    jLabel12.setText(XMText.get("mnode.transactionCount"));
    jLabel13.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel13.setPreferredSize(new Dimension(70, 18));
    jPanel11.setBorder(titledBorder5);
    jPanel11.setPreferredSize(new Dimension(520, 60));
    jLabel14.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel14.setText(XMText.get("mnode.transactionCount") + " ");
    jLabel15.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel15.setPreferredSize(new Dimension(70, 18));
    jTabbedPane1.setFont(new java.awt.Font("Dialog", 0, 12));
    jPanel1.setLayout(flowLayout4);
    flowLayout4.setAlignment(FlowLayout.RIGHT);
    flowLayout4.setHgap(10);
    flowLayout4.setVgap(10);
    jPanel1.setBorder(BorderFactory.createEtchedBorder());
    jPanel5.setPreferredSize(new Dimension(500, 50));
    jPanel8.setBorder(BorderFactory.createEtchedBorder());
    jPanel7.setLayout(borderLayout6);
    getContentPane().add(panel1);
    panel1.add(jPanel3, BorderLayout.CENTER);
    jPanel3.add(jTabbedPane1, BorderLayout.CENTER);
    jTabbedPane1.add(jPanel6, XMText.get("mnode.tab.parameters"));
    jPanel6.add(jPanel8, BorderLayout.NORTH);
    jPanel8.add(jLabel2, null);
    jPanel8.add(jTextField1, null);
    jPanel6.add(jPanel9, BorderLayout.CENTER);
    jPanel9.add(jPanel11, BorderLayout.NORTH);
    jPanel11.add(jLabel14, null);
    jPanel11.add(jLabel15, null);
    jPanel9.add(jPanel10, BorderLayout.CENTER);
    jPanel10.add(jLabel4, null);
    jPanel10.add(jTextField2, null);
    jPanel10.add(jComboBox1, null);
    jPanel10.add(jLabel5, null);
    jPanel10.add(jTextField3, null);
    jPanel10.add(jComboBox2, null);
    jTabbedPane1.add(jPanel7, XMText.get("mnode.tab.columns"));
    jPanel7.add(jPanel12, BorderLayout.NORTH);
    jPanel12.add(jLabel6, null);
    jPanel12.add(jLabel7, null);
    jPanel12.add(jLabel8, null);
    jPanel12.add(jLabel9, null);
    jPanel12.add(jLabel12, null);
    jPanel12.add(jLabel13, null);
    jPanel7.add(jPanel13, BorderLayout.CENTER);
    jPanel13.add(jPanel14, null);
    jPanel14.add(jScrollPane1, BorderLayout.CENTER);
    jScrollPane1.getViewport().add(jTable1, null);
    jPanel13.add(jPanel15, null);
    jPanel15.add(jButton6, null);
    jPanel15.add(jButton7, null);
    jPanel15.add(jButton8, null);
    jPanel13.add(jPanel16, null);
    jPanel16.add(jLabel3, null);
    jPanel16.add(jTextField4, null);
    jPanel16.add(jLabel10, null);
    jPanel16.add(jTextField5, null);
    jPanel16.add(jLabel11, null);
    jPanel16.add(jTextField6, null);
    panel1.add(jPanel5, BorderLayout.NORTH);
    jPanel5.add(jLabel1, BorderLayout.CENTER);
    panel1.add(jPanel1, BorderLayout.SOUTH);
    jPanel1.add(jButton1, null);
    jPanel1.add(jButton2, null);
    this.setResizable(false);
  }

  public String int2Str(int i){
    Integer ii = new Integer(i);
    return ii.toString();
  }

  public String float2Str(float f){
    Float ff = new Float(f);
    return ff.toString();
  }

  public int str2Int(String str){
    Integer i = new Integer(str);
   	return i.intValue();
  }

  public float str2Float(String str){
    Float f = new Float(str);
   	return f.floatValue();
  }

  private void tableSetting(){
    //한번에 하나의 row만 선택되도록 한다.(default는 멀티 row 선택 가능)
    jTable1.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

    Vector attriName = new Vector();  //attribute name을 저장할 Vector
    Vector attriType = new Vector();  //attribute type을 저장할 Vector
    getAttributesList(attriName, attriType);

    seqModel.setData(attriName, attriType);  //tableModel의 data값을 setting
    jTable1.tableChanged(new TableModelEvent(seqModel) );
    jTable1.setModel(seqModel);

    //2번째 칼럼(checkbox)은 edit 가능하게(frolle)

    //column width 조절하기
    TableColumn column = null;
    for (int i = 0; i < 3; i++){
      column = jTable1.getColumnModel().getColumn(i); //return : TableColumnModel, TableColumn
      if(i == 0){
        column.setPreferredWidth(40);
      }else if(i == 1){
        column.setPreferredWidth(120);
      }else{
        column.setPreferredWidth(80);
      }
    }//end for
  }

  // 노드의 설정과 입력 메타를 화면에 채웁니다(SPEC-20261225-rest-mnode-rules REQ-11). 생성자와 headless 테스트가 부릅니다.
  protected void load(XMMNodeSequenceRule xmmnode, String project, String projectPath, String metaFileName)
      throws Exception {
    num_columns = 3;
    m_xmmsequence = xmmnode;

    projectName = project;
    projectpath = projectPath;
    metaFile = metaFileName;
    modelName = m_xmmsequence.model;

    transNumber = m_xmmsequence.transNumber;    //transaction 수

    min_sup = m_xmmsequence.min_sup;
    min_conf = m_xmmsequence.min_conf;
    min_sup_type = m_xmmsequence.min_sup_type;

    transIDFld = m_xmmsequence.transIDFld;
    targetFld = m_xmmsequence.targetFld;
    timeFld = m_xmmsequence.timeFld;

    inputMeta = m_xmmsequence.m_sMNodeSequence.readMeta(projectName, metaFile);
    tableSetting();   //table setting
    setParameter();
  }

  // 검사와 서버 거절 안내입니다. protected: headless 테스트가 기록기로 덮어씁니다.
  protected void showInputError(String message){
    MessageBox  err_box = new MessageBox(this,XMText.get("mnode.errorTitle"),true,XMText.get("mnode.inputError"),"  " + message);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension frameSize = err_box.getSize();
    if (frameSize.height > screenSize.height) frameSize.height = screenSize.height;
    if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
    err_box.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
    err_box.setVisible(true);
  }

  protected void showServerFailure(){
    JOptionPane.showMessageDialog(this, XMText.get("notice.dataNotPrepared"));
  }

  // 입력 메타입니다. 레거시 getProfile처럼 없거나 빈 값은 "null"입니다.
  private java.util.Map<String, String> inputMeta;

  private String profile(String key){
    String value = inputMeta.get(key);
    return value == null || value.isEmpty() ? "null" : value;
  }

  private void getAttributesList(Vector attriName, Vector attriType){

    //project에서 dataFile명을 가져온다.

    //meta파일을 읽어 num_rows와 num_columns을 초기화한다. (frolle)
    String rowNumStr = profile("NUMBER_OF_ROWS");
    String colNumStr = profile("NUMBER_OF_COLUMNS"); //attributes 수
    String colList =  profile("COLUMN_LIST");
    String newColList = profile("NEW_COLUMN_LIST");
    String colIndex = profile("COLUMN_INDEX");
    String newColIndex = new String();

    if(!newColList.equals("null")) newColIndex = profile("NEW_COLUMN_INDEX");

    //DB의 instances 수를 set한다.
    if(!rowNumStr.equals("null")) num_instances = Integer.parseInt(rowNumStr);
    else num_instances = -1; //임시 세팅

    //colList와 colIndex를 가지고 attribute name을 구한다.
    StringTokenizer tokend_colList = new StringTokenizer(colList, "^");
    while(tokend_colList.hasMoreElements()){
      attriName.add( (String)tokend_colList.nextElement() ); //column list를 temp 벡터에 넣는다.
    }
    StringTokenizer tokend_colIndex = new StringTokenizer(colIndex, "^");
    int num_rows = tokend_colIndex.countTokens();

    //newColList와 newColIndex를 가지고 나머지 attribute name을 구한다.
    if(!newColList.equals("null")){
	  StringTokenizer tokend_newColList = new StringTokenizer(newColList, "^");
	  while(tokend_newColList.hasMoreElements()) attriName.add( (String)tokend_newColList.nextElement() ); //column list를 temp 벡터에 넣는다.
	  StringTokenizer tokend_newColIndex = new StringTokenizer(newColIndex, "^");
      num_rows += tokend_newColIndex.countTokens();
	}

	//DB의 Attributes 수를 set한다.
    num_attributes = num_rows;    //table의 row수(= DB의 Attributes수)

    //column의 type을 구해 attriType Vector에 저장한다.
    String colName, colType, colProperty;
    int size = attriName.size();
    for(int i = 0; i < size; i++){
      colName = (String)attriName.elementAt(i);
      colProperty =  profile(colName);  //해당 column 속성을 읽는다.
      StringTokenizer tokend_colProperty = new StringTokenizer(colProperty, "^");
      colType = (String)tokend_colProperty.nextElement(); //column 속성에서 column type을 얻는다.
      attriType.add(colType);
    }
  }

  private void setParameter(){   //파일에서 읽어 파라미터 값을 세팅한다~~
    //setting
    jTextField1.setText(modelName);
    jComboBox1.setSelectedIndex(min_sup_type);  //0: 개, 1: %

    if( min_sup_type == 0){  //개
      jTextField2.setText(int2Str((int)min_sup));  //min_sup
    }else{  //"%"
      Float ff = new Float(min_sup);
      jTextField2.setText(ff.toString()); //min_sup
    }

    Float ff = new Float(min_conf);
    jTextField3.setText(ff.toString());   //min_conf

    if(num_instances != -1){
      String num = int2Str(num_instances);
      jLabel7.setText(num);   //두번째 탭의 instance 수
    }else{
      jLabel7.setText("");   //두번째 탭의 instance 수
    }

    if(transNumber != -1){
      String num = int2Str(transNumber);
      jLabel15.setText(num);  //첫번째 탭의 transaction 수
      jLabel13.setText(num);  //두번째 탭의 transaction 수
    }else{
      jLabel15.setText("");  //첫번째 탭의 transaction 수
      jLabel13.setText("");  //두번째 탭의 transaction 수
    }

    jLabel9.setText(int2Str(num_attributes));    //두번째 탭의 Attributes 수

    jTextField4.setText(transIDFld);
    jTextField5.setText(targetFld);
    jTextField6.setText(timeFld);

    jTextField4.setEditable(false);
	  jTextField5.setEditable(false);
	  jTextField6.setEditable(false);
  }

  void jTextField2_actionPerformed(ActionEvent e) { //minimum support check
    String temp = jTextField2.getText();
    if(temp.length() > 0) min_sup = Float.parseFloat(temp);
    int SelectedIndex = jComboBox1.getSelectedIndex();

    if(SelectedIndex == 0){  //개
      //범위가 맞지 않다면 MessageBox를 출력한다.
      if( min_sup <= 0f){
        MessageBox  err_box = new MessageBox(this,XMText.get("mnode.errorTitle"),true,XMText.get("mnode.inputRangeError"),
            XMText.get("mnode.needPositive"));
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        Dimension frameSize = err_box.getSize();
        if(frameSize.height > screenSize.height) frameSize.height = screenSize.height;
        if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
        err_box.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
        err_box.setVisible(true);
        return;
      }
    }else{
      //범위가 맞지 않다면 MessageBox를 출력한다.
      if( min_sup <= 0f || min_sup > 100f ){
        MessageBox  err_box = new MessageBox(this,XMText.get("mnode.errorTitle"),true,XMText.get("mnode.inputRangeError"),
            XMText.get("mnode.range100"));
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        Dimension frameSize = err_box.getSize();
        if(frameSize.height > screenSize.height) frameSize.height = screenSize.height;
        if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
        err_box.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
        err_box.setVisible(true);
        return;
      }
    }//end else
  }

  void jTextField3_actionPerformed(ActionEvent e){   //minimum confidence check
    String temp = jTextField3.getText();
    if(temp.length() > 0) min_conf = Float.parseFloat(temp);

    //범위가 맞지 않다면 MessageBox를 출력한다.
    if(min_conf <= 0f || min_conf > 100f){
      MessageBox  err_box = new MessageBox(this,XMText.get("mnode.errorTitle"),true,XMText.get("mnode.inputRangeError"),
            XMText.get("mnode.range100"));
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      Dimension frameSize = err_box.getSize();
      if (frameSize.height > screenSize.height) frameSize.height = screenSize.height;
      if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
      err_box.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
      err_box.setVisible(true);
      return;
    }
  }

  void jTextField1_actionPerformed(ActionEvent e){ //model name
    modelName = jTextField1.getText();
  }

  void jButton6_actionPerformed(ActionEvent e){ //transIDFld
    //transIDFld에 table에서 선택된 attribute name을 넣는다.
    int selectColumn = jTable1.getSelectedRow();
    if (selectColumn < 0) return;
    String columnName = (String)seqModel.getValueAt(selectColumn, 1);
    transIDFld = columnName;
    jTextField4.setText(columnName);
  }

  void jButton7_actionPerformed(ActionEvent e) {  //targetFld
    //targetFld에 table에서 선택된 attribute name을 넣는다.
    int selectColumn = jTable1.getSelectedRow();
    if (selectColumn < 0) return;
    String columnName = (String)seqModel.getValueAt(selectColumn, 1);
    targetFld = columnName;
    jTextField5.setText(columnName);
  }

  void jButton8_actionPerformed(ActionEvent e) {  //timeFld
    //timeFld에 table에서 선택된 attribute name을 넣는다.
    int selectColumn = jTable1.getSelectedRow();
    if (selectColumn < 0) return;
    String columnName = (String)seqModel.getValueAt(selectColumn, 1);
    String columnType = (String)seqModel.getValueAt(selectColumn, 2);

    timeFld = columnName;
    jTextField6.setText(columnName);
  }

  //"OK" Button
  void jButton1_actionPerformed(ActionEvent e){  //"OK" Button
    modelName = jTextField1.getText();
    String sup_temp = jTextField2.getText();  //min_sup
    min_sup_type = jComboBox1.getSelectedIndex(); //0 :개, 1: %
    String conf_temp = jTextField3.getText();     //min_conf
    try{
      if( sup_temp.length() > 0 ){
        min_sup = Float.parseFloat(sup_temp);
        if(!Float.isFinite(min_sup)) throw new NumberFormatException();
        if(min_sup_type == 1) min_sup = min_sup/100f;
      }
      if( conf_temp.length() > 0 ){
        min_conf = Float.parseFloat(conf_temp);
        min_conf = min_conf/100f; //%
      }
    }catch(NumberFormatException ex){
      showInputError(XMText.get("mnode.enterNumber"));
      return;
    }

    transIDFld = jTextField4.getText();
    targetFld = jTextField5.getText();
    timeFld = jTextField6.getText();

    //비어있는 필드가 있으면 에러메시지 출력
    if((modelName.length() == 0) || (sup_temp.length() == 0) || (conf_temp.length() == 0) || (transIDFld.length() == 0) || (targetFld.length() == 0) || (timeFld.length() == 0)){
      showInputError(XMText.get("mnode.emptyField"));
      return;
    }

    String parameterFile = modelName+"_seq_par";
    // 저장은 요청 하나입니다. 서버가 거절하면 노드는 그대로이고 창은 열려 있습니다(SPEC-20261225-rest-mnode-rules REQ-5).
    m_xmmsequence.m_sMNodeSequence.beginWrites();
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"PROJECT_NAME", projectName);
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"PROJECT_PATH", projectpath);
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"METAFILE_NAME", metaFile);
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"MODEL_NAME", modelName);
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"MIN_SUP_TYPE", int2Str(min_sup_type));
    if(min_sup_type == 0) m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"MIN_SUP",  int2Str((int)min_sup));
	else m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"MIN_SUP",  float2Str(min_sup));
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"NUMBER_OF_TRANS",  int2Str(transNumber));
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"MIN_CONF", float2Str(min_conf));
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"TRANSID_FLD", transIDFld);
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"TARGET_FLD", targetFld);
    m_xmmsequence.m_sMNodeSequence.setProfile(projectName, parameterFile,"TIME_FLD", timeFld);
    m_xmmsequence.m_sMNodeSequence.setSchema(projectName,modelName+"_seq_rule");
    try{
      m_xmmsequence.m_sMNodeSequence.commitWrites();
    }catch(xmminer.xmclient.rest.XmApiException ex){
      m_xmmsequence.m_sMNodeSequence.abortWrites();
      showServerFailure();
      return;
    }
    m_xmmsequence.setParameterName(parameterFile,true,modelName);
    m_xmmsequence.m_bEditOK = true;
    m_xmmsequence.ProjectPath = projectpath;


    //XMMNodeSequenceRule 클래스의 멤버변수에 값을 저장한다.
    m_xmmsequence.ProjectName = projectName;
    m_xmmsequence.MetaFileName = metaFile;
    m_xmmsequence.model = modelName;

    m_xmmsequence.transNumber = transNumber;
    min_sup = Float.parseFloat(sup_temp); //입력받은 그대로 저장하기위해..
    m_xmmsequence.min_sup = min_sup;
    min_conf = Float.parseFloat(conf_temp); //입력받은 그대로 저장하기위해..
    m_xmmsequence.min_conf = min_conf;
    m_xmmsequence.min_sup_type = min_sup_type;

    m_xmmsequence.transIDFld = transIDFld;
    m_xmmsequence.targetFld = targetFld;
    m_xmmsequence.timeFld = timeFld;

    this.dispose();
  }

  void jButton2_actionPerformed(ActionEvent e){
    this.dispose();
  }

  private boolean nullCheck(String i_str){
    boolean out_bool = false;
    if (i_str==null) out_bool = true;
    else{
      if(i_str.equals("")) out_bool = true;
    }
    return out_bool;
  }

  private boolean nullCheck(String[] i_str){
    if (i_str.length==0) return true;
    else return false;
  }

}