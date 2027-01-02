package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import java.awt.*;
import javax.swing.*;
import java.awt.event.*;
import java.util.Vector;
import javax.swing.table.TableModel;
//2000/10/13 이창호 수정
import java.lang.String;
import javax.swing.border.*;
import javax.swing.tree.*;

import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filextable.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.CsvLine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HeaderSelectPanel extends JPanel {
  private static final Logger logger = LoggerFactory.getLogger(HeaderSelectPanel.class);

  //ImageIcon previewIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/brws.gif");
  //ImageIcon searchIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/search.gif");

  JPanel jPanel6 = new JPanel();
  JPanel jPanel8 = new JPanel();
  JLabel jLabel2 = new JLabel();
  JRadioButton jRadioButton_header = new JRadioButton();
  JRadioButton jRadioButton_del = new JRadioButton();
  JLabel jLabel3 = new JLabel();
  JTextField jTextField_hdr = new JTextField();
  JButton jButton_hdrSearch = new JButton();
  GridBagLayout gridBagLayout2 = new GridBagLayout();
  JLabel jLabel5 = new JLabel();
  JLabel jLabel_fname = new JLabel();
  JScrollPane jScrollPane_list = new JScrollPane();
  JList jList_src = new JList();
  JPanel jPanel9 = new JPanel();
  CardLayout cardLayout1 = new CardLayout();
  JButton jButton_preview = new JButton();
  JScrollPane jScrollPane_table = new JScrollPane();
  JTable jTable_src = new JTable();
  JPanel jPanel1 = new JPanel();
  JPanel jPanel2 = new JPanel();
  GridBagLayout gridBagLayout1 = new GridBagLayout();
  GridBagLayout gridBagLayout3 = new GridBagLayout();
  GridBagLayout gridBagLayout4 = new GridBagLayout();
  GridBagLayout gridBagLayout5 = new GridBagLayout();
  JRadioButton jRadioButton_comma = new JRadioButton();
  JRadioButton jRadioButton_space = new JRadioButton();
  JRadioButton jRadioButton_semi = new JRadioButton();
  JRadioButton jRadioButton_etc = new JRadioButton();
  JTextField jTextField_etcdel = new JTextField();
  JLabel jLabel1 = new JLabel();

  ButtonGroup group = new ButtonGroup();
  ButtonGroup delGroup = new ButtonGroup();

  CorbaAgent agent = null;
  XMXNodeFileInfo info = null;
  public String delimiter = null;
  public boolean hdrfileExist = false;
  public boolean delimiterSelect = false;
  ModifyPanel upperPanel = null;
  // 지금 미리보기 표를 만든 설정입니다. 표의 행을 원본 줄 번호로 바꿀 때 씁니다.
  private String tableDelimiter = "";
  private int tableColumns = 0;
  private int tableIgnore = -1;
  // 오류를 알리는 곳입니다. 테스트가 대화상자 없이 바꿉니다.
  java.util.function.Consumer<String> errors = msg -> CXMDialog.errorDialog(this, msg);

  Point location = null;
  JButton jButton_setCName = new JButton();
  JButton jButton_setComment = new JButton();
  Border border1;
  JLabel jLabel4 = new JLabel();
  JLabel jLabel6 = new JLabel();
  JTextField jTextField_nameline = new JTextField();
  JLabel jLabel7 = new JLabel();
  JTextField jTextField_comline = new JTextField();
  JLabel jLabel8 = new JLabel();
  JLabel jLabel9 = new JLabel();
  JLabel jLabel10 = new JLabel();

  public HeaderSelectPanel(CorbaAgent a, Point loc, ModifyPanel panel) {
    try  {
      agent = a;
      info = panel.info;
      upperPanel = panel;
      location = loc;
      jbInit();
    fillContents();
    }
    catch(Exception ex) {
      logger.error("HeaderSelectPanel initialization failed", ex);
    }
  }

  private void jbInit() throws Exception {
    border1 = BorderFactory.createBevelBorder(BevelBorder.RAISED,Color.white,Color.white,new Color(134, 134, 134),new Color(93, 93, 93));
    this.setBorder(BorderFactory.createEtchedBorder());
    this.setMinimumSize(new Dimension(540, 400));
    this.setPreferredSize(new Dimension(640, 420));
    this.setLayout(gridBagLayout1);
    jPanel6.setPreferredSize(new Dimension(520, 140));
    jPanel6.setLayout(gridBagLayout5);
    jPanel8.setPreferredSize(new Dimension(520, 180));
    jPanel8.setLayout(gridBagLayout2);
    jLabel2.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel2.setPreferredSize(new Dimension(294, 30));
    jLabel2.setText(XMText.get("file.head.guide"));
    jRadioButton_header.setPreferredSize(new Dimension(120, 22));
    jRadioButton_header.setText(XMText.get("file.head.hasHeader"));
    jRadioButton_header.setFont(new java.awt.Font("Dialog", 0, 12));
    // 마우스·키보드·doClick 어느 방식으로 골라도 선택 플래그를 바꾸도록 ActionListener를 씁니다.
    // mouseClicked는 누른 채 움직이면 오지 않아 WSLg에서 자주 빠졌습니다(SPEC-20261223-file-data-encoding REQ-10, D-7).
    jRadioButton_header.addActionListener(new java.awt.event.ActionListener()
    {

      public void actionPerformed(ActionEvent e)
      {
        jRadioButton_header_actionPerformed(e);
      }
    });
    jRadioButton_del.setPreferredSize(new Dimension(120, 22));
    jRadioButton_del.setMaximumSize(new Dimension(120, 26));
    jRadioButton_del.setText(XMText.get("file.head.useDelimiter"));
    jRadioButton_del.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadioButton_del.addActionListener(new java.awt.event.ActionListener()
    {

      public void actionPerformed(ActionEvent e)
      {
        jRadioButton_del_actionPerformed(e);
      }
    });
    jLabel3.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel3.setText(XMText.get("file.head.headerName"));
    jTextField_hdr.setBorder(BorderFactory.createLoweredBevelBorder());
    jTextField_hdr.setMinimumSize(new Dimension(160, 25));
    jTextField_hdr.setPreferredSize(new Dimension(160, 22));
    jButton_hdrSearch.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_hdrSearch.setBorder(BorderFactory.createEtchedBorder());
    jButton_hdrSearch.setPreferredSize(new Dimension(90, 22));
    jButton_hdrSearch.setText(XMText.get("file.head.browse"));
    //jButton_hdrSearch.setIcon(searchIcon);
    jButton_hdrSearch.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_hdrSearch_actionPerformed(e);
      }
    });
    jLabel_fname.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel_fname.setMinimumSize(new Dimension(30, 22));
    jLabel_fname.setPreferredSize(new Dimension(60, 22));
    jScrollPane_list.setPreferredSize(new Dimension(510, 120));
    jPanel9.setLayout(cardLayout1);
    jButton_preview.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_preview.setBorder(BorderFactory.createEtchedBorder());
    jButton_preview.setMaximumSize(new Dimension(90, 22));
    jButton_preview.setMinimumSize(new Dimension(83, 22));
    jButton_preview.setPreferredSize(new Dimension(120, 22));
    jButton_preview.setText(XMText.get("file.preview"));
    //jButton_preview.setIcon(previewIcon);
    jButton_preview.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_preview_actionPerformed(e);
      }
    });
    jPanel9.setPreferredSize(new Dimension(510, 150));
    jPanel1.setLayout(gridBagLayout3);
    jPanel1.setBorder(BorderFactory.createEtchedBorder());
    jPanel2.setLayout(gridBagLayout4);
    jPanel2.setBorder(BorderFactory.createEtchedBorder());
    jRadioButton_comma.setText(XMText.get("file.delim.comma"));
    jRadioButton_comma.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadioButton_space.setText(XMText.get("file.delim.space"));
    jRadioButton_space.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadioButton_semi.setText(XMText.get("file.delim.semicolon"));
    jRadioButton_semi.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadioButton_etc.setText(XMText.get("file.delim.other"));
    jRadioButton_etc.setFont(new java.awt.Font("Dialog", 0, 12));
    jTextField_etcdel.setMinimumSize(new Dimension(30, 22));
    jTextField_etcdel.setPreferredSize(new Dimension(40, 22));
    jLabel1.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel1.setText(XMText.get("file.head.delimiterKind"));
    jButton_setCName.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_setCName.setBorder(BorderFactory.createEtchedBorder());
    jButton_setCName.setPreferredSize(new Dimension(40, 22));
    jButton_setCName.setText(XMText.get("file.head.set"));
    jButton_setCName.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_setCName_actionPerformed(e);
      }
    });
    jButton_setComment.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_setComment.setBorder(BorderFactory.createEtchedBorder());
    jButton_setComment.setPreferredSize(new Dimension(120, 22));
    jButton_setComment.setText(XMText.get("file.head.set"));
    jButton_setComment.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_setComment_actionPerformed(e);
      }
    });
    jLabel4.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel4.setText(XMText.get("file.head.pickLine"));
    jLabel6.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel6.setText(XMText.get("file.head.nameData"));
    jLabel7.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel7.setText(XMText.get("file.head.commentData"));
    jTextField_comline.setMinimumSize(new Dimension(30, 22));
    jTextField_comline.setPreferredSize(new Dimension(30, 22));
    jTextField_nameline.setMinimumSize(new Dimension(30, 22));
    jTextField_nameline.setPreferredSize(new Dimension(30, 22));
    jLabel8.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel8.setText(XMText.get("file.head.pickLine"));
    jLabel9.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel9.setText(XMText.get("file.head.result"));
    jLabel10.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel10.setText(XMText.get("file.head.source"));
    jLabel5.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel5.setMinimumSize(new Dimension(100, 2));
    jLabel5.setPreferredSize(new Dimension(100, 2));
    this.add(jPanel6, new GridBagConstraints(0, 0, 1, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 10, 10, 10), 0, 0));
    jPanel6.add(jLabel2, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 10, 0, 0), 272, 30));
    jPanel6.add(jPanel1, new GridBagConstraints(0, 1, 1, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jPanel1.add(jLabel3, new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(10, 10, 10, 0), 0, 0));
    jPanel6.add(jPanel2, new GridBagConstraints(0, 2, 1, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(10, 0, 0, 0), 0, 0));
    jPanel1.add(jButton_hdrSearch, new GridBagConstraints(3, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(10, 10, 10, 10), 0, 0));
    jPanel1.add(jRadioButton_header, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(10, 10, 10, 0), 0, 0));
    jPanel1.add(jTextField_hdr, new GridBagConstraints(2, 0, 1, 1, 0.5, 0.0
            ,GridBagConstraints.EAST, GridBagConstraints.HORIZONTAL, new Insets(10, 0, 10, 0), 0, 0));
    jPanel2.add(jRadioButton_etc, new GridBagConstraints(5, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(10, 20, 10, 0), 0, 0));
    jPanel2.add(jTextField_etcdel, new GridBagConstraints(6, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(10, 5, 10, 10), 0, 0));
    jPanel2.add(jLabel1, new GridBagConstraints(1, 0, 1, 1, 0.2, 0.0
            ,GridBagConstraints.EAST, GridBagConstraints.NONE, new Insets(10, 15, 10, 10), 0, 0));
    jPanel2.add(jRadioButton_del, new GridBagConstraints(0, 0, 1, 1, 0.2, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(10, 10, 10, 0), 0, 0));
    jPanel2.add(jRadioButton_comma, new GridBagConstraints(2, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(10, 10, 10, 0), 0, 0));
    jPanel2.add(jRadioButton_space, new GridBagConstraints(3, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(10, 20, 10, 0), 0, 0));
    jPanel2.add(jRadioButton_semi, new GridBagConstraints(4, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(10, 20, 10, 0), 0, 0));
    this.add(jPanel8, new GridBagConstraints(0, 1, 1, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(10, 10, 10, 10), 0, 0));
    jPanel8.add(jLabel5, new GridBagConstraints(1, 0, 1, 1, 1.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel8.add(jPanel9, new GridBagConstraints(0, 2, 9, 1, 1.0, 1.0
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jPanel9.add(jScrollPane_list, "jScrollPane1");
    jScrollPane_list.getViewport().add(jList_src, null);
    jPanel9.add(jScrollPane_table, "jScrollPane2");
    jScrollPane_table.getViewport().add(jTable_src, null);
    jPanel8.add(jButton_preview, new GridBagConstraints(8, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.EAST, GridBagConstraints.NONE, new Insets(0, 0, 10, 0), 0, 0));
    jPanel8.add(jButton_setCName, new GridBagConstraints(4, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 10, 15), 0, 0));
    jPanel8.add(jButton_setComment, new GridBagConstraints(7, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 10, 15), 0, 0));
    jPanel8.add(jLabel4, new GridBagConstraints(2, 0, 3, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 5, 0), 0, 0));
    jPanel8.add(jLabel6, new GridBagConstraints(2, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 5, 10, 0), 0, 0));
    jPanel8.add(jTextField_nameline, new GridBagConstraints(3, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 5, 10, 5), 0, 0));
    jPanel8.add(jLabel7, new GridBagConstraints(5, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 5, 10, 0), 0, 0));
    jPanel8.add(jTextField_comline, new GridBagConstraints(6, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 5, 10, 5), 0, 0));
    jPanel8.add(jLabel8, new GridBagConstraints(5, 0, 3, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 5, 0), 0, 0));
    jPanel8.add(jLabel9, new GridBagConstraints(8, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel8.add(jLabel10, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 5), 0, 0));
    jPanel8.add(jLabel_fname, new GridBagConstraints(0, 1, 1, 1, 0.0, 0.0
            ,GridBagConstraints.SOUTHEAST, GridBagConstraints.HORIZONTAL, new Insets(0, 5, 10, 5), 0, 0));
    jTable_src.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

    group.add(jRadioButton_header);
    group.add(jRadioButton_del);
    delGroup.add(this.jRadioButton_comma);
    delGroup.add(this.jRadioButton_space);
    delGroup.add(this.jRadioButton_semi);
    delGroup.add(this.jRadioButton_etc);

