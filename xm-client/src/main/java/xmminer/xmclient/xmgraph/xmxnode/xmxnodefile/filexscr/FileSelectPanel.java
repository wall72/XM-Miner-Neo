package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import java.awt.*;
import javax.swing.*;
import java.awt.event.*;
import javax.swing.table.TableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.event.*;
import java.io.*;
import javax.swing.table.TableColumnModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.tree.*;
import xmminer.xmclient.XMText;
//import javax.swing.event.TableModelEvent;

import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filextable.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filextree.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FileSelectPanel extends JPanel {
  private static final Logger logger = LoggerFactory.getLogger(FileSelectPanel.class);

  JFrame fr = null;
  JTabbedPane jTabbedPane1 = new JTabbedPane();
  JPanel jPanel1 = new JPanel();
  JPanel jPanel2 = new JPanel();
  JSplitPane jSplitPane1 = new JSplitPane();
  GridBagLayout gridBagLayout1 = new GridBagLayout();
  GridBagLayout gridBagLayout2 = new GridBagLayout();
  JPanel jPanel3 = new JPanel();
  JLabel jLabel1 = new  JLabel();
  GridBagLayout gridBagLayout3 = new GridBagLayout();
  public JComboBox jComboBox_loc = new JComboBox();
  JLabel jLabel2 = new JLabel();
  JTextField jTextField_name = new JTextField();
  JButton jButton_preview = new JButton();
  JButton jButton_upload = new JButton();
  JPanel jPanel4 = new JPanel();
  JPanel jPanel5 = new JPanel();

 // ImageIcon up = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/gnicup.gif");
    ImageIcon folderIcon = new ImageIcon(FileSelectPanel.class.getResource("/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/cf.gif"));
//  Icon folderIcon = UIManager.getIcon("Tree.closedIcon");
    ImageIcon openfolderIcon = new ImageIcon(FileSelectPanel.class.getResource("/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/of.gif"));
//  Icon openfolderIcon = UIManager.getIcon("Tree.openIcon");
//  ImageIcon plusIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/plus.gif");
//  ImageIcon minusIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/minus.gif");
//  ImageIcon previewIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/brws.gif");
 // ImageIcon myComIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/sngcomp.gif");
 // ImageIcon serverIcon = new ImageIcon("./xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/house_t.gif");

  GridBagLayout gridBagLayout4 = new GridBagLayout();
  JLabel jLabel3 = new JLabel();
  JScrollPane jScrollPane1 = new JScrollPane();
  JTree jTree_sdir = new JTree();
  GridBagLayout gridBagLayout5 = new GridBagLayout();
  JLabel jLabel4 = new JLabel();
  JScrollPane jScrollPane2 = new JScrollPane();
  JTable jTable_sdir = null;//new JTable();
  GridBagLayout gridBagLayout6 = new GridBagLayout();
  JSplitPane jSplitPane2 = new JSplitPane();
  JPanel jPanel6 = new JPanel();
  JPanel jPanel7 = new JPanel();
  GridBagLayout gridBagLayout7 = new GridBagLayout();
  JLabel jLabel5 = new JLabel();
  JScrollPane jScrollPane3 = new JScrollPane();
  JScrollPane jScrollPane4 = new JScrollPane();
  JLabel jLabel6 = new JLabel();
  GridBagLayout gridBagLayout8 = new GridBagLayout();
  JTree jTree_cdir = new JTree();
  JTable jTable_cdir = null;//new JTable();

  DefaultTableCellRenderer right = new DefaultTableCellRenderer();

  CorbaAgent agent = null;
  DirectoryType[] sDirList = null;
  int selectedServerDirTreeIndex = 1;
  String selectedClientDirTreeNode = null;
  int selectedServerFileIndex = -1;
  public FilePath selectedServerFile = null;
  String selectedClientFile = null;
  String dirDel = System.getProperty("file.separator");

  Point location = null;
  public ClientTreeMakerThread ctreeThread = null;
  ClientDirectoryTreeModel ctreeModel = null;

  public FileSelectPanel(JFrame fr, CorbaAgent a, Point loc, FilePath selectedFile, DirectoryType[] dList)
  {
    	try  {
		    this.fr = fr;
      		agent = a;
      		location = loc;
      		init(dList);
      		sDirList = dList;
      		jTree_sdir = new JTree(new ServerDirectoryTreeModel(new DefaultMutableTreeNode(dList[0].nodeName), dList));
      		jbInit();
      		fillContents(selectedFile);
    	} catch(Exception ex) {
      		logger.error("FileSelectPanel initialization failed", ex);
    	}
  }

  private void init(DirectoryType[] dList)
  {
    	sDirList = dList;
    	ServerDirectoryTreeModel streeModel = new ServerDirectoryTreeModel(new DefaultMutableTreeNode(sDirList[0].nodeName), sDirList);
    	jTree_sdir = new JTree((TreeModel)streeModel);
  }
  private void jbInit() throws Exception
  {
    ctreeModel = new ClientDirectoryTreeModel(new DefaultMutableTreeNode(XMText.get("file.myComputer")));
    jTree_cdir = new JTree((TreeModel)ctreeModel);
    jTree_cdir.addTreeWillExpandListener(new DirWillExpandListener());
    jTree_cdir.setShowsRootHandles(true);
    jTree_cdir.setCellRenderer(new DirectoryCellRenderer());

    jTable_cdir = new JTable()
	 {
			public TableCellRenderer getCellRenderer(int row, int column)
			{
				TableColumn tableColumn = getColumnModel().getColumn(column);
				TableCellRenderer renderer = tableColumn.getCellRenderer();
				if (renderer == null) {
					Class c = getColumnClass(column);
					if( c.equals(Object.class) )
					{
						Object o = getValueAt(row,column);
						if( o != null )
							c = getValueAt(row,column).getClass();
					}
					renderer = getDefaultRenderer(c);
				}
				return renderer;
			}// end of getCellRenderer

		};
		jTable_cdir.setDefaultRenderer( JComponent.class, new JComponentCellRenderer() );

    	jTable_sdir = new JTable()
	 	{
			public TableCellRenderer getCellRenderer(int row, int column)
			{
				TableColumn tableColumn = getColumnModel().getColumn(column);
				TableCellRenderer renderer = tableColumn.getCellRenderer();
				if (renderer == null) {
					Class c = getColumnClass(column);
					if( c.equals(Object.class) )
					{
						Object o = getValueAt(row,column);
						if( o != null )
							c = getValueAt(row,column).getClass();
					}
					renderer = getDefaultRenderer(c);
				}
				return renderer;
			}// end of getCellRenderer

		};
		jTable_sdir.setDefaultRenderer( JComponent.class, new JComponentCellRenderer() );

    this.setLayout(gridBagLayout2);
    jPanel1.setLayout(gridBagLayout1);
    jPanel3.setPreferredSize(new Dimension(400, 30));
    jPanel3.setLayout(gridBagLayout3);
    jLabel1.setFont(new java.awt.Font("Dialog", 0, 12));
	jLabel1.setText(XMText.get("file.pane.location"));
    jLabel2.setFont(new java.awt.Font("Dialog", 0, 12));
	jLabel2.setText(XMText.get("file.pane.name"));
    jTextField_name.setBorder(BorderFactory.createLoweredBevelBorder());
    jTextField_name.setMinimumSize(new Dimension(120, 22));
    jTextField_name.setPreferredSize(new Dimension(120, 22));
    jTextField_name.setEditable(false);
    jButton_preview.setFont(new java.awt.Font("Dialog", 0, 12));
	jButton_preview.setBorder(BorderFactory.createEtchedBorder());
    jButton_preview.setMaximumSize(new Dimension(90, 22));
    jButton_preview.setMinimumSize(new Dimension(90, 22));
    jButton_preview.setPreferredSize(new Dimension(90, 22));
    jButton_preview.setText(XMText.get("file.preview"));
    // jButton_preview.setIcon(previewIcon);
    jButton_preview.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_preview_actionPerformed(e);
      }
    });
    jButton_upload.setFont(new java.awt.Font("Dialog", 0, 12));
	jButton_upload.setBorder(BorderFactory.createEtchedBorder());
    jButton_upload.setMaximumSize(new Dimension(90, 22));
    jButton_upload.setMinimumSize(new Dimension(90, 22));
    jButton_upload.setPreferredSize(new Dimension(90, 22));
    jButton_upload.setText(XMText.get("file.upload"));
    //jButton_upload.setIcon(up);
    jButton_upload.addActionListener(new java.awt.event.ActionListener() {

      public void actionPerformed(ActionEvent e) {
        jButton_upload_actionPerformed(e);
      }
    });
    jComboBox_loc.setEnabled(false);
	jComboBox_loc.setFont(new java.awt.Font("Dialog", 0, 12));
    jComboBox_loc.setMinimumSize(new Dimension(130, 22));
    jComboBox_loc.setPreferredSize(new Dimension(130, 22));
    jPanel4.setLayout(gridBagLayout4);
    jLabel3.setFont(new java.awt.Font("Dialog", 0, 12));
	jLabel3.setText(XMText.get("file.pane.allFolders"));
    jPanel5.setLayout(gridBagLayout5);
    jLabel4.setFont(new java.awt.Font("Dialog", 0, 12));
	jLabel4.setText(XMText.get("file.pane.content"));
    jPanel2.setLayout(gridBagLayout6);
    jPanel6.setLayout(gridBagLayout7);
    jLabel5.setFont(new java.awt.Font("Dialog", 0, 12));
	jLabel5.setText(XMText.get("file.pane.allFolders"));
    jLabel6.setFont(new java.awt.Font("Dialog", 0, 12));
	jLabel6.setText(XMText.get("file.pane.content"));
    jPanel7.setLayout(gridBagLayout8);
    jTree_sdir.addMouseListener(new java.awt.event.MouseAdapter() {

      public void mouseClicked(MouseEvent e) {
        jTree_sdir_mouseClicked(e);
      }
    });
    jTable_sdir.addMouseListener(new java.awt.event.MouseAdapter() {

      public void mouseClicked(MouseEvent e) {
        jTable_sdir_mouseClicked(e);
      }
    });
    jTree_cdir.addMouseListener(new java.awt.event.MouseAdapter() {

      public void mouseClicked(MouseEvent e) {
        jTree_cdir_mouseClicked(e);
      }
    });
    jTable_cdir.addMouseListener(new java.awt.event.MouseAdapter() {

      public void mouseClicked(MouseEvent e) {
        jTable_cdir_mouseClicked(e);
      }
    });
    jTree_cdir.addTreeExpansionListener(new javax.swing.event.TreeExpansionListener() {

      public void treeCollapsed(TreeExpansionEvent e) {
      }

      public void treeExpanded(TreeExpansionEvent e) {
        jTree_cdir_treeExpanded(e);
      }
    });
    jTable_cdir.setShowHorizontalLines(false);
    jTable_cdir.setShowVerticalLines(false);
    jTable_sdir.setShowHorizontalLines(false);
    jTable_sdir.setShowVerticalLines(false);
    jScrollPane2.getViewport().setBackground(Color.white);
    jScrollPane2.setBorder(BorderFactory.createLoweredBevelBorder());
    jScrollPane4.getViewport().setBackground(Color.white);
    jTree_sdir.addTreeSelectionListener(new javax.swing.event.TreeSelectionListener()
    {

      public void valueChanged(TreeSelectionEvent e)
      {
        jTree_sdir_valueChanged(e);
      }
    });
    jTree_sdir.addTreeExpansionListener(new javax.swing.event.TreeExpansionListener()
    {

      public void treeCollapsed(TreeExpansionEvent e)
      {
      }

      public void treeExpanded(TreeExpansionEvent e)
      {
        jTree_sdir_treeExpanded(e);
      }
    });
    this.setBorder(BorderFactory.createEtchedBorder());
	jTabbedPane1.setFont(new java.awt.Font("Dialog", 0, 12));
	this.add(jTabbedPane1, new GridBagConstraints(0, 0, 1, 1, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(5, 5, 5, 5), 0, 0));
    jTabbedPane1.add(jPanel1, " " + XMText.get("file.server") + " ");
    jPanel1.add(jSplitPane1, new GridBagConstraints(0, 0, 1, 1, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(10, 10, 10, 10), 0, 0));
    jSplitPane1.add(jPanel4, JSplitPane.TOP);
    jPanel4.add(jLabel3, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel4.add(jScrollPane1, new GridBagConstraints(0, 1, 1, 1, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jScrollPane1.getViewport().add(jTree_sdir, null);
    jSplitPane1.add(jPanel5, JSplitPane.BOTTOM);
    jPanel5.add(jLabel4, new GridBagConstraints(0, 0, 1, 1, 1.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 5, 0, 0), 0, 0));
    jPanel5.add(jScrollPane2, new GridBagConstraints(0, 1, 1, 1, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jScrollPane2.getViewport().add(jTable_sdir, null);
    jTabbedPane1.add(jPanel2, " " + XMText.get("file.myComputer") + " ");
    jPanel2.add(jSplitPane2, new GridBagConstraints(0, 0, 1, 1, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(10, 10, 10, 10), 0, 0));
    jSplitPane2.add(jPanel6, JSplitPane.LEFT);
    jPanel6.add(jLabel5, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    jPanel6.add(jScrollPane3, new GridBagConstraints(0, 1, 1, 1, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jScrollPane3.getViewport().add(jTree_cdir, null);
    jSplitPane2.add(jPanel7, JSplitPane.RIGHT);
    jPanel7.add(jScrollPane4, new GridBagConstraints(0, 1, GridBagConstraints.REMAINDER, GridBagConstraints.REMAINDER, 1.0, 1.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
    jScrollPane4.getViewport().add(jTable_cdir, null);
    jPanel7.add(jLabel6, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 5, 0, 0), 0, 0));
    this.add(jPanel3, new GridBagConstraints(0, 1, 1, 1, 0.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(5, 10, 10, 10), 0, 0));
    jPanel3.add(jLabel1, new GridBagConstraints(0, 0, 1, 1, 0.0, 0.0, GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(0, 0, 0, 5), 0, 0));
    jPanel3.add(jComboBox_loc, new GridBagConstraints(1, 0, 1, 1, 0.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel3.add(jLabel2, new GridBagConstraints(2, 0, 1, 1, 0.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 10, 0, 5), 0, 0));
    jPanel3.add(jTextField_name, new GridBagConstraints(3, 0, 1, 1, 0.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jPanel3.add(jButton_preview, new GridBagConstraints(4, 0, 1, 1, 0.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 10, 0, 5), 0, 0));
    jPanel3.add(jButton_upload, new GridBagConstraints(5, 0, 1, 1, 0.0, 0.0, GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));
    jSplitPane1.setDividerLocation(200);

    /** added by YOUNG
       initialize comboBox */
    this.jComboBox_loc.addItem(XMText.get("file.server"));
    this.jComboBox_loc.addItem(XMText.get("file.myComputer"));
    this.jComboBox_loc.setSelectedIndex(0);

    /** added by YOUNG
       replace tree node icon */
    DefaultTreeCellRenderer renderer = new DefaultTreeCellRenderer();
    renderer.setLeafIcon(folderIcon);
    renderer.setOpenIcon(openfolderIcon);
    renderer.setClosedIcon(folderIcon);
    renderer.setIcon(folderIcon);
    this.jTree_cdir.setCellRenderer(renderer);
    DefaultTreeCellRenderer renderer1 = new DefaultTreeCellRenderer();
    renderer1.setLeafIcon(folderIcon);
    renderer1.setOpenIcon(openfolderIcon);
    renderer1.setClosedIcon(folderIcon);
    renderer1.setIcon(folderIcon);
    this.jTree_sdir.setCellRenderer(renderer1);
    jSplitPane2.setDividerLocation(200);

    right.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
    // end of replace part

  }//end of jbinit

  private TreePath makeMatchedTreePath(String[] path)
  {
      int i;
      DefaultMutableTreeNode[] nodeList =  new DefaultMutableTreeNode[path.length+1];
      TreePath currentPath = this.jTree_sdir.getPathForRow(0);
      DefaultMutableTreeNode cnode = (DefaultMutableTreeNode)currentPath.getLastPathComponent();
      nodeList[0] = cnode;
      DefaultMutableTreeNode nnode = null;
      for (i=0; i<path.length; i++) {
              int count = cnode.getChildCount();
              int index = 0;
              // 현재 노드의 자식노드중 값이 맞는 것을 찾아서 다음 노드로 선택
              do {
                  nnode = (DefaultMutableTreeNode)cnode.getChildAt(index);
                  if (nnode.toString().equals(path[i])) {
                      cnode = nnode;
                      nodeList[i+1] = cnode;
                      break;
                  } else {
                      index++;
                  }
              } while (index < count);
              // 없으면 실패
              if (index >= count) return null;
      }// end of for
      // 찾았으면 패쓰를 리턴
      return new TreePath(nodeList);
  }// end of makeMatchedTreePath

  private void fillContents(FilePath file)
  {
    TreePath matchedPath = null;
    logger.debug("fill contents ... filename is {}", file.filename);
    if (file.path.length > 1)   logger.debug("path {} - {}", file.path[0], file.path[1]);
    // initialize
    if (      ( file.path.length > 0 )
           && ( !file.filename.equals("") )
           && ( (matchedPath=makeMatchedTreePath(file.path)) != null )         ) {
      try {
          DefaultTreeSelectionModel treeSelectionModel = (DefaultTreeSelectionModel)jTree_sdir.getSelectionModel();
          treeSelectionModel.setSelectionPath(matchedPath);

          // set server tree
          this.selectedServerDirTreeIndex = catchSelectedDirectory();
          refreshServerTable(selectedServerDirTreeIndex);

          // set server table
          DefaultListSelectionModel model = (DefaultListSelectionModel)jTable_sdir.getSelectionModel();
          int tindex = searchSelctedIndex(selectedServerDirTreeIndex, file.filename);
          model.setSelectionInterval(tindex,tindex);
          int selectedIndex = jTable_sdir.getSelectedRow();
          JLabel label = (JLabel) jTable_sdir.getValueAt(selectedIndex,2);
          if (Boolean.TRUE.equals(label.getClientProperty("xm.isFile"))) {
              String index = sDirList[selectedServerDirTreeIndex].childnodeNames[selectedIndex];
              selectedServerFileIndex = new Integer(index).intValue();
              selectedServerFile = getSelectedServerFile();
              prnSelectedServerFile(selectedServerFileIndex);
          }
      } catch (Exception e) {
          logger.error("fillContents failed", e);
      }
    } else {
          this.selectedServerDirTreeIndex = 0;
//          this.jTree_sdir.setSelectionPath(this.jTree_sdir.getPathForRow(0));
          refreshServerTable(selectedServerDirTreeIndex);

          this.jButton_preview.setEnabled(false);
          this.jButton_upload.setEnabled(false);
    }// end of if else
    // 내 컴퓨터 창은 어느 OS에나 있는 사용자 홈에서 시작합니다(SPEC-20261222-client-resources-run AC-12 (3)).
    this.selectedClientDirTreeNode = System.getProperty("user.home");
    this.jTree_cdir.setSelectionPath(this.jTree_cdir.getPathForRow(2));
    refreshClientTable(selectedClientDirTreeNode);
  }// end of fillContents

  void jButton_preview_actionPerformed(ActionEvent e) {
      int loc = jTabbedPane1.getSelectedIndex();
      if (loc == 0) {
          Dialog_Preview dial = new Dialog_Preview(fr, XMText.get("file.title.preview"), true, selectedServerFile, agent);
          Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
          Dimension dialogSize = dial.getSize();
          if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
          if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
          dial.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
          dial.setVisible(true);
      } else {
          Dialog_Preview dial = new Dialog_Preview(fr, XMText.get("file.title.preview"), true, this.jTextField_name.getText());
          dial.setLocation(50,50);
          dial.setVisible(true);
      }
  }// end of jButton_preview_actionPerformed

  void jButton_upload_actionPerformed(ActionEvent e) {
     int loc = jTabbedPane1.getSelectedIndex();
      if (loc == 1) {
          FileUploader loader = new FileUploader(agent.bxnodefile);
          int index = jTable_cdir.getSelectedRow();
          JLabel label = (JLabel) jTable_cdir.getValueAt(index,0);
          boolean b = loader.upload(selectedClientFile, label.getText());
          // 실패하면 알리고 탭과 선택을 그대로 둡니다.
          if (!b) {
              showUploadFailed();
              return;
          }
          showUploadedFile(agent.bxnodefile.getDirectoryInfo(), this.agent.prjname, label.getText());
          showUploadDone();
          this.jTabbedPane1.setSelectedIndex(0);
      } else {
          CXMDialog.errorDialog(this.jPanel1, XMText.get("file.upload.clientOnly"));
      }
  }// end of jButton_upload_actionPerformed

  // 업로드 결과 창입니다. 창 없이 테스트할 때 바꿔 끼웁니다.
  void showUploadDone() {
      CXMDialog.msgDialog(this.jPanel1, XMText.get("file.upload.done"));
  }

  void showUploadFailed() {
      CXMDialog.errorDialog(this.jPanel1, XMText.get("file.upload.failed"));
  }

  // 업로드 뒤 서버 트리를 새 목록으로 바꾸고 올린 파일을 고릅니다.
  // 트리를 새로 만들면 선택·마우스·확장 리스너가 빠지므로 모델만 바꿉니다.
  void showUploadedFile(DirectoryType[] dList, String project, String filename) {
      sDirList = dList;
      // 폴더 번호는 목록마다 다르므로, 모델을 바꾸며 선택이 지워질 때 이전 번호를 쓰지 않게 루트로 돌립니다.
      selectedServerDirTreeIndex = 0;
      jTree_sdir.setModel(new DirectoryInfoMaker().makeServerDirectoryInfo(sDirList).getModel());
      String[] t = {"DIR1", project};
      fillContents(new FilePath(t, filename));
  }

  void jTree_sdir_mouseClicked(MouseEvent e) {
  } // end of jTree_sdir_mouseClicked

  void jTable_sdir_mouseClicked(MouseEvent e) throws NumberFormatException {
//      System.out.println("jTable_sdir_mouseClicked");
      int selectedIndex = jTable_sdir.getSelectedRow();
		JLabel label = (JLabel) jTable_sdir.getValueAt(selectedIndex,2);
      // 트리 선택이 없으면 고른 파일을 바꾸지 않습니다(SPEC-20261223-client-ui-english-dialogs REQ-7).
      if (Boolean.TRUE.equals(label.getClientProperty("xm.isFile")) && jTree_sdir.getSelectionPath() != null) {
          String index = sDirList[selectedServerDirTreeIndex].childnodeNames[selectedIndex];
          selectedServerFileIndex = new Integer(index).intValue();
          selectedServerFile = getSelectedServerFile();
          prnSelectedServerFile(selectedServerFileIndex);
      }
  }// end of jTable_sdir_mouseClicked

   void jTree_cdir_mouseClicked(MouseEvent e) {
      String selectedfilename = getSelectedClientFilename();
      logger.debug("jTree_cdir_mouseClicked : {}", selectedfilename);
      if (selectedfilename != null) {
        if (!selectedfilename.equals(selectedClientDirTreeNode)) {
          selectedClientDirTreeNode = selectedfilename;
          refreshClientTable(selectedfilename);
        }
      }
  }// end of jTree_cdir_mouseClicked

  void  refreshClientTable(String selectedfilename) {
     logger.debug("refreshClientTable {}", selectedfilename);
     DirectoryTableModel model = new DirectoryTableModel(selectedfilename);
     jTable_cdir.setModel((TableModel)model);
  }

  void jTree_cdir_treeExpanded(TreeExpansionEvent e) {
//      DefaultTreeModel tmodel = (DefaultTreeModel)jTree_cdir.getModel();
//      tmodel.reload();
  }

  void jTable_cdir_mouseClicked(MouseEvent e) {
//      System.out.println("jTable_cdir_mouseClicked");
      int selectedIndex = jTable_cdir.getSelectedRow();
      JLabel label = (JLabel)jTable_cdir.getValueAt(selectedIndex,2);
//      JLabel nlabel = (JLabel)jTable_cdir.getValueAt(selectedIndex,0);
//     nlabel.setForeground(Color.darkGray);
//     jTable_cdir.setValueAt(nlabel, selectedIndex,0);
//      jTable_cdir.tableChanged(null);
      if (Boolean.TRUE.equals(label.getClientProperty("xm.isFile"))) {
      		label = (JLabel)jTable_cdir.getValueAt(selectedIndex,0);
          selectedClientFile =  this.selectedClientDirTreeNode + dirDel
                              + label.getText();
          prnSelectedClientFile(selectedClientFile);
      }
  }// end of jTable_cdir_mouseClicked

  int catchSelectedDirectory() throws NumberFormatException
  {
      int nextIndex = 0;
      // 선택 리스너 안에서는 lead 경로가 아직 null이므로 선택 경로를 씁니다(SPEC-20261222-client-resources-run AC-12 (3)).
      TreePath tpath = jTree_sdir.getSelectionPath();
      // 선택이 지워지면 지금 보이는 폴더를 그대로 둡니다(SPEC-20261223-client-ui-english-dialogs REQ-7).
      if (tpath == null) return selectedServerDirTreeIndex;
      Object[] path = tpath.getPath();
      int currentIndex = 0;
      for (int i=1; i<path.length; i++) {
          for (int j=0; j<sDirList[currentIndex].childnodeNames.length; j++) {
              nextIndex = new Integer(sDirList[currentIndex].childnodeNames[j]).intValue();
              if ( sDirList[nextIndex].nodeName.equals(path[i].toString()) ) {
                currentIndex = nextIndex;
                break;
              }
          }
      }
      return currentIndex;
  }

  void prnSelectedServerFile(int index)
  {
      this.jComboBox_loc.setSelectedIndex(0);
      this.jTextField_name.setText(sDirList[selectedServerFileIndex].nodeName);
      this.jButton_preview.setEnabled(true);
      this.jButton_upload.setEnabled(false);
  }
  void prnSelectedClientFile(String name)
  {
      this.jComboBox_loc.setSelectedIndex(1);
      this.jTextField_name.setText(name);
      this.jButton_preview.setEnabled(true);
      this.jButton_upload.setEnabled(true);
  }

  String getSelectedClientFilename()
  {
      TreePath selectedPath = jTree_cdir.getLeadSelectionPath();
      if (selectedPath == null) return null;
      Object[] path = selectedPath.getPath();
      String selectedfilename = path[1].toString();
      for (int i=2; i<path.length; i++)
          selectedfilename += dirDel + path[i].toString();
      logger.debug("selected file name : {}", selectedfilename);
      return selectedfilename;
//      	} catch(InterruptedException e) { return null;}
  }

  private int searchSelctedIndex(int index, String filename)
  {
      int size = sDirList[index].childnodeNames.length;
      int j;
      int i=0;
      while ( i < size ) {
      			j = new Integer(sDirList[index].childnodeNames[i]).intValue();
      			if (sDirList[j].nodeName.equals(filename)) break;
      			i++;
      	}
      return i;
  }

  void  refreshServerTable(int selectedIndex) {
      DirectoryTableModel model1 = new DirectoryTableModel(sDirList, selectedIndex);
      jTable_sdir.setModel((TableModel)model1);
 }

  private FilePath getSelectedServerFile()
  {
      // 선택이 없으면 null입니다. 부르는 쪽은 선택한 파일을 그대로 둡니다(SPEC-20261223-client-ui-english-dialogs REQ-7).
      TreePath tpath = jTree_sdir.getSelectionPath();
      if (tpath == null) return null;
      Object[] p = tpath.getPath();
      String[] path = new String[p.length-1];
      for (int i=0; i<path.length; i++) {
           path[i] = (String)p[i+1].toString();
      }
      return new FilePath(path, sDirList[selectedServerFileIndex].nodeName);
  }

    private String getFullpath(DefaultMutableTreeNode cnode)
    {
          TreeNode[] tpath = cnode.getPath();
          StringBuffer fullpath = new StringBuffer(64);
          fullpath.append(tpath[1].toString());
          for (int i=2; i<tpath.length; i++) fullpath.append(dirDel).append(tpath[i]);
          return fullpath.toString();
    }

    private void addChild(DefaultMutableTreeNode cnode)
	 {
          if (cnode.isLeaf()) {
                String fullpath = getFullpath(cnode);
                File[] filelist = new File(fullpath).listFiles();
				if(filelist != null){ // add 2002.09.12 by cliff w. lee
					for (int i=0; i<filelist.length; i++) {
                  		if (filelist[i].isDirectory()) {
                      			cnode.add(new DefaultMutableTreeNode(filelist[i].getName()));
                  		}
					}// end of for
				}
          } // end of if
    }// end of addChild

  class DirWillExpandListener implements TreeWillExpandListener
  {
  		public void treeWillExpand(TreeExpansionEvent e)
  		{
  				logger.debug("treeWillExpand is called....");
  				DefaultMutableTreeNode nnode = null;
  				TreePath path = e.getPath();
      			DefaultMutableTreeNode pnode = (DefaultMutableTreeNode) path.getLastPathComponent();
      			if (!pnode.isLeaf()) {
      					int childCount = pnode.getChildCount();
      					for (int i=0; i<childCount; i++)
      							addChild((DefaultMutableTreeNode)pnode.getChildAt(i));
      			}// end of if
  		}// end of treeWillExpand

  		public void treeWillCollapse(TreeExpansionEvent e)
  		{
   		}
  }// end of inner class DirWillExpandListener

	class JComponentCellRenderer implements TableCellRenderer
	{
    public Component getTableCellRendererComponent(JTable table, Object value,
		boolean isSelected, boolean hasFocus, int row, int column) {
        return (JComponent)value;
    }
	}

  void jTree_sdir_valueChanged(TreeSelectionEvent e)
  {
			logger.debug("jTree_sdir_valueChanged");
      		this.selectedServerDirTreeIndex = catchSelectedDirectory();
      		refreshServerTable(selectedServerDirTreeIndex);
  }

  void jTree_sdir_treeExpanded(TreeExpansionEvent e)
  {
			logger.debug("jTree_sdir_treeExpanded");
  }

}// end of CLASS
