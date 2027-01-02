
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmgraph.xmmnode.xmmnodec45;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import javax.swing.tree.*;

import xmminer.xmlib.xmtable.*;
import xmminer.xmlib.xmcompute.*;
import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmlib.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMMNodeC45 extends XMMNode implements Serializable
{
  private static final Logger logger = LoggerFactory.getLogger(XMMNodeC45.class);

  // @cc:careful 저장본의 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(SPEC-20261225-open-project-guard REQ-6).
  private static final long serialVersionUID = -6932503070334165876L;


  int m_stat;
  protected static final int XMC45_TREE_BEFORE                   = 0x0000;
  protected static final int XMC45_TREE_LEARN                    = 0x0011;
  protected static final int XMC45_TREE_TEST                     = 0x0012;
  protected static final int XMC45_RULE_LEARN                    = 0x0021;
  protected static final int XMC45_RULE_TEST                     = 0x0022;  

  Point	m_pos;
  Dimension m_dim;
  boolean m_bModified;
  
  String m_name;

  Vector m_inArcs;
  Vector m_outArcs;
  
  XMGraph m_cGraph=null;
  int m_iMethodStatus;
  String ms_modelname;
  String m_sProjectName;
  String m_sProjectPass;

  boolean m_bParameterSetting;
  boolean m_bMethodSettingChaneg=true;
  // Constructors
  // Need Inheritance  // qorwrk modify
  public XMMNodeC45(int stat)
  {
    super(stat);
    m_stat = stat;
    m_bModified = false;
    //m_name= new String("untitledTree");
    m_iMethodStatus = XMC45_TREE_BEFORE;
    ms_modelname= new String("untitledModel");
    //
    m_bParameterSetting=false;

  }

  
  public String Getms_modelname()
  {
  	return ms_modelname;
  } 
  
  public void Setms_modelname(String tms_modelname)
  {
  	ms_modelname=new String(tms_modelname);
  } 
  
   
  public void Setm_bMethodSettingChaneg(boolean tm_bModified)
  {
  	m_bMethodSettingChaneg=tm_bModified;
  } 
 
  public int Getm_iMethodStatus()
  {
    if(m_bParameterSetting)
     m_iMethodStatus=m_sXMMNodeC45.Getm_iMethodStatus(m_sProjectName,ms_modelname);
    else
     m_iMethodStatus = XMC45_TREE_BEFORE;
    return  m_iMethodStatus;
  } 
 
  public boolean Getm_bParameterSetting()
  {
  	return m_bParameterSetting;
  } 
  
  public void Setm_bParameterSetting(boolean tm_bParameterSetting)
  {
  	m_bParameterSetting=tm_bParameterSetting;
  }
 
 
 
 
  // Need Implement
  /*public int OnCreate()
  {
    return(0);
  }*/

  // Need Implement
  public int OnDelete()
  {
    return(0);
  }

  // Need Implement // qorwrk modify
  public static XMGraphElement Create(int stat)
  {

    return(new XMMNodeC45(stat));

		    //XMMNodeC45 element;
		    //switch (stat & XMGEFLAG_GRAPHELEMENT)
		    //{
		    //case XMGESTAT_ARC:
		    //  element = XMArc.Create(stat);
		    //  break;
		    //case XMGESTAT_NODE:
		    //  element = XMNode.Create(stat);
		    //  break;
		    //default:
		    //  element = null;
		    //  break;
		    //}
                    //return(element != null && element.OnCreate() == 0 ? element : null);
  }


  // Need Inheritance
  // qorwrk modify
  public String toString()
  {
    return("XMMNodeC45");
  }

  // Operation
  // Need Implement
  



  // Need Implement
  public int OnConnectedFrom(JFrame frame, XMMNodeC45 element)
  {
    return(0);
  }

  // Need Implement
  public int OnConnectedTo(JFrame frame, XMMNodeC45 element)
  {
    return(0);
  }



  // Need Implement
  public int OnDisconnectedFrom(JFrame frame, XMGraphElement element)
  {
    return(0);
  }

  // Need Implement
  public int OnDisconnectedTo(JFrame frame, XMGraphElement element)
  {
    return(0);
  }

  // Paint
  // May Need Implement
  public int Paint(Graphics g)
  {
    return(0);
  }

  // CORBA
  // qorwrk modify
  //transient public xmminer.xmvbj.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45 m_sXMMNodeC45= null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-mnode-c45 REQ-1, REQ-12). 노드, 속성 창, 팝업, 실행·진행 스레드가 함께 씁니다.
  transient public xmminer.xmclient.rest.RemoteMNodeC45 m_sXMMNodeC45= null;


  // Need Implement
  // qorwrk modify
  private void SetCORBA()
  {    
	if (m_sXMMNodeC45 == null)
    {
      // Get the manager Id
      // Locate an account manager. Give the full POA name and the servant ID.
      // m_sXMMNodeC45 = xmminer.xmvbj.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45Helper.bind(XMMiner.m_orb, "/xmminer_poa", "XMMNodeC45".getBytes());
         m_sXMMNodeC45 = new xmminer.xmclient.rest.RemoteMNodeC45();
         
    }
	
  }

  public String GetText() //qorwrk modify
  {
    /*SetCORBA();
    Getm_iMethodStatus();
    String text=null;
    switch(m_iMethodStatus)
    {
      case XMC45_TREE_BEFORE:
           text=new String("Tree is Not Generated");
           break;
      case XMC45_TREE_LEARN:
           text=new String("Tree is Generated");
           break;
      case XMC45_TREE_PRUNE:
           text=new String("Pruned Tree is Generated");
           break;
      case XMC45_RULE_LEARN:
           text=new String("Rule is Generated");
           break;
      case XMC45_RULE_PRUNE:
           text=new String("Pruned Rule is Generated");
           break;
    }*/
    String text=null;
	text=XMText.get("node.c45");

    return(text);
  }
  public   String GetProjectNameC45()
  {      
      logger.debug("GetProjectNameC45 m_sProjectName ={}", m_sProjectName);
      return m_sProjectName;
  }


  public int SetSchema(XMGraph graph, XMVNode node)
  {
    return(0);
  }


  //int m_iMethodStatus;       //학습 상태를 나타내기위한 변
  
  
  // Edit
  // Need Implement

  public XMGraph GetXMGraph()
  {
    return m_cGraph;
  }

  // 지운 고정 setSize 값입니다. 대화상자 생성자가 pack() 전에 실패해도 이보다 작게 뜨지 않게 합니다(SPEC-20261223-client-ui-english-dialogs REQ-5).
  static final int LEGACY_DIALOG_WIDTH = 500;
  static final int LEGACY_DIALOG_HEIGHT = 420;

  // pack() 크기와 옛 고정 크기 중 큰 쪽을 가로·세로 따로 고릅니다. packed는 바꾸지 않습니다.
  public static Dimension atLeastLegacyDialogSize(Dimension packed)
  {
    return new Dimension(Math.max(packed.width, LEGACY_DIALOG_WIDTH), Math.max(packed.height, LEGACY_DIALOG_HEIGHT));
  }

  // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구와 반환값을 확인합니다(SPEC-20261223-client-ui-english-dialogs REQ-3).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> connectionNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("notice.initError"),
          JOptionPane.WARNING_MESSAGE);

  public int Edit(JFrame frame, XMGraph graph)
  {
    // 연결되지 않은 노드는 스키마를 읽기 전에 안내하고 끝냅니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
    if (GetInElement(0, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noInput"));
      return(XMGESTAT_EDIT_NOCHANGE);
    }

    XMNode errNode;
    if ((errNode = GetSchema(graph)) != null)
    {
      JOptionPane.showMessageDialog(frame, XMText.singleLine(XMText.format("notice.cannotGetSchema", errNode.GetName())));
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    // 저장하지 않으면 노드 값을 되돌립니다(SPEC-20261224-rest-mnode-c45 REQ-10).
    boolean previousChange = m_bMethodSettingChaneg;
    String previousProject = m_sProjectName;
    String previousPass = m_sProjectPass;
    XMGraph previousGraph = m_cGraph;
    m_bMethodSettingChaneg=false;
    m_sProjectName =new String(graph.GetProjectName());
	m_sProjectPass =new String(graph.GetDirectory());
    SetCORBA();
    logger.debug("XMGraphElement.Edit_ParameterSetting   {}", m_bParameterSetting);
    m_cGraph=graph;

    if (!showSettings(frame))
    {
      m_bMethodSettingChaneg = previousChange;
      m_sProjectName = previousProject;
      m_sProjectPass = previousPass;
      m_cGraph = previousGraph;
      return XMGESTAT_EDIT_NOCHANGE;
    }

	//System.out.println("XMGraphElement.Edit");
    //if(ParameterSetting)
    //{
    //  System.out.println("ParameterSetting");
    //
    //}
    if(m_bMethodSettingChaneg) return XMGESTAT_EDIT_CRITICALCHANGE;
    else  return XMGESTAT_EDIT_NOCHANGE;
  }

  // 속성 창을 띄우고, 설정을 저장했는지 돌려줍니다.
  // protected: headless 테스트가 창 없이 덮어씁니다(SPEC-20261224-rest-mnode-c45 AC-5).
  protected boolean showSettings(JFrame frame)
  {
    XMMNodeC45DLG m_pardlg =new XMMNodeC45DLG(frame,XMText.get("mnode.c45.title"),false,this);
    if (m_pardlg.isOpenRejected())
    {
      m_pardlg.dispose();
      connectionNotice.accept(frame, XMText.get("mnode.settingsReadFailed"));
      return false;
    }
    m_pardlg.setSize(atLeastLegacyDialogSize(m_pardlg.getSize()));
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = m_pardlg.getSize();
    if (dialogSize.height > screenSize.height)
      dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width)
      dialogSize.width = screenSize.width;
    m_pardlg.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    m_pardlg.setModal(true);
    
    m_pardlg.show();
    return m_pardlg.isSaved();
  }


  // Run
  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  transient JDialog m_dialog;
  int m_pbMin=1;
  int m_pbMax;
  // 마지막 실행의 서버 결과입니다. 0이 아니면 실패입니다(SPEC-20261224-rest-mnode-c45 REQ-9).
  transient volatile int m_serverResult;

  // Need Implement
  public JDialog CreateDialog(JFrame frame)
  {
    logger.debug("Prograss Dialog생성");
    return(new XMDialogGraphElement(frame, this, XMText.get("mnode.c45.learning"), true));//new XMDialogGraphElement(frame, this, "Graph Element", true)//);
  }

  // Need Implement
  public class ThreadProgress implements Runnable
  {
    // 지난 실행의 진행 스레드가 다음 실행의 창을 닫지 않게, 시작할 때의 실행 스레드와 창을 씁니다.
    public void run()
    {
      Thread worker = m_threadRun;
      JDialog dialog = m_dialog;
      JProgressBar progressBar = ((XMDialogGraphElement)dialog).jProgressBar1;

      int x = m_pbMin;
      int prevx = x;
      int gap = 100;
	  try
	  {
	     Thread.sleep(1000);
	  }
       catch (InterruptedException e)
	   {
	     logger.error("프로그래스 바 중 에러 발생");
	   }
      progressBar.setMinimum(m_pbMin);
      progressBar.setMaximum(m_pbMax);
      progressBar.setValue(x);
	  logger.debug("Prograss Dialog생성");
      // 서버 상태가 아니라 실행 스레드가 끝날 때까지 창을 둡니다. 진행 값을 못 읽어도 아래에서 쉽니다(REQ-9).
      while (worker.isAlive())
      {
	    try
	    {
	      x = m_sXMMNodeC45.GetPBValue();
	    }
	    catch (xmminer.xmclient.rest.XmApiException e)
	    {
	      logger.error("GetPBValue failed: {}", e.code());
	    }
		if(x>50) x=50;
		progressBar.setValue(x);
		try
		{
		  if (x == prevx && gap < 5000)
		  {
		     gap += 100;
	   	  }
		  else if (x != prevx && gap > 100)
		  {
		     gap -= 100;
		  }
	      Thread.sleep(gap);
		  logger.debug("System is Running");
	   }//try
	   catch (InterruptedException e)
	   {
	     logger.error("프로그래스 바 중 에러 발생");
	   }
	   prevx = x;
    }
	  logger.debug("System is Stop");
      dialog.dispose();
    }
  }

  // Need Implement
  public class ThreadRun implements Runnable
  {
    public void run()
    {
      try
      {
        m_sXMMNodeC45.Setm_sProjectName(m_sProjectName);
        m_sXMMNodeC45.Setms_modelname(ms_modelname);
        m_serverResult = m_sXMMNodeC45.Run();
      }
      catch (xmminer.xmclient.rest.XmApiException e)
      {
        logger.error("Run failed: {}", e.code());
      }
    }
  }

  // Need Implement
  public boolean IsRunning ()
  {
    try
    {
      return m_sXMMNodeC45.IsRunning();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      return false;
    }
  }

  // Need Implement
  public void StopRunning ()
  {
    try
    {
      m_sXMMNodeC45.StopRunning();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      logger.error("StopRunning failed: {}", e.code());
    }
  }

  // Need Implement
  public int Run(JFrame frame, XMGraph graph)
  {
    
    //File Upload
    logger.debug("FileUp");
    //FileUp(ms_modelname);
    
    
    // 설정하지 않은 노드와 지난 실행이 아직 끝나지 않은 노드는 실행하지 않습니다(SPEC-20261224-rest-mnode-c45 D-2).
    if (!m_bParameterSetting || m_sProjectName == null
        || (m_threadRun != null && m_threadRun.isAlive()))
    {
      return XMGESTAT_RUN_NORUN;
    }

	m_dialog = openProgressDialog(frame);

    // GraphElement Server
    SetCORBA();
    m_serverResult = -1;
    m_pbMin = 1;
    m_pbMax = 50;
    try
    {
      m_pbMin = m_sXMMNodeC45.GetPBMin();
      m_pbMax = m_sXMMNodeC45.GetPBMax();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      logger.error("Progress range failed: {}", e.code());
    }
    logger.debug("m_pbMin={} m_pbMax={}", m_pbMin, m_pbMax);
    // Thread
    Thread worker = new Thread(new ThreadRun());
    m_threadRun = worker;
    worker.start();
    m_threadProgress = new Thread(new ThreadProgress());
    m_threadProgress.start();

    showProgressDialog(m_dialog);

    // 진행 창을 닫아 실행이 끝나기 전에 돌아왔으면 결과를 알 수 없습니다.
    if (worker.isAlive())
    {
      return XMGESTAT_RUN_NORUN;
    }
    return m_serverResult == 0 ? XMGESTAT_RUN_SUCCESS : XMGESTAT_RUN_ERROR;
  }

  // 진행 창을 만들고 크기와 위치를 정합니다. protected: headless 테스트가 창 없는 대역을 돌려줍니다(SPEC-20261224-rest-mnode-c45 AC-4).
  protected JDialog openProgressDialog(JFrame frame)
  {
	JDialog dialog = CreateDialog(frame);//, m_sXNodeDB);
    dialog.setSize(400, 120);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = dialog.getSize();
    if (dialogSize.height > screenSize.height)
      dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width)
      dialogSize.width = screenSize.width;
    dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    return dialog;
  }

  // 모달 진행 창을 띄웁니다. 사용자가 닫거나 진행 스레드가 dispose하면 돌아옵니다.
  protected void showProgressDialog(JDialog dialog)
  {
    dialog.show();
  }

  



  // 결정 트리를 읽지 못했을 때 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구를 확인합니다(SPEC-20261224-legacy-progress-tree-ui REQ-6, D-4).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> treeReadNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("mnode.c45.decisionTree"),
          JOptionPane.WARNING_MESSAGE);

  // 팝업의 서버 조회가 실패하거나 거절됐을 때 안내를 띄우는 곳입니다(SPEC-20261224-rest-mnode-c45 REQ-10).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> serverNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("mnode.c45.decisionTree"),
          JOptionPane.WARNING_MESSAGE);

  // 서버 객체에서 트리 줄을 읽어 JTree 노드로 조립합니다. 조립 방식은 옛 Tree_JTree 그대로입니다(SPEC-20261224-legacy-progress-tree-ui REQ-5).
  static DefaultMutableTreeNode buildDecisionTree(xmminer.xmclient.rest.RemoteMNodeC45 server,
      String project, String model, String rootLabel)
  {
    // 팝업의 SetCORBA()는 이름이 빈 새 서버 객체를 만들 수 있으므로, 읽기 전에 이름을 넘깁니다.
    server.Setm_sProjectName(project);
    server.Setms_modelname(model);
    DefaultMutableTreeNode tree = new DefaultMutableTreeNode(rootLabel);
    DecisionTreeBuilder builder = new DecisionTreeBuilder();
    builder.Tree_String(server);
    builder.Tree_JTree(tree, 0, 0);
    return tree;
  }

  // counter는 재귀 호출이 함께 쓰는 위치라서 필드로 둡니다(옛 popupNodeShowTree_actionPerformed의 필드).
  private static class DecisionTreeBuilder
  {
    ViewTreeNode[] nodes;
	int counter = 0;

    private void Tree_String(xmminer.xmclient.rest.RemoteMNodeC45 m_sXMMNodeC45){
      int m_iTreeSize=0,i=0;
      m_iTreeSize = m_sXMMNodeC45.GetTreeSize();
      nodes = new ViewTreeNode[m_iTreeSize];

      for(i=0; i<m_iTreeSize;i++){
	    nodes[i] = new ViewTreeNode(m_sXMMNodeC45.GetIndentNum(i), m_sXMMNodeC45.GetTreeString(i));
		logger.debug("node {}{}", nodes[i].i, nodes[i].desc);
      }
    }

	private void Tree_JTree(DefaultMutableTreeNode tnode, int recent, int indent){
      ViewTreeNode imsi;
	  for(counter = recent; counter<nodes.length; counter++){
	    DefaultMutableTreeNode rcnode = new DefaultMutableTreeNode(nodes[counter].desc);
		imsi = nodes[counter];
//		System.out.println("\n[loop] counter: " + counter + ", recent: " + recent);
//		System.out.println("[Traverse] indent: " + nodes[counter].i + ", desc: " + nodes[counter].desc);
        if(counter<nodes.length-1&&nodes[counter+1].i > indent){
          Tree_JTree(rcnode, counter+1, nodes[counter+1].i);
        }
        if(counter<nodes.length-1&&nodes[counter+1].i < indent){
          tnode.add(rcnode);
//          System.out.println("[Adding] indent: " + imsi.i + ", desc: " + imsi.desc + "\n");
          return;
        }
        if(counter==nodes.length-1){
          tnode.add(rcnode);
//		  System.out.println("[Adding] indent: " + imsi.i + ", desc: " + imsi.desc + "\n");
		  return;
		}
        tnode.add(rcnode);
//		System.out.println("[Adding] indent: " + imsi.i + ", desc: " + imsi.desc + "\n");
	  }
	}
  }

  public class popupNodeShowTree_actionPerformed implements java.awt.event.ActionListener
  {
    JFrame m_frame;
    XMGraph m_graph;
    XMNode m_node;

    public popupNodeShowTree_actionPerformed(JFrame frame, XMGraph graph, XMNode node)
    {
      m_frame = frame;
      m_graph = graph;
      m_node = node;
    }

    public void actionPerformed(ActionEvent e){
	  DefaultMutableTreeNode tree;
	  try {
	    tree = buildDecisionTree(m_sXMMNodeC45, m_sProjectName, ms_modelname,
	        m_sProjectName + " : " + ms_modelname);
	  } catch (RuntimeException ex) {
	    // 트리를 읽지 못하면 EDT 예외 대신 안내를 띄우고 끝냅니다(SPEC-20261224-legacy-progress-tree-ui REQ-6).
	    logger.error("popupNodeShowTree_actionPerformed failed", ex);
	    treeReadNotice.accept(m_frame, XMText.get("mnode.c45.treeReadFailed"));
	    return;
	  }

      TreeDLG  tree_box = new TreeDLG(m_frame,XMText.format("mnode.c45.treeWindow", m_sProjectName),true, tree);

      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      tree_box.setSize(500,500);
      Dimension frameSize = tree_box.getSize();
      if (frameSize.height > screenSize.height) frameSize.height = screenSize.height;
      if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
      tree_box.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
      tree_box.setVisible(true);
    }
  }


  public class popupNodeShowRule_actionPerformed implements java.awt.event.ActionListener
  {
    JFrame m_frame;
    XMGraph m_graph;
    XMNode m_node;

    public popupNodeShowRule_actionPerformed(JFrame frame, XMGraph graph, XMNode node)
    {
      m_frame = frame;
      m_graph = graph;
      m_node = node;
    }

    public void actionPerformed(ActionEvent e)
    {

	  String list= "Premise^Consequent^Error";

	  //선택된 attributes를 "^"로 파싱한다.
        StringTokenizer tokened_attributes = new StringTokenizer(list, "^");
        int num_attributes = tokened_attributes.countTokens();
        String[] Attributes = new String[num_attributes];
        int i = 0;
        while(tokened_attributes.hasMoreElements()){
          Attributes[i] = (String)tokened_attributes.nextElement();
          i++;
        }

	 for (i=0; i<Attributes.length;i++ )
         logger.debug("list  = {}", Attributes[i]);

	logger.debug("Project = {}", m_sProjectName);
    logger.debug("model_rule= {}_rule", ms_modelname);

         XMCORBATable corbaTable;
         try
         {
	        corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_rule", GetUniqueId());
         }
         catch (Exception exception)
         {
           logger.error("popupNodeShowRule_actionPerformed failed", exception);
           serverNotice.accept(m_frame, XMText.get("mnode.c45.resultReadFailed"));
           return;
         }
    corbaTable.Initialize(Attributes,50);

    XMDialogTable dialog = new XMDialogTable(m_frame,XMText.get("node.data"), new XMTableModel(corbaTable),true,m_sProjectPass,m_sProjectName,GetUniqueId());
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      Dimension dialogSize = dialog.getSize();

      if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
      if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
      dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
	dialog.show();
	corbaTable.Finalize();

    }

  }//end class