//    setHeaderSelected(true);

//2000/10/13 이창호 수정
//    cardLayout1.addLayoutComponent("LIST", jScrollPane_list);
//    cardLayout1.addLayoutComponent("TABLE", jScrollPane_table);
    cardLayout1.addLayoutComponent(jScrollPane_list, (Object)(new String("LIST")));
    cardLayout1.addLayoutComponent(jScrollPane_table, (Object)(new String("TABLE")));
    cardLayout1.show(jPanel9,"LIST");

    this.setHeaderInputEnabled(false);
    this.setDelimiterInputEnabled(false);
  }

  public void fillContents()
  {
      try {
        String[] lines = agent.getInterface().getLines(info.srcdata, 10);
        jList_src.setListData(lines);
        this.jLabel_fname.setText(info.srcdata.filename);
      } catch (Exception e) {
          CXMDialog.errorDialog(this, e.getLocalizedMessage());
      }
      // 다시 열면 지난 방식이 선택돼 있어 그대로 확인할 수 있습니다(SPEC-20261230-file-extractor-fixes REQ-7).
      if (!info.hdrdata.filename.equals("")) {
          setHeaderSelected(true);
          this.jTextField_hdr.setText(info.hdrdata.filename);
      } else if (!info.delimiter.equals("")) {
          setHeaderSelected(false);
          prnDelimiter(info.delimiter);
      }
      showLinePointers();
  }

  private void prnDelimiter(String del)
  {
      if (del.equals(","))  this.jRadioButton_comma.setSelected(true);
      else if (del.equals(" ")) this.jRadioButton_space.setSelected(true);
      else if (del.equals(";")) this.jRadioButton_semi.setSelected(true);
      else {
                this.jRadioButton_etc.setSelected(true);
                this.jTextField_etcdel.setText(del);
      }
  }// end of prnDelimiter

  void setHeaderSelected(boolean b)
  {
      hdrfileExist = b;
      if (b) delimiterSelect = false;
      else delimiterSelect = true;
      jRadioButton_header.setSelected(b);
      setHeaderInputEnabled(b);
      setDelimiterInputEnabled(!b);
      jRadioButton_del.setSelected(!b);
  }

  void setHeaderInputEnabled(boolean b)
  {
      jTextField_hdr.setEnabled(b);
      // 파일은 찾기 단추로만 고릅니다. 직접 입력한 이름은 쓰이지 않습니다.
      jTextField_hdr.setEditable(false);
      jButton_hdrSearch.setEnabled(b);
  }

  void setDelimiterInputEnabled(boolean b)
  {
      this.jRadioButton_comma.setEnabled(b);
      this.jRadioButton_space.setEnabled(b);
      this.jRadioButton_semi.setEnabled(b);
      this.jRadioButton_etc.setEnabled(b);
  }

  void jButton_hdrSearch_actionPerformed(ActionEvent e)
  {
      Point newLoc = new Point((int)location.getX()+50, (int)location.getY()+50);
      FilePath file = upperPanel.createFileSelectDialog(info.hdrdata, newLoc);
      if (file != null) {
      		info.hdrdata = file;
          logger.debug("selected file : {}", info.hdrdata.filename);
          jTextField_hdr.setText(info.hdrdata.filename);
      }
  }
  public FilePath getHeaderFile() { return info.hdrdata; }
  public String getColumnDelimiter()
  {
      if (this.jRadioButton_comma.isSelected()) {
          return ",";
      } else if (this.jRadioButton_space.isSelected()) {
          return " ";
      } else if (this.jRadioButton_semi.isSelected()) {
          return ";";
      } else if (this.jRadioButton_etc.isSelected()) {
          return this.jTextField_etcdel.getText();
      } else {
          return "";
      }
  }

  void jButton_preview_actionPerformed(ActionEvent e)
  {
      logger.debug("preview button is pressed");

      if (jRadioButton_header.isSelected()) {
          if ( (info.hdrdata.path != null) && !(jTextField_hdr.getText().equals("")) )  {
              if (agent.parcing(info.hdrdata)) tableRepaint();
              else errors.accept(XMText.get("file.headerReadFailed"));
          } else CXMDialog.errorDialog(this, XMText.get("file.head.chooseHeader"));
      } else  {                                  //if (jRadioButton_del.isSelected())
          delimiter = getColumnDelimiter();
          if (delimiter.equals(""))  CXMDialog.errorDialog(this, XMText.get("file.head.enterDelimiter"));
          else {
              if (agent.parcing(delimiter, info.columnNameLinePointer, info.ignoreLinePointer)) tableRepaint();
              else errors.accept(XMText.get("file.splitFailed"));
          }
      }
  }// end of jButton_preview_actionPerformed

  public void tableRepaint()
  {
      logger.debug("tableRepaint is called");

      try {
          // 서버에서 데이틀 가져와서 테일블에 보여준다.
          // 커멘트·컬럼명 줄은 서버가 건너뜁니다(SPEC-20261230-file-extractor-fixes REQ-9).
          String[][] sampleData = dataRows(agent.getInterface().getRows(info.srcdata, 10));
          MyTableModel model = new MyTableModel(sampleData, makeColumnNameList(info.numberOfColumns));
          jTable_src.setModel((TableModel)model);
          tableDelimiter = info.delimiter;
          tableColumns = info.numberOfColumns;
          tableIgnore = info.ignoreLinePointer;
          showLinePointers();
          cardLayout1.show(jPanel9, "TABLE");
      } catch (Exception e) {
          logger.error("tableRepaint failed", e);
          errors.accept(e.getLocalizedMessage());
      }
	}// end of tableRepaint

  String[] makeColumnNameList(int numOfCols)
  {
        String line[] = new String[numOfCols];
        for (int i=0; i<numOfCols; i++) {
            boolean named = info.columnInfo != null && i < info.columnInfo.length && !info.columnInfo[i].name.isEmpty();
            line[i] = named ? info.columnInfo[i].name : "CName_" + i;
        }
        return line;
  }

  // getRows는 모자란 행을 빈 문자열로 채우므로 끝의 빈 행을 뺍니다. 데이터 끝의 값이 모두 빈 행도 함께 빠집니다.
  private static String[][] dataRows(String[][] rows)
  {
      int count = rows.length;
      while (count > 0 && java.util.Arrays.stream(rows[count-1]).allMatch(String::isEmpty)) count--;
      return java.util.Arrays.copyOf(rows, count);
  }

  // 미리보기 표의 row번째 행이 원본의 몇 번째 줄(0부터)인지 셉니다. 표는 ignore 다음 줄부터 열 수가 맞는 줄만
  // 보여주므로 같은 규칙으로 셉니다. 없으면 -1입니다.
  static int originalLine(String[] lines, String delimiter, int columns, int ignore, int row)
  {
      int found = 0;
      for (int i = ignore+1; i < lines.length; i++) {
          if (CsvLine.split(lines[i], delimiter).length == columns && found++ == row) return i;
      }
      return -1;
  }

  // 표 또는 목록에서 고른 줄의 원본 줄 번호입니다. 표에서 여러 줄을 고르면 마지막 줄입니다. 고른 줄이 없으면 -1입니다.
  private int selectedLine()
  {
      int[] rows = jTable_src.getSelectedRows();
      if (rows.length == 0) {
          int[] index = jList_src.getSelectedIndices();
          return index.length == 0 ? -1 : index[index.length-1];
      }
      try {
          // 서버가 한 번에 주는 줄은 10000줄까지입니다.
          String[] lines = agent.getInterface().getLines(info.srcdata, 10000);
          return originalLine(lines, tableDelimiter, tableColumns, tableIgnore, rows[rows.length-1]);
      } catch (Exception e) {
          errors.accept(e.getLocalizedMessage());
          return -1;
      }
  }

  private void showLinePointers()
  {
      jTextField_nameline.setText(info.columnNameLinePointer < 0 ? ""
              : Integer.toString(info.columnNameLinePointer+1));
      jTextField_comline.setText(info.ignoreLinePointer < 0 ? ""
              : "1 - " + Integer.toString(info.ignoreLinePointer+1));
  }

  void jRadioButton_del_actionPerformed(ActionEvent e)
  {
       setHeaderSelected(false);
  }

  void jRadioButton_header_actionPerformed(ActionEvent e)
  {
       setHeaderSelected(true);
  }

  void jButton_setCName_actionPerformed(ActionEvent e) {
      int line = selectedLine();
      if (line < 0) return;
      info.columnNameLinePointer = line;
      info.ignoreLinePointer = Math.max(info.ignoreLinePointer, line);
      showLinePointers();
  }

  void jButton_setComment_actionPerformed(ActionEvent e) {
      int line = selectedLine();
      // 고른 줄이 없으면 값과 표시 칸을 그대로 둡니다(SPEC-20261223-file-data-encoding REQ-8).
      if (line < 0) return;
      info.ignoreLinePointer = Math.max(line, info.columnNameLinePointer);
      showLinePointers();
  }

}// end of HeaderSelectPanel CLASS
