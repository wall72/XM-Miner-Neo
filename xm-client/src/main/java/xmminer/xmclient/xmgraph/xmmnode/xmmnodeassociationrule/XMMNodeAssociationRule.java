package xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule;

import javax.swing.*;
import java.io.*;
import java.util.*;
import java.awt.*;
import java.awt.event.*;

import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmlib.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.*;

public class XMMNodeAssociationRule extends XMMNode implements Serializable{
  boolean IsExistFile;   //이전에 파라미터 세팅을 했는지에 대한 정보
  public  String IsExistRule = "false";
  public  String next_node;
  public  String ParameterFileName="";
  public  boolean bEdit;

  public  boolean bSaved = false;

  public  String ProjectName = "";
  public  String ProjectPath = "";
  public  String MetaFileName;
  public  String model = "model01";   //modelName
  public int transNumber = -1; //transaction 수

  public float min_sup = 20f;
  public float min_conf = 60f;
  public int min_sup_type = 0;
  public int dbType = 1;

  public String selAttributes = "";   //table에서 선택된 Attributes(column name을 ^로 구분)

  public String transIDFld = "";
  public String targetFld = "";  //dbType =2일 경우의 필드들..

  // Constructors
  public XMMNodeAssociationRule(int stat){
    super(stat);
	  IsExistFile = false;
	  bEdit = false;
  }

  public int OnDelete(){
    return (0);
  }

  public static XMGraphElement Create(int stat){
    return(new XMMNodeAssociationRule(stat));
  }

  public String toString(){
    return("XMMNodeAssociationRule");
  }

  public String GetText(){
    return("Association");
  }

  // Operation
  public int OnConnectedFrom(JFrame frame, XMGraphElement element){
    return -1;
  }

  public int OnConnectedTo(JFrame frame, XMGraphElement element){
    return 0;
  }

  // Need Implement
  public int OnDisconnectedFrom(JFrame frame, XMGraphElement element){
    return(0);
  }

  // Need Implement
  public int OnDisconnectedTo(JFrame frame, XMGraphElement element){
    return(0);
  }

  public int SetSchema(XMGraph graph){  
    XMVNode inNode;
    if ((inNode = (XMVNode)GetInElement(0, graph)) == null) return(XMGraphElement.XMGESTAT_RUN_ERROR);
    try{
      next_node =  "arc" + GetOutElement(0, graph).GetUniqueId();
      ProjectName = graph.GetProjectName();
      return(0);
    }catch(NullPointerException e){
      return(1);
   	}
  }

  public void setParameterName(String filename,boolean bCheck,String modelName){
    ParameterFileName = filename;
	  bEdit = bCheck;
	  model = modelName;
	  return;
  }

  //CORBA
  //transient xmminer.xmvbj.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRule m_sMNodeAssociation = null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261225-rest-mnode-rules REQ-1, REQ-12). 노드, 대화상자, 진행 창이 함께 씁니다.
  transient xmminer.xmclient.rest.RemoteMNodeAssociationRule m_sMNodeAssociation = null;

  private void SetCORBA(){
     if(m_sMNodeAssociation == null) {
       //Get the manager Id
       //Locate an account manager. Give the full POA name and the servant ID.
       //m_sMNodeAssociation = xmminer.xmvbj.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRuleHelper.bind(XMMiner.m_orb,"/xmminer_poa","XMMNodeAssociation".getBytes());
       m_sMNodeAssociation = new xmminer.xmclient.rest.RemoteMNodeAssociationRule();
	 }
  }

  // 속성 창을 띄웁니다. protected: headless 테스트가 창 없는 대역으로 덮어씁니다(SPEC-20261225-rest-mnode-rules AC-4).
  protected void showSettings(JFrame frame, String projectName, String projectPath, String metaFile) throws Exception {
    assoInputDialog inputdlg  = new assoInputDialog(frame,"Association Rule V1.0",true,this);
    inputdlg.setSize(atLeastLegacyDialogSize(inputdlg.getSize()));
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = inputdlg.getSize();

    if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
    inputdlg.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    inputdlg.show();
  }

  protected void showNotice(JFrame frame, String message){
    JOptionPane.showMessageDialog(frame, message);
  }

  // 진행 창을 만들고 크기와 위치를 정합니다. protected: headless 테스트가 창 없는 대역을 돌려줍니다.
  protected JDialog openProgressDialog(JFrame frame){
    JDialog dialog = CreateDialog(frame);
    dialog.setSize(400, 120);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = dialog.getSize();
    if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
    dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    return dialog;
  }

