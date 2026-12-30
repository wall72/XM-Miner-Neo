package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Vector;
import java.awt.*;
import java.io.*;
import javax.swing.*;
import java.awt.event.*;
import javax.swing.table.TableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.event.TableModelEvent;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableCellEditor;
import javax.swing.table.JTableHeader;
import javax.swing.border.*;
import xmminer.xmclient.ProjectStreams;
import xmminer.xmclient.XMText;

import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filextable.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;

public class HeaderSetPanel extends JPanel {

 // ImageIcon brwsIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/brws.gif");
 // ImageIcon undoIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/roll.gif");
 // ImageIcon allIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/about.gif");
 // ImageIcon saveIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/save.gif");

  BorderLayout borderLayout1 = new BorderLayout();
  JPanel jPanel5 = new JPanel();
  JPanel jPanel7 = new JPanel();
  JPanel jPanel9 = new JPanel();
  JLabel jLabel3 = new JLabel();
  JLabel jLabel4 = new JLabel();
  JButton jButton_ref = new JButton();
  GridBagLayout gridBagLayout2 = new GridBagLayout();
  GridBagLayout gridBagLayout3 = new GridBagLayout();
  JScrollPane jScrollPane2 = new JScrollPane();
  JPanel jPanel6 = new JPanel();
  JLabel jLabel5 = new JLabel();
  JTable jTable_cInfo = new JTable();
  JButton jButton_all = new JButton();
  GridBagLayout gridBagLayout4 = new GridBagLayout();
  JButton jButton_undo = new JButton();
  JPanel jPanel1 = new JPanel();
  JPanel jPanel2 = new JPanel();
  GridBagLayout gridBagLayout1 = new GridBagLayout();
  JLabel jLabel1 = new JLabel();
  JScrollPane jScrollPane1 = new JScrollPane();
  JList jList1 = new JList();
  GridBagLayout gridBagLayout5 = new GridBagLayout();
  JLabel jLabel2 = new JLabel();
  String[] typeList = {"INTEGER", "FLOAT", "ENUMERATION", "STRING", "DATE" };
  JComboBox jComboBox_type = new JComboBox(typeList);
  JLabel jLabel6 = new JLabel();
  JButton jButton_reflect = new JButton();
  GridBagLayout gridBagLayout6 = new GridBagLayout();
  JScrollPane jScrollPane4 = new JScrollPane();
  JTable jTable_data = new JTable();
  GridBagLayout gridBagLayout7 = new GridBagLayout();
  JRadioButton jRadioButton_notuse = new JRadioButton();
  JRadioButton jRadioButton_use = new JRadioButton();
  JLabel jLabel7 = new JLabel();
  JButton jButton_delete = new JButton();
  JScrollPane jScrollPane3 = new JScrollPane();
  JButton jButton_add = new JButton();
  JTextArea jTextArea1 = new JTextArea();

  int selectedIndex = 0;
  CorbaAgent agent = null;
  public XMXNodeFileInfo info = null;
  int selectedRowCount = -1;
  int selectedRowIndices[] = null;
  private Vector[] rowEnums = null;
  // 창을 연 시점의 설정입니다. 이 배열들은 고치지 않고 새 배열로 바꾸기만 합니다.
  private ColumnInfoType[] openedColumns = null;
  private EnumerationType[] openedEnums = null;
  private String openedPattern = null;
  JLabel jLabel8 = new JLabel();
  JRadioButton jRadio_dSelect = new JRadioButton();
  JComboBox jComboBox_dPattern = new JComboBox();
  JRadioButton jRadio_dEdit = new JRadioButton();
  JTextField jTextField_dPattern = new JTextField();
  JLabel jLabel9 = new JLabel();
  // 앱 홈의 사용자 폴더에 둡니다(SPEC-20261223-client-ui-english-dialogs REQ-6, D-5).
  String tmpfilename = ModifyPanel.tempFilePath("xnodefilehsp.tmp");
  Border border1;

  public HeaderSetPanel(CorbaAgent a, XMXNodeFileInfo i) {
    try  {
      agent = a;
      info = i;
      save(tmpfilename);
      openedColumns = i.columnInfo;
      openedEnums = i.enumList;
      openedPattern = i.datePattern;
      rowEnums = enumsByRow(i.columnInfo, i.enumList);
      jbInit();
    	fillContents();
    } catch(Exception ex) {
      ex.printStackTrace();
    }
  }