public class popupNodeShowConfusion_actionPerformed implements java.awt.event.ActionListener
  {
    JFrame m_frame;
    XMGraph m_graph;
    XMNode m_node;
	int m_iStatus;

    public popupNodeShowConfusion_actionPerformed(JFrame frame, XMGraph graph, XMNode node,int MethodStatus)
    {
      m_frame = frame;
      m_graph = graph;
      m_node = node;
	  m_iStatus=MethodStatus;
    }

    public void actionPerformed(ActionEvent e)
    {

	  SetCORBA();
	  String list;
	  try
	  {
      switch(m_iStatus)
	  {

      case XMC45_TREE_LEARN:
	       m_sXMMNodeC45.Read_setFileStatus(m_sProjectName,ms_modelname+"_TLearnC");
           break;
      case XMC45_TREE_TEST:
           m_sXMMNodeC45.Read_setFileStatus(m_sProjectName,ms_modelname+"_TTestC");
		   break;
         
      case XMC45_RULE_LEARN:
           m_sXMMNodeC45.Read_setFileStatus(m_sProjectName,ms_modelname+"_RLearnC");
		   break;

      case XMC45_RULE_TEST:
           m_sXMMNodeC45.Read_setFileStatus(m_sProjectName,ms_modelname+"_RTestC");
		   break;

    }
	   
	  list=m_sXMMNodeC45.Read_getProfile("COLUMN_LIST");
	  }
	  catch (xmminer.xmclient.rest.XmApiException exception)
	  {
	    logger.error("popupNodeShowConfusion_actionPerformed failed", exception);
	    serverNotice.accept(m_frame, XMText.get("mnode.c45.resultReadFailed"));
	    return;
	  }
	  logger.debug("list={}", list);
	  //String list= "Premise^Consequent^Error";

	  //선택된 attributes를 "^"로 파싱한다.
        StringTokenizer tokened_attributes = new StringTokenizer(list, "^");
        int num_attributes = tokened_attributes.countTokens();
        String[] Attributes = new String[num_attributes];
        int i = 0;
        while(tokened_attributes.hasMoreElements()){
          Attributes[i] = (String)tokened_attributes.nextElement();
          i++;
        }

	 for (i=0; i<Attributes.length;i++ )
         logger.debug("Attributes[{}]  = {}", i, Attributes[i]);

	    logger.debug("Project = {}", m_sProjectName);
        logger.debug("model_rule= {}_rule", ms_modelname);

         XMCORBATable corbaTable;
         try
         {
	        //corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_rule", GetUniqueId());
			switch(m_iStatus)
			{
			   case XMC45_TREE_LEARN:
			       corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_TLearnC", GetUniqueId());				   
                   break;
			   case XMC45_TREE_TEST:
			       corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_TTestC", GetUniqueId());			       
				   break;
			   case XMC45_RULE_LEARN:
			       corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_RLearnC", GetUniqueId());				   
				   break;
			   case XMC45_RULE_TEST:
                   corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_RTestC", GetUniqueId());				   
		           break;
               default:
			       corbaTable = new XMCORBATable(m_sProjectPass, m_sProjectName, ms_modelname+"_TLearnC", GetUniqueId());				   
                   break;
			       
			}
         }
         catch (Exception exception)
         {
           logger.error("popupNodeShowConfusion_actionPerformed failed", exception);
           serverNotice.accept(m_frame, XMText.get("mnode.c45.resultReadFailed"));
           return;
         }
    corbaTable.Initialize(Attributes,50);

    XMDialogTable dialog = new XMDialogTable(m_frame,XMText.get("node.data"), new XMTableModel(corbaTable),true,m_sProjectPass,m_sProjectName,GetUniqueId());
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      Dimension dialogSize = dialog.getSize();

      if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
      if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
      dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
	dialog.show();
	corbaTable.Finalize();

    }

  }//end class


  // C4.5
  public JPopupMenu CreatePopupMenu(JFrame frame, XMGraph graph)
  {
    JPopupMenu popupNode = new JPopupMenu();
    JMenuItem popupNodeProperties = new JMenuItem();
    JMenuItem popupNodeRename = new JMenuItem();
    JMenuItem popupNodeAddVisual = new JMenuItem();
    JMenuItem popupNodeRunAlone = new JMenuItem();
    JMenuItem popupNodeRun2Here = new JMenuItem();
    JMenuItem popupNodeShowResult = new JMenuItem();
    JMenuItem popupNodeShowLearnConfusionMatrix = new JMenuItem();
	JMenuItem popupNodeShowTestConfusionMatrix = new JMenuItem();

    popupNodeProperties.setMnemonic('P');
    popupNodeProperties.setText(XMText.get("popup.properties"));
    popupNodeProperties.addActionListener(new popupNodeProperties_actionPerformed(frame, graph, this));
    popupNodeRename.setMnemonic('R');
    popupNodeRename.setText(XMText.get("popup.rename"));
    popupNodeRename.addActionListener(new popupNodeRename_actionPerformed(frame, graph, this));
    popupNodeAddVisual.setMnemonic('D');
    popupNodeAddVisual.setText(XMText.get("popup.addData"));
    popupNodeAddVisual.addActionListener(new popupNodeAddVisual_actionPerformed(frame, graph, this));
    popupNodeRunAlone.setMnemonic('A');
    popupNodeRunAlone.setText(XMText.get("popup.runAlone"));
    popupNodeRunAlone.addActionListener(new popupNodeRunAlone_actionPerformed(frame, graph, this));
    popupNodeRun2Here.setMnemonic('H');
    popupNodeRun2Here.setText(XMText.get("popup.runToHere"));
    popupNodeRun2Here.addActionListener(new popupNodeRun2Here_actionPerformed(frame, graph, this));
    
    SetCORBA();
    // 상태를 읽지 못하면 결과 메뉴 없이 안내만 합니다(SPEC-20261224-rest-mnode-c45 REQ-10).
    int status = XMC45_TREE_BEFORE;
    try
    {
      status = Getm_iMethodStatus();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      serverNotice.accept(frame, XMText.get("mnode.c45.statusReadFailed"));
    }

	switch(status)
    {
      case XMC45_TREE_BEFORE:
           break;
      case XMC45_TREE_LEARN:
           popupNodeShowResult.setMnemonic('S');
           popupNodeShowResult.setText(XMText.get("popup.showTree"));
		   popupNodeShowResult.addActionListener(new popupNodeShowTree_actionPerformed(frame, graph, this));
		   
		   popupNodeShowLearnConfusionMatrix.setMnemonic('L');
           popupNodeShowLearnConfusionMatrix.setText(XMText.get("popup.resultLearn"));
		   popupNodeShowLearnConfusionMatrix.addActionListener(new popupNodeShowConfusion_actionPerformed(frame, graph, this,XMC45_TREE_LEARN));		   
           break;
      case XMC45_TREE_TEST:
           popupNodeShowResult.setMnemonic('S');
           popupNodeShowResult.setText(XMText.get("popup.showTree"));
		   popupNodeShowResult.addActionListener(new popupNodeShowTree_actionPerformed(frame, graph, this));
		   
		   popupNodeShowLearnConfusionMatrix.setMnemonic('L');
           popupNodeShowLearnConfusionMatrix.setText(XMText.get("popup.resultLearn"));
		   popupNodeShowLearnConfusionMatrix.addActionListener(new popupNodeShowConfusion_actionPerformed(frame, graph, this,XMC45_TREE_LEARN));		   
		  
		   popupNodeShowTestConfusionMatrix.setMnemonic('L');
           popupNodeShowTestConfusionMatrix.setText(XMText.get("popup.resultTest"));
		   popupNodeShowTestConfusionMatrix.addActionListener(new popupNodeShowConfusion_actionPerformed(frame, graph, this,XMC45_TREE_TEST));		   
           break;
         
      case XMC45_RULE_LEARN:
           popupNodeShowResult.setMnemonic('S');
           popupNodeShowResult.setText(XMText.get("popup.showRule"));
		   popupNodeShowResult.addActionListener(new popupNodeShowRule_actionPerformed(frame, graph, this));
		   
		   popupNodeShowLearnConfusionMatrix.setMnemonic('L');
           popupNodeShowLearnConfusionMatrix.setText(XMText.get("popup.resultLearn"));
		   popupNodeShowLearnConfusionMatrix.addActionListener(new popupNodeShowConfusion_actionPerformed(frame, graph, this,XMC45_RULE_LEARN));		   
           break;

      case XMC45_RULE_TEST:
           popupNodeShowResult.setMnemonic('S');
           popupNodeShowResult.setText(XMText.get("popup.showRule"));
		   popupNodeShowResult.addActionListener(new popupNodeShowRule_actionPerformed(frame, graph, this));
		   
		   popupNodeShowLearnConfusionMatrix.setMnemonic('L');
           popupNodeShowLearnConfusionMatrix.setText(XMText.get("popup.resultLearn"));
		   popupNodeShowLearnConfusionMatrix.addActionListener(new popupNodeShowConfusion_actionPerformed(frame, graph, this,XMC45_RULE_LEARN));		   
		  
		   popupNodeShowTestConfusionMatrix.setMnemonic('L');
           popupNodeShowTestConfusionMatrix.setText(XMText.get("popup.resultTest"));
		   popupNodeShowTestConfusionMatrix.addActionListener(new popupNodeShowConfusion_actionPerformed(frame, graph, this,XMC45_RULE_TEST));		   
           break;

    }
    popupNode.add(popupNodeProperties);
    popupNode.add(popupNodeRename);
    popupNode.addSeparator();
    popupNode.add(popupNodeAddVisual);
    popupNode.addSeparator();
    popupNode.add(popupNodeRunAlone);
    popupNode.add(popupNodeRun2Here);

	switch(status)
    {
      case XMC45_TREE_BEFORE:
           break;
      case XMC45_TREE_LEARN:
           popupNode.addSeparator();
           popupNode.add(popupNodeShowResult);
		   popupNode.add(popupNodeShowLearnConfusionMatrix);

           break;
      case XMC45_TREE_TEST:
	       popupNode.addSeparator();
           popupNode.add(popupNodeShowResult);
		   popupNode.add(popupNodeShowLearnConfusionMatrix);
		   popupNode.add(popupNodeShowTestConfusionMatrix);
           break;

      case XMC45_RULE_LEARN:
           popupNode.addSeparator();
           popupNode.add(popupNodeShowResult);
		   popupNode.add(popupNodeShowLearnConfusionMatrix);
           break;
  	  case XMC45_RULE_TEST:
	       popupNode.addSeparator();
           popupNode.add(popupNodeShowResult);
		   popupNode.add(popupNodeShowLearnConfusionMatrix);
		   popupNode.add(popupNodeShowTestConfusionMatrix);
           break;
    }
    return(popupNode);
  }
  
  private static class ViewTreeNode{
    public int i;
	public String desc;
	public ViewTreeNode(int ri, String rdesc){
	  i = ri;
	  desc = rdesc;
	}
  }

////////////////////////////////////////////////////////////////////////////////////////////////
//End of class
////////////////////////////////////////////////////////////////////////////////////////////////
}