  // 모달 진행 창을 띄웁니다. 사용자가 닫거나 진행 스레드가 dispose하면 돌아옵니다.
  protected void showProgressDialog(JDialog dialog){
    dialog.show();
  }

  // 규칙 표 창을 띄웁니다. protected: headless 테스트가 표 모델을 받습니다.
  protected void showRuleDialog(JFrame frame, XMTableModel tableModel){
    XMDialogTable dialog = new XMDialogTable(frame,"Data", tableModel,true, ProjectPath, ProjectName, GetUniqueId());
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = dialog.getSize();

    if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
    dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    dialog.show();
  }

  // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구와 반환값을 확인합니다(SPEC-20261223-client-ui-english-dialogs REQ-3).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> connectionNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, "Initialization Error", JOptionPane.WARNING_MESSAGE);

  // 지운 고정 setSize 값입니다. 대화상자 생성자가 pack() 전에 실패해도 이보다 작게 뜨지 않게 합니다(SPEC-20261223-client-ui-english-dialogs REQ-5).
  static final int LEGACY_DIALOG_WIDTH = 500;
  static final int LEGACY_DIALOG_HEIGHT = 460;

  // pack() 크기와 옛 고정 크기 중 큰 쪽을 가로·세로 따로 고릅니다. packed는 바꾸지 않습니다.
  public static Dimension atLeastLegacyDialogSize(Dimension packed){
    return new Dimension(Math.max(packed.width, LEGACY_DIALOG_WIDTH), Math.max(packed.height, LEGACY_DIALOG_HEIGHT));
  }