  private void jbInit() throws Exception {

    String[] patterns = agent.bxnodefile.getAvailablePatterns();
    this.jComboBox_dPattern = new JComboBox(patterns);
    border1 = BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(Color.white,new Color(148, 145, 140)),BorderFactory.createEmptyBorder(5,5,5,5));
    this.setBorder(border1);
    this.setMinimumSize(new Dimension(600, 480));
    this.setPreferredSize(new Dimension(600, 480));
    this.setLayout(borderLayout1);
    jPanel5.setMinimumSize(new Dimension(540, 380));
    jPanel5.setPreferredSize(new Dimension(640, 400));
    jPanel5.setLayout(gridBagLayout3);
    jPanel7.setPreferredSize(new Dimension(520, 25));
    jPanel7.setLayout(gridBagLayout7);
    jPanel9.setPreferredSize(new Dimension(200, 230));
    jPanel9.setLayout(gridBagLayout4);
    jLabel3.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel3.setText(XMText.get("file.set.hint"));
    jLabel4.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel4.setPreferredSize(new Dimension(60, 18));
    jLabel4.setText(XMText.get("file.set.columns"));
    jButton_ref.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_ref.setBorder(BorderFactory.createEtchedBorder());
    jButton_ref.setPreferredSize(new Dimension(113, 20));
    jButton_ref.setText(XMText.get("file.set.reference"));
   // jButton_ref.setIcon(brwsIcon);
    jButton_ref.addActionListener(new java.awt.event.ActionListener()
    {

      public void actionPerformed(ActionEvent e)
      {
        jButton_ref_actionPerformed(e);
      }
    });
    jLabel5.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel5.setText(XMText.get("file.set.sample"));
    jPanel6.setLayout(gridBagLayout6);
    jPanel6.setPreferredSize(new Dimension(650, 180));

    jTable_cInfo.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    jTable_cInfo.addMouseListener(new java.awt.event.MouseAdapter()
    {

      public void mouseClicked(MouseEvent e)
      {
        jTable_cInfo_mouseClicked(e);
      }
    });
    // 방향키처럼 마우스를 쓰지 않는 선택 변경도 수정 영역에 옮깁니다
    // (SPEC-20261230-column-info-chart-fixes REQ-5).
    jTable_cInfo.getSelectionModel().addListSelectionListener(e -> showSelectedRows());

    jPanel1.setPreferredSize(new Dimension(200, 230));
    jPanel1.setLayout(gridBagLayout5);
    jPanel2.setPreferredSize(new Dimension(200, 230));
    jPanel2.setLayout(gridBagLayout1);
    jButton_all.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel1.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel1.setText(XMText.get("file.set.enumList"));
    jScrollPane1.setPreferredSize(new Dimension(180, 220));
    jLabel2.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel2.setText(XMText.get("file.set.typeEdit"));
    jLabel6.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel6.setText(" " + XMText.get("file.set.useEdit"));
    jButton_reflect.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_reflect.setBorder(BorderFactory.createEtchedBorder());
    jButton_reflect.setMaximumSize(new Dimension(60, 22));
    jButton_reflect.setMinimumSize(new Dimension(60, 22));
    jButton_reflect.setPreferredSize(new Dimension(60, 22));
    jButton_reflect.setText(XMText.get("file.set.apply"));
    //jButton_reflect.setIcon(saveIcon);
    jButton_reflect.addActionListener(new java.awt.event.ActionListener()
    {

      public void actionPerformed(ActionEvent e)
      {
        jButton_reflect_actionPerformed(e);
      }
    });
    jScrollPane4.setPreferredSize(new Dimension(650, 110));
//    jTable_data.setMaximumSize(new Dimension(600, 150));
//    jTable_data.setMinimumSize(new Dimension(500, 80));
//    jTable_data.setPreferredSize(new Dimension(550, 110));
    jTable_data.setColumnSelectionAllowed(true);
    jTable_data.setRowSelectionAllowed(false);
    jComboBox_type.setFont(new java.awt.Font("Dialog", 0, 12));
    jComboBox_type.setMinimumSize(new Dimension(110, 22));
    jComboBox_type.setPreferredSize(new Dimension(180, 22));
    jComboBox_type.addItemListener(new java.awt.event.ItemListener()
    {

      public void itemStateChanged(ItemEvent e)
      {
        jComboBox_type_itemStateChanged(e);
      }
    });

    jRadioButton_notuse.setPreferredSize(new Dimension(73, 22));
    jRadioButton_notuse.setMinimumSize(new Dimension(73, 22));
    jRadioButton_notuse.setText(XMText.get("file.set.notUse"));
    jRadioButton_notuse.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadioButton_notuse.addItemListener(new java.awt.event.ItemListener()
    {

      public void itemStateChanged(ItemEvent e)
      {
        jRadioButton_notuse_itemStateChanged(e);
      }
    });
    jRadioButton_use.setPreferredSize(new Dimension(49, 22));
    jRadioButton_use.setMinimumSize(new Dimension(49, 22));
    jRadioButton_use.setText(XMText.get("file.set.use"));
    jRadioButton_use.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadioButton_use.addItemListener(new java.awt.event.ItemListener()
    {

      public void itemStateChanged(ItemEvent e)
      {
        jRadioButton_use_itemStateChanged(e);
      }
    });
    jLabel7.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel7.setText(XMText.get("file.set.enumEdit"));
    jButton_delete.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_delete.setBorder(BorderFactory.createEtchedBorder());
    jButton_delete.setMaximumSize(new Dimension(180, 22));
    jButton_delete.setMinimumSize(new Dimension(120, 22));
    jButton_delete.setPreferredSize(new Dimension(180, 22));
    jButton_delete.setText(XMText.get("file.set.deleteType"));
    jButton_delete.addActionListener(new java.awt.event.ActionListener()
    {

      public void actionPerformed(ActionEvent e)
      {
        jButton_delete_actionPerformed(e);
      }
    });
    jButton_add.setFont(new java.awt.Font("Dialog", 0, 12));
    jButton_add.setBorder(BorderFactory.createEtchedBorder());
    jButton_add.setMaximumSize(new Dimension(180, 22));
    jButton_add.setMinimumSize(new Dimension(97, 22));
    jButton_add.setPreferredSize(new Dimension(180, 22));
    jButton_add.setText(XMText.get("file.set.add"));
    jButton_add.addActionListener(new java.awt.event.ActionListener()
    {

      public void actionPerformed(ActionEvent e)
      {
        jButton_add_actionPerformed(e);
      }
    });
    jScrollPane3.setPreferredSize(new Dimension(180, 100));
    jTextArea1.setLineWrap(true);
    jTextArea1.setWrapStyleWord(true);
    jLabel8.setFont(new java.awt.Font("Dialog", 0, 12));
    jLabel8.setText(XMText.get("file.set.dateType"));
    jRadio_dSelect.setText(XMText.get("file.set.recommended"));
    jRadio_dSelect.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadio_dSelect.addItemListener(new java.awt.event.ItemListener() {

      public void itemStateChanged(ItemEvent e) {
        jRadio_dSelect_itemStateChanged(e);
      }
    });
    jRadio_dEdit.setText(XMText.get("file.set.custom"));
    jRadio_dEdit.setFont(new java.awt.Font("Dialog", 0, 12));
    jRadio_dEdit.addItemListener(new java.awt.event.ItemListener() {

      public void itemStateChanged(ItemEvent e) {
        jRadio_dEdit_itemStateChanged(e);
      }
    });
    jTextField_dPattern.setPreferredSize(new Dimension(100, 22));
    jComboBox_dPattern.addItemListener(new java.awt.event.ItemListener() {

      public void itemStateChanged(ItemEvent e) {
        jComboBox_dPattern_itemStateChanged(e);
      }
    });
    jButton_undo.setFont(new java.awt.Font("Dialog", 0, 12));
    jComboBox_dPattern.setFont(new java.awt.Font("Dialog", 0, 12));
    jScrollPane2.getViewport().add(jTable_cInfo, null);
    jScrollPane2.setAutoscrolls(true);
    jScrollPane2.setPreferredSize(new Dimension(200, 220));

    jButton_all.setBorder(BorderFactory.createEtchedBorder());
    jButton_all.setMaximumSize(new Dimension(60, 22));
    jButton_all.setMinimumSize(new Dimension(60, 22));
    jButton_all.setPreferredSize(new Dimension(60, 22));
    jButton_all.setText(XMText.get("file.set.selectAll"));
    //jButton_all.setIcon(allIcon);
    jButton_all.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_all_actionPerformed(e);
      }
    });
    jButton_undo.setBorder(BorderFactory.createEtchedBorder());
    jButton_undo.setMaximumSize(new Dimension(60, 22));
    jButton_undo.setMinimumSize(new Dimension(60, 22));
    jButton_undo.setPreferredSize(new Dimension(60, 22));
    jButton_undo.setText(XMText.get("file.set.undo"));
    //jButton_undo.setIcon(undoIcon);
    jButton_undo.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_undo_actionPerformed(e);
      }
    });
    this.add(jPanel5, BorderLayout.CENTER);
    jPanel5.add(jPanel7, new GridBagConstraints(0, 0, 3, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 10, 0), 0, 0));
    jPanel7.add(jLabel3, new GridBagConstraints(0, 0, 1, 1, 1.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel7.add(jButton_ref, new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel5.add(jPanel9, new GridBagConstraints(0, 1, 1, 1, 0.4, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jPanel9.add(jScrollPane2, new GridBagConstraints(0, 1, 4, 1, 1.0, 1.0
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(10, 0, 0, 0), 0, 0));
    jPanel9.add(jButton_reflect, new GridBagConstraints(3, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel9.add(jLabel4, new GridBagConstraints(0, 0, 1, 1, 0.3, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.HORIZONTAL, new Insets(0, 5, 0, 0), 0, 0));
    jPanel9.add(jButton_all, new GridBagConstraints(1, 0, 1, 1, 0.4, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 5, 0, 0), 0, 0));
    jPanel9.add(jButton_undo, new GridBagConstraints(2, 0, 1, 1, 0.4, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 5, 0, 0), 0, 0));
    jPanel5.add(jPanel6, new GridBagConstraints(0, 2, 3, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(10, 0, 0, 0), 0, 0));
    jPanel6.add(jLabel5, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 511, 0));
    jPanel6.add(jScrollPane4, new GridBagConstraints(0, 1, 1, 1, 1.0, 1.0
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jScrollPane4.getViewport().add(jTable_data, null);
    jPanel5.add(jPanel1, new GridBagConstraints(1, 1, 1, 1, 0.3, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 10, 0, 0), 0, 0));
    jPanel1.add(jLabel2, new GridBagConstraints(0, 0, 3, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel1.add(jComboBox_type, new GridBagConstraints(0, 1, 2, 1, 0.3, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 10, 0), 0, 0));
    jPanel1.add(jLabel6, new GridBagConstraints(0, 2, 2, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel1.add(jRadioButton_notuse, new GridBagConstraints(1, 3, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel1.add(jRadioButton_use, new GridBagConstraints(0, 3, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel1.add(jLabel8, new GridBagConstraints(0, 5, 2, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel1.add(jRadio_dSelect, new GridBagConstraints(0, 6, 2, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(5, 0, 5, 0), 0, 0));
    jPanel1.add(jComboBox_dPattern, new GridBagConstraints(0, 7, 2, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));
    jPanel1.add(jRadio_dEdit, new GridBagConstraints(0, 8, 2, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(5, 0, 5, 0), 0, 0));
    jPanel1.add(jTextField_dPattern, new GridBagConstraints(0, 9, 2, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));
    jPanel1.add(jLabel9, new GridBagConstraints(0, 4, 2, 1, 0.0, 1.0
            ,GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel5.add(jPanel2, new GridBagConstraints(2, 1, 1, 1, 0.3, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 10, 0, 0), 0, 0));
    jPanel2.add(jLabel1, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 5, 0), 0, 0));
    jPanel2.add(jScrollPane1, new GridBagConstraints(0, 1, 1, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jPanel2.add(jLabel7, new GridBagConstraints(0, 2, 1, 1, 0.0, 0.0
            ,GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(10, 5, 5, 0), 0, 0));
    jPanel2.add(jButton_delete, new GridBagConstraints(0, 3, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 5, 5), 0, 0));
    jPanel2.add(jScrollPane3, new GridBagConstraints(0, 4, 1, 1, 1.0, 0.5
            ,GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 5, 0), 0, 0));
    jPanel2.add(jButton_add, new GridBagConstraints(0, 5, 1, 1, 0.0, 0.0
            ,GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 5, 0, 5), 0, 0));
    jScrollPane3.getViewport().add(jTextArea1, null);
    jScrollPane1.getViewport().add(jList1, null);

    ButtonGroup useGroup = new ButtonGroup();
    useGroup.add(this.jRadioButton_use);
    useGroup.add(this.jRadioButton_notuse);

    ButtonGroup dateGroup = new ButtonGroup();
    dateGroup.add(this.jRadio_dEdit);
    dateGroup.add(this.jRadio_dSelect);
//    jPanel6.add(colsInfoPanel, BorderLayout.CENTER);

    this.setModifiedAreaEnabled(false);
    this.setEnumListAreaEnabled(false);
    updateDateAreaEnabled();

    showDatePattern(info.datePattern);

  }// end of jbInit

  // 저장된 패턴을 날짜 칸에 보입니다. 그대로 확인하면 패턴이 유지됩니다
  // (SPEC-20261230-column-info-chart-fixes REQ-1~3). 비어 있으면 새 노드의 기본값을 고릅니다(D-4).
  private void showDatePattern(String pattern)
  {
      String listed = pattern == null || pattern.isEmpty() ? "yyyy-MM-dd" : pattern;
      if (((DefaultComboBoxModel)jComboBox_dPattern.getModel()).getIndexOf(listed) >= 0) {
          jRadio_dSelect.setSelected(true);
          jComboBox_dPattern.setSelectedItem(listed);
          jTextField_dPattern.setText("");
      } else {
          jRadio_dEdit.setSelected(true);
          jTextField_dPattern.setText(listed);
      }
  }

  private void setModifiedAreaEnabled(boolean b)
  {
      this.jComboBox_type.setEnabled(b);
      this.jRadioButton_notuse.setEnabled(b);
      this.jRadioButton_use.setEnabled(b);
  }

  private void setEnumListAreaEnabled(boolean b)
  {
      this.jButton_add.setEnabled(b);
      this.jButton_delete.setEnabled(b);
      this.jTextArea1.setEnabled(b);
      this.jTextArea1.setEditable(b);
  }

  public void fillContents()
  {
      System.out.println("fill contents..");
      try {
          refreshColumnInfoToTable(info.columnInfo, jTable_cInfo);
          printSampleDataToTable(jTable_data);
          //sampleData = transpose();
          //jList_example.setListData(sampleData[0]);
      } catch (Exception e) {
      		System.out.println("fillContents error! " + e.getMessage());
      		e.printStackTrace();
      	}
	}// end of fillContents

  private void printSampleDataToTable(JTable table)
  {
      try {
          System.out.println("info.columnNameLinePointer : " + info.columnNameLinePointer);
          System.out.println("info.ignoreLinePointer : " + info.ignoreLinePointer);

          // 커멘트·컬럼명 줄은 서버가 건너뜁니다(SPEC-20261230-file-extractor-fixes REQ-9).
          String[][] sampleData = agent.getInterface().getRows(info.srcdata, 10);

      	  String[] cnames = new String[info.numberOfColumns];
      	  for (int i=0; i<info.numberOfColumns; i++)
          	cnames[i] = new String(info.columnInfo[i].name);
      	  MyTableModel tmodel = new MyTableModel(sampleData, cnames);
      	  table.setModel((TableModel)tmodel);
          TableColumn column = null;
          for (int i=0; i<info.numberOfColumns; i++) {
//System.out.println(" [ " + i + " ] ");
              column = table.getColumnModel().getColumn(i);
              column.setPreferredWidth(80);
          }
    	} catch (FaultDataException e) {
          System.out.println("printSamleData Error ! " + e.getMessage());
    	}
  }

  private void refreshColumnInfoToTable(ColumnInfoType[] cList, JTable table)
  {
      ColumnInfoTableModel cmodel = new ColumnInfoTableModel(cList);
      table.setModel((TableModel)cmodel);
      // 표에서 사용 여부를 직접 바꾸면 라디오도 맞춥니다(SPEC-20261230-column-info-chart-fixes REQ-7).
      cmodel.addTableModelListener(e -> {
          if (e.getColumn() == 2 && selectedRowCount == 1) showUse(selectedRowIndices[0]);
          if (e.getColumn() == 1) updateDateAreaEnabled();
      });
      TableColumn column = null;
      column = jTable_cInfo.getColumnModel().getColumn(0);
      column.setPreferredWidth(80);
      column = jTable_cInfo.getColumnModel().getColumn(1);
      column.setPreferredWidth(80);
      column = jTable_cInfo.getColumnModel().getColumn(2);
      column.setPreferredWidth(40);
      setupTypeColumn(table.getColumnModel().getColumn(1));
  }// end of printColumnInfoToTable

  private void setupTypeColumn(TableColumn columnModel)
  {
        String list[] = {"INTEGER", "FLOAT", "ENUMERATION", "STRING", "DATE" };
        JComboBox comboBox = new JComboBox(list);
        columnModel.setCellEditor(new DefaultCellEditor(comboBox));
  }

  void jTable_cInfo_mouseClicked(MouseEvent e)
  {
      showSelectedRows();
  }

  private void showSelectedRows()
  {
      // 선택한 행이 없으면 수정할 대상이 없습니다. 되돌리기처럼 표를 새로 채울 때도 여기로 옵니다(REQ-6).
      if (jTable_cInfo.getSelectedRowCount() == 0) {
          clearRowSelection();
          return;
      }
      updateDateAreaEnabled();
      this.setModifiedAreaEnabled(true);
      // 여러 행을 고르면 값 목록은 편집하지 않습니다.
      this.setEnumListAreaEnabled(false);
      selectedRowCount = jTable_cInfo.getSelectedRowCount();
      selectedRowIndices = new int[selectedRowCount];

      if (selectedRowCount == 1) {
          selectedRowIndices[0] = jTable_cInfo.getSelectedRow();
          int selectedRowIndex = selectedRowIndices[0];

          String selectedType = (String)jTable_cInfo.getValueAt(selectedRowIndex,1);
          jComboBox_type.setSelectedItem(selectedType);
          showUse(selectedRowIndex);

       	refreshEnumList(selectedRowIndex);

          jTable_data.setColumnSelectionInterval(selectedRowIndex,selectedRowIndex);

          this.setEnumListAreaEnabled(selectedType.equals("ENUMERATION"));
      } else {
          selectedRowIndices = jTable_cInfo.getSelectedRows();
          jList1.setListData(new Vector());
      }
  }

  // ButtonGroup은 setSelected(false)를 무시하므로 값에 맞는 라디오를 선택합니다.
  private void showUse(int row)
  {
      boolean use = (Boolean)jTable_cInfo.getValueAt(row, 2);
      (use ? jRadioButton_use : jRadioButton_notuse).setSelected(true);
  }

  // Enumeration 값 목록은 컬럼 순서대로 듭니다. 컬럼명을 바꿔도 목록이 따라가고, 저장할 때 화면의 이름을 키로 씁니다
  // (SPEC-20261230-file-extractor-fixes REQ-14).
  private static Vector[] enumsByRow(ColumnInfoType[] columns, EnumerationType[] enumList)
  {
      Map<String, String[]> byName = new HashMap<>();
      if (enumList != null)
          for (EnumerationType e : enumList) byName.put(e.key, e.values);
      Vector[] rows = new Vector[columns.length];
      for (int i=0; i<columns.length; i++) {
          String[] values = byName.get(columns[i].name);
          rows[i] = values == null ? new Vector() : new Vector(Arrays.asList(values));
      }
      return rows;
  }

  // 빈 목록은 넣지 않습니다. 추출이 데이터에서 모읍니다(REQ-12).
  private EnumerationType[] getEnumListFromRows()
  {
      Map<String, String[]> byName = new LinkedHashMap<>();
      for (int i=0; i<rowEnums.length; i++) {
          if (!rowEnums[i].isEmpty())
              byName.put((String)jTable_cInfo.getValueAt(i, 0), (String[])rowEnums[i].toArray(new String[0]));
      }
      return byName.entrySet().stream()
              .map(e -> new EnumerationType(e.getKey(), e.getValue()))
              .toArray(EnumerationType[]::new);
  }

  private void refreshEnumList(int index)
  {
      jList1.setListData(rowEnums[index]);
  }// end of refreshEnumList

  // 행을 고르지 않은 상태로 되돌립니다.
  private void clearRowSelection()
  {
      selectedRowCount = 0;
      selectedRowIndices = new int[0];
      setModifiedAreaEnabled(false);
      setEnumListAreaEnabled(false);
      updateDateAreaEnabled();
      jList1.setListData(new Vector());
      jTextArea1.setText("");
  }

  // 날짜 패턴 칸은 선택한 행이 모두 DATE일 때에만 씁니다(SPEC-20261230-column-info-chart-fixes REQ-13).
  // 콤보와 입력란은 그중에서도 고른 라디오 쪽만 엽니다.
  private void updateDateAreaEnabled()
  {
      int[] rows = jTable_cInfo.getSelectedRows();
      boolean date = rows.length > 0
              && Arrays.stream(rows).allMatch(row -> "DATE".equals(jTable_cInfo.getValueAt(row, 1)));
      jLabel8.setEnabled(date);
      jRadio_dSelect.setEnabled(date);
      jRadio_dEdit.setEnabled(date);
      jComboBox_dPattern.setEnabled(date && jRadio_dSelect.isSelected());
      jTextField_dPattern.setEnabled(date && jRadio_dEdit.isSelected());
  }

  // 취소·X 닫기·되돌리기는 창을 연 시점의 설정을 같은 info 객체에 복원합니다(REQ-13, D-7).
  void revert()
  {
      if (info == null) return;
      info.columnInfo = openedColumns;
      info.enumList = openedEnums;
      info.datePattern = openedPattern;
  }

  void jComboBox_type_itemStateChanged(ItemEvent e)
  {
//      System.out.println("jComboBox_type_itemStateChanged");
      ColumnInfoTableModel tmodel = (ColumnInfoTableModel)jTable_cInfo.getModel();
      String newItemState = (String)jComboBox_type.getSelectedItem();
      for (int i=0; i<selectedRowCount; i++) {
          tmodel.setValueAt(newItemState, selectedRowIndices[i], 1);
      }
      jTable_cInfo.tableChanged(new TableModelEvent(tmodel, selectedRowIndices[0], 1));
      this.setEnumListAreaEnabled(newItemState.equals("ENUMERATION") && selectedRowCount == 1);
  }

  void jRadioButton_use_itemStateChanged(ItemEvent e)
  {
//      System.out.println("jRadioButton_use_itemStateChanged");
      ColumnInfoTableModel tmodel = (ColumnInfoTableModel)jTable_cInfo.getModel();
      boolean use = jRadioButton_use.isSelected();
      for (int i=0; i<selectedRowCount; i++) {
          tmodel.setValueAt(new Boolean(use), selectedRowIndices[i], 2);
      }
      jTable_cInfo.tableChanged(new TableModelEvent(tmodel, selectedRowIndices[0], 2));
  }

  void jRadioButton_notuse_itemStateChanged(ItemEvent e)
  {
//      System.out.println("jRadioButton_notuse_itemStateChanged");
      ColumnInfoTableModel tmodel = (ColumnInfoTableModel)jTable_cInfo.getModel();
      boolean use = jRadioButton_notuse.isSelected();
      for (int i=0; i<selectedRowCount; i++) {
          tmodel.setValueAt(new Boolean(!use), selectedRowIndices[i], 2);
      }
      jTable_cInfo.tableChanged(new TableModelEvent(tmodel, selectedRowIndices[0], 2));
  }

  void jButton_all_actionPerformed(ActionEvent e) {
      jTable_cInfo.setRowSelectionInterval(0, info.numberOfColumns-1);
      jTable_cInfo_mouseClicked(null);
  }

  void jButton_undo_actionPerformed(ActionEvent e) {
      revert();
      refreshColumnInfoToTable(info.columnInfo, jTable_cInfo);
      rowEnums = enumsByRow(info.columnInfo, info.enumList);
      clearRowSelection();
      showDatePattern(info.datePattern);
  }

  void jButton_reflect_actionPerformed(ActionEvent e)
  {
      info.columnInfo = getCurrentTableValues();
      info.enumList = getEnumListFromRows();
  }

  private ColumnInfoType[] getCurrentTableValues()
  {
      ColumnInfoType[] cInfo = new ColumnInfoType[info.numberOfColumns];
      Boolean b;
      for (int i=0; i<info.numberOfColumns; i++) {
          b = (Boolean)jTable_cInfo.getValueAt(i,2);
          cInfo[i] = new ColumnInfoType((String)jTable_cInfo.getValueAt(i,0),
                                        (String)jTable_cInfo.getValueAt(i,1), b.booleanValue());
      }// end of for
      return cInfo;
  }

  public void reflectModifiedInfo()
  {
      info.columnInfo = getCurrentTableValues();
      info.enumList = getEnumListFromRows();
      if (jRadio_dSelect.isSelected()) {
          info.datePattern = (String) jComboBox_dPattern.getSelectedItem();
      } else {
          info.datePattern = jTextField_dPattern.getText();
      }
  }

  void jButton_delete_actionPerformed(ActionEvent e)
  {
      Vector enumList = getCurrentEnumList(jList1);
      int selectedIndices[] = jList1.getSelectedIndices();
      for (int i=selectedIndices.length-1; i>=0; i--)
          enumList.removeElementAt(selectedIndices[i]);
      jList1.setListData(enumList);
      modifyColumnInfoEnumList();
  }
  private Vector getCurrentEnumList(JList list)
  {
      int size = list.getModel().getSize();
      Vector strlist = new Vector(10,3);
      for (int i=0; i<size; i++)
          strlist.addElement(list.getModel().getElementAt(i));
      return strlist;
  }

  private void modifyColumnInfoEnumList()
  {
      Vector eList = getCurrentEnumList(jList1);
      if (this.selectedRowCount ==1) {
          rowEnums[this.selectedRowIndices[0]] = eList;
      }
  }

  void jButton_add_actionPerformed(ActionEvent e)
  {
      Vector eList = getCurrentEnumList(jList1);
      // 빈 줄은 값이 아닙니다.
      for (String value : jTextArea1.getText().split("\n")) {
          if (!value.isBlank() && !eList.contains(value))
              eList.addElement(value);
      }
      jList1.setListData(eList);
      modifyColumnInfoEnumList();
      jTextArea1.setText("");
  }

  // 참고할 헤더 파일을 고르는 곳(취소하면 null)과 오류를 알리는 곳입니다. 테스트가 대화상자 없이 바꿉니다.
  java.util.function.Supplier<FilePath> headerChooser = () -> null;
  java.util.function.Consumer<String> errors = msg -> CXMDialog.errorDialog(this, msg);

  // 고른 헤더 파일의 컬럼명·타입·Enumeration을 화면에 가져옵니다. 저장은 '적용'·'확인'이, 버리기는
  // '되돌리기'·'취소'가 합니다(SPEC-20261230-file-extractor-fixes REQ-15, REQ-16).
  void jButton_ref_actionPerformed(ActionEvent e)
  {
      FilePath file = headerChooser.get();
      if (file == null) return;
      XMXNodeFileInfo header;
      try {
          header = agent.getInterface().readHeaderFile(file);
      } catch (RuntimeException ex) {
          System.out.println(ex.getMessage());
          header = null;
      }
      if (header == null) errors.accept(XMText.get("file.headerReadFailed"));
      else if (!applyReference(header)) errors.accept(XMText.get("file.set.countMismatch"));
  }

  // 컬럼 수가 같을 때만 화면에 옮깁니다. 헤더 파일에는 사용 여부가 없어 모두 '사용'입니다(D-3).
  // 구분자와 데이터 파일 설정은 건드리지 않습니다.
  boolean applyReference(XMXNodeFileInfo header)
  {
      if (header.columnInfo.length != info.numberOfColumns) return false;
      ColumnInfoType[] columns = new ColumnInfoType[header.columnInfo.length];
      for (int i=0; i<columns.length; i++)
          columns[i] = new ColumnInfoType(header.columnInfo[i].name, header.columnInfo[i].type, true);
      refreshColumnInfoToTable(columns, jTable_cInfo);
      rowEnums = enumsByRow(columns, header.enumList);
      clearRowSelection();
      return true;
  }

  void jRadio_dSelect_itemStateChanged(ItemEvent e) {
      updateDateAreaEnabled();
  }

  void jRadio_dEdit_itemStateChanged(ItemEvent e) {
      updateDateAreaEnabled();
  }

  void jComboBox_dPattern_itemStateChanged(ItemEvent e) {

  }

  public void save(String filename)
  {
      try {
          FileOutputStream fout = new FileOutputStream(filename);
          ObjectOutputStream out = new ObjectOutputStream(fout);
          out.writeObject(info);
          out.close();
      } catch (Exception e) {}
  }
  public void restore(String filename)
  {
      // null·거절·실패는 메모리의 info를 둡니다(SPEC-20261225-open-project-guard REQ-8).
      try (FileInputStream fin = new FileInputStream(filename);
           ObjectInputStream in = ProjectStreams.tempInfo(fin)) {
          if (in.readObject() instanceof XMXNodeFileInfo read) info = read;
      } catch (Exception | StackOverflowError | OutOfMemoryError e) {}
  }
  public void restore()
  {
     restore(tmpfilename);
  }

}// end of HeaderSetPanel CLASS