  public int Edit(JFrame frame, XMGraph graph){
    // 연결되지 않은 노드는 스키마를 읽기 전에 안내하고 끝냅니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
    if (GetInElement(0, graph) == null){
      connectionNotice.accept(frame, "No input node is connected.");
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    XMNode errNode;
    if ((errNode = GetSchema(graph)) != null){
      JOptionPane.showMessageDialog(frame, "Cannot get the schema of " + errNode.GetName() + ".");
      return(XMGESTAT_EDIT_NOCHANGE);
    }

    MetaFileName =  "arc"+GetInElement(0, graph).GetUniqueId();
    ProjectName = graph.GetProjectName();
    ProjectPath = graph.GetDirectory();
	
	boolean bSaved = false;
	if(IsExistFile) bSaved = true;

    SetCORBA();
    try{
      showSettings(frame, ProjectName, ProjectPath, MetaFileName);
    }catch(Exception e){
      e.printStackTrace();
    }

    return XMGESTAT_EDIT_CRITICALCHANGE;
  }

  // Run
  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  JDialog m_dialog;
  int m_pbMin;
  int m_pbMax;

  public JDialog CreateDialog(JFrame frame){
    return(new XMDialogGraphElement(frame, this, "Association Rule Learning...", true));
  }

  public class ThreadProgress implements Runnable {
    public void run(){
      JProgressBar progressBar = ((XMDialogGraphElement)m_dialog).jProgressBar1;

      int x = m_pbMin;
      int prevx = x;
      int gap = 100;
      progressBar.setMinimum(m_pbMin);
      progressBar.setMaximum(m_pbMax);
      progressBar.setValue(x);
      while(IsRunning()){
        x = m_sMNodeAssociation.GetPBValue();
        progressBar.setValue(x);
        try{
          if(x == prevx && gap < 5000){
            gap += 100;
          }else if (x != prevx && gap > 100){
            gap -= 100;
          }
          Thread.sleep(gap);
        }catch (InterruptedException e){}
        prevx = x;
      }
      m_dialog.dispose();
    }
  }

  //Need Implement
  public class ThreadRun implements Runnable{
    public void run() {
      m_sMNodeAssociation.Run();
    }
  }

  public boolean IsRunning () {
    return (m_sMNodeAssociation.IsRunning());
  }

  public void StopRunning(){
    m_sMNodeAssociation.StopRunning();
  }

  // Need Implement
  public int Run(JFrame frame, XMGraph graph){
    if (!bEdit) return(1);

    SetCORBA();

    m_sMNodeAssociation.setParameterFileName(ParameterFileName);
    m_sMNodeAssociation.setProjectName(ProjectName, model+"_asso_rule");

	m_dialog = openProgressDialog(frame);

    SetCORBA();

    m_pbMin = m_sMNodeAssociation.GetPBMin();
    m_pbMax = m_sMNodeAssociation.GetPBMax();

    // Thread
    if (m_threadRun == null || !m_threadRun.isAlive()){
      m_threadRun = new Thread(new ThreadRun());
      m_threadRun.start();
    }
    if (m_threadProgress == null || !m_threadProgress.isAlive()){
      m_threadProgress = new Thread(new ThreadProgress());
      m_threadProgress.start();
    }

    showProgressDialog(m_dialog);

    transNumber = m_sMNodeAssociation.getTransNumber(); //frolle

    return(0);
  }

  public void getIsRuleComplete(String _project ,String _parameterName){
    IsExistRule = m_sMNodeAssociation.getIsRuleComplete(_project, _parameterName);
    return;
  }

  public class popupNodeShowRule_actionPerformed implements java.awt.event.ActionListener{
    JFrame m_frame;
    XMGraph m_graph;
    XMNode m_node;

    public popupNodeShowRule_actionPerformed(JFrame frame, XMGraph graph, XMNode node){
      m_frame = frame;
      m_graph = graph;
      m_node = node;
    }

    public void actionPerformed(ActionEvent e){
	  String list= "premise^consequent^support_num^support_per^confidence";

	  //선택된 attributes를 "^"로 파싱한다.
      StringTokenizer tokened_attributes = new StringTokenizer(list, "^");
      int num_attributes = tokened_attributes.countTokens();
      String[] Attributes = new String[num_attributes];
      int i = 0;
      while(tokened_attributes.hasMoreElements()){
        Attributes[i] = (String)tokened_attributes.nextElement();
        i++;
      }

      XMCORBATable corbaTable;

      try{
	    corbaTable = new XMCORBATable(ProjectPath, ProjectName, model+"_asso_rule", GetUniqueId());
      }catch(Exception exception){
		  exception.printStackTrace();
        corbaTable = null;
      }

      corbaTable.Initialize(Attributes,50);

      showRuleDialog(m_frame, new XMTableModel(corbaTable));
      corbaTable.Finalize();
      ((XMMinerFrame)m_frame).Invalidate();
    }

  }//end class
 
  public JPopupMenu CreatePopupMenu(JFrame frame, XMGraph graph){
    JPopupMenu popupNode = new JPopupMenu();
    JMenuItem popupNodeProperties = new JMenuItem();
    JMenuItem popupNodeRename = new JMenuItem();
    JMenuItem popupNodeAddVisual = new JMenuItem();
    JMenuItem popupNodeRunAlone = new JMenuItem();
    JMenuItem popupNodeRun2Here = new JMenuItem();
    JMenuItem popupNodeShowResult = new JMenuItem();

    popupNodeProperties.setMnemonic('P');
    popupNodeProperties.setText("Properties");
    popupNodeProperties.addActionListener(new popupNodeProperties_actionPerformed(frame, graph, this));

    popupNodeRename.setMnemonic('R');
    popupNodeRename.setText("Rename");
    popupNodeRename.addActionListener(new popupNodeRename_actionPerformed(frame, graph, this));

    popupNodeRunAlone.setMnemonic('A');
    popupNodeRunAlone.setText("Run alone");
    popupNodeRunAlone.addActionListener(new popupNodeRunAlone_actionPerformed(frame, graph, this));
    popupNodeRun2Here.setMnemonic('H');
    popupNodeRun2Here.setText("Run to here");
    popupNodeRun2Here.addActionListener(new popupNodeRun2Here_actionPerformed(frame, graph, this));

    SetCORBA();
    getIsRuleComplete(ProjectName,ParameterFileName);

	if(IsExistRule.equals("true")){
      popupNodeShowResult.setMnemonic('S');
      popupNodeShowResult.setText("Show Rule");
      popupNodeShowResult.addActionListener(new popupNodeShowRule_actionPerformed(frame, graph, this));
    }

	popupNode.add(popupNodeProperties);
    popupNode.add(popupNodeRename);
    popupNode.addSeparator();
    popupNode.add(popupNodeRunAlone);
    popupNode.add(popupNodeRun2Here);
    
	if(IsExistRule.equals("true")){
      popupNode.addSeparator();
      popupNode.add(popupNodeShowResult);
    }
    return(popupNode);
  }

}