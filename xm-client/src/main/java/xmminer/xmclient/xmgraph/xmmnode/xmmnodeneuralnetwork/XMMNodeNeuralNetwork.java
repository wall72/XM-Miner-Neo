/////////****************8수정*********///////
package xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork;
////////**************수정***************////

import javax.swing.*;
import java.io.*;
import java.util.*;
import java.awt.*;
import java.awt.event.*;

////////***********삽입************//
import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.*;
///////////********삽입***************///
import xmminer.xmlib.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

///***********수정**********************************///
public class XMMNodeNeuralNetwork extends XMMNode implements Serializable
////*****************수정************************///
{
  private static final Logger logger = LoggerFactory.getLogger(XMMNodeNeuralNetwork.class);

  // @cc:careful 저장본의 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(SPEC-20261225-open-project-guard REQ-6).
  private static final long serialVersionUID = 6702440813465259158L;
  public  String m_Projectpath;
  public  String ProjectName ; 
  public  String MetaFileName ;
  public  String next_node;
  public  String ParameterFileName ; 
  public  boolean bEdit;

/////////////
 public boolean bSaved = false;
 
 String m_InArcList[];
 String m_OutArcList[];
 String m_InArcName[];
 String m_OutArcName[];

 public String ms_networkname= new String("untitledNetwork");//NETWORK NAME

 public boolean MethodLearn =true; // True :Learn, False :
 public boolean MethodTest =false; // True :Test, False :

 public String m_sSelectedLearnData=null;
 public String m_sSelectedLearnOutput=null;

  //TEST DATA INOUT SELECTION
  String m_sSelectedTestData=null;
  String m_sSelectedTestOutput=null;
  
  //*******************************
  //PARAMETER SETTING(전략)
  //*******************************
  double m_ErrorCriteria=0.100000;
  int m_EndingEpoch=1000;

  double m_LearningRate=0.500000;
  double m_MomentumRate=0.900000;

  //*******************************
  //PARAMETER SETTING(토폴로지)
  //*******************************
  String [] m_HiddenNode = {"2","2","2"};
  int   m_HiddenNodeNum = 2;
  int   m_HiddenLayerNum = 1;
  //*******************************
  //COLUMN SELECTION
  //*******************************
	Vector InputColumnList   = new  Vector();
	Vector OutputColumnList  = new  Vector();
	Vector InputColumnType   = new  Vector();
	Vector OutputColumnType  = new  Vector();
	Vector InputTransMethod  = new  Vector();
    Vector OutputTransMethod = new  Vector();
//////////

 // Constructors
  public XMMNodeNeuralNetwork(int stat)   ///***********수정
  {
    super(stat);
	bEdit = false;
  }

  public int OnDelete(){
    return (0);
  }

  public int OnCreate(){
    return (0);
  }

  public static XMGraphElement Create(int stat)
  {
    return(new XMMNodeNeuralNetwork(stat));   ///***********수정
  }

  
  public String toString()
  {
    return("Neural network");
  }

  public String GetText()
  {
    return(XMText.get("node.neuralNetwork"));
  }

  // Operation
  public int OnConnectedFrom(JFrame frame,XMGraph graph, XMGraphElement element)
  { 
    int err;
    if ((err = super.OnConnectedFrom(frame, graph, element)) != 0)
    {
      return(err);
    }

    // chkeck validity of connectin from the 'element'
    if (GetInCount(graph) >= 2)   // maximumn in = 1
    {
      return(-1);
    }
        return (0);
  }

  public int OnConnectedTo(JFrame frame, XMGraph graph,XMGraphElement element)
  {

    int err;
    if ((err = super.OnConnectedTo(frame, graph, element)) != 0)
    {
      return(err);
    }

    // chkeck validity of connectin to the 'element'
    if (GetOutCount(graph) >= 2)  // maximumn out = 1
    {
        return(-1);
    }

    return(0);

  }

  // Need Implement
  public int OnDisconnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element)
  {
      return(0);
  }

  // Need Implement
  public int OnDisconnectedTo(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    return(0);
  }

public int SetSchema(XMGraph graph)
{  
    XMVNode inNode;
    if ((inNode = (XMVNode)GetInElement(0, graph)) == null)
    {
      logger.warn("Input node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    XMVNode outNode;
    if ((outNode = (XMVNode)GetOutElement(0, graph)) == null)
    {
      logger.warn("Output node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }

    return(0);
 }

public void setParameterName(String filename,boolean bCheck,String modelName)
{
    ParameterFileName = filename;
	bEdit = bCheck;
	ms_networkname = modelName;
	return;
}


  //CORBA       ///***************수정**************///////
    //transient xmminer.xmvbj.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork m_sMNodeNeuralNetwork = null;
    // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-mnode-neural REQ-1, REQ-12). 노드, 대화상자, 진행 창이 함께 씁니다.
    transient xmminer.xmclient.rest.RemoteMNodeNeuralNetwork m_sMNodeNeuralNetwork = null;

    private void SetCORBA(){
      if (m_sMNodeNeuralNetwork == null)
      {
        // Get the manager Id
        // Locate an account manager. Give the full POA name and the servant ID.
        //m_sMNodeNeuralNetwork = xmminer.xmvbj.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetworkHelper.bind(XMMiner.m_orb,"/xmminer_poa","XMMNodeNeuralNetwork".getBytes());
        m_sMNodeNeuralNetwork = new xmminer.xmclient.rest.RemoteMNodeNeuralNetwork();
	  }
    }


 public int getInArcList(XMGraph graph)
 { 
   int InputArcNum = 0;
   InputArcNum = GetInCount(graph);
   XMNode xmnode;
   String temp = new String();

   if(InputArcNum<=0)
   {  logger.warn("입력 노드가 없습니다.");
	   return -1;
   }
   else
   {
     m_InArcList = new String[InputArcNum];
	 m_InArcName = new String[InputArcNum];
	 for(int i=0;i<InputArcNum;i++)
	 { 
	   temp = "arc"+GetInElement(i,graph).GetUniqueId();
       m_InArcName[i] = new String(temp);  
	   
	   xmnode = (XMNode)GetInElement(i,graph); 
 	   m_InArcList[i] = xmnode.GetName();
	 }
    }      

  return (1);
 }

public int getOutArcList(XMGraph graph)
{  int OutArcNum=0;
   OutArcNum = GetOutCount(graph);
   XMNode xmnode;
   String temp = new String();
   if (OutArcNum<=0)
   {  logger.warn("출력 노드가 없습니다.");
     return -1;
   }
    else
   {
     m_OutArcList = new String[OutArcNum];
     m_OutArcName = new String[OutArcNum];
	 for(int i=0;i<OutArcNum;i++)
	 { 
	   temp = "arc"+GetOutElement(i,graph).GetUniqueId();
       m_OutArcName[i] = new String(temp);   
	   xmnode = (XMNode)GetOutElement(i,graph); 
	   m_OutArcList[i] = xmnode.GetName();
	 }
    }
  return (1);
}

 // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구와 반환값을 확인합니다(SPEC-20261223-client-ui-english-dialogs REQ-3).
 // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
 public static java.util.function.BiConsumer<JFrame, String> connectionNotice =
     (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("notice.initError"),
         JOptionPane.WARNING_MESSAGE);

 // 지운 고정 setSize 값입니다. 대화상자 생성자가 pack() 전에 실패해도 이보다 작게 뜨지 않게 합니다(SPEC-20261223-client-ui-english-dialogs REQ-5).
 static final int LEGACY_DIALOG_WIDTH = 500;
 static final int LEGACY_DIALOG_HEIGHT = 460;

 // pack() 크기와 옛 고정 크기 중 큰 쪽을 가로·세로 따로 고릅니다. packed는 바꾸지 않습니다.
 public static Dimension atLeastLegacyDialogSize(Dimension packed)
 {
    return new Dimension(Math.max(packed.width, LEGACY_DIALOG_WIDTH), Math.max(packed.height, LEGACY_DIALOG_HEIGHT));
 }

 public int Edit(JFrame frame, XMGraph graph)
 {
    // 연결되지 않은 노드는 스키마를 읽기 전에 안내하고 끝냅니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
    if (GetInElement(0, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noInput"));
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    if (GetOutElement(0, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noOutput"));
      return(XMGESTAT_EDIT_NOCHANGE);
    }

    XMNode errNode;
    if ((errNode = GetSchema(graph)) != null)
    {
      JOptionPane.showMessageDialog(frame, XMText.singleLine(XMText.format("notice.cannotGetSchema", errNode.GetName())));
      return(XMGESTAT_EDIT_NOCHANGE);
    }

	String oldMetaFileName = MetaFileName;
	String oldProjectName = ProjectName;
	String oldProjectpath = m_Projectpath;
	String oldNextNode = next_node;
	String[] oldInArcList = m_InArcList;
	String[] oldInArcName = m_InArcName;
	String[] oldOutArcList = m_OutArcList;
	String[] oldOutArcName = m_OutArcName;

	MetaFileName =  "arc"+GetInElement(0, graph).GetUniqueId();
    ProjectName = graph.GetProjectName();
	m_Projectpath = graph.GetDirectory();
    next_node =  "arc"+GetOutElement(0, graph).GetUniqueId();

	getInArcList(graph);
	getOutArcList(graph);

		SetCORBA();
       if (showSettings(frame))
       {
         return(XMGESTAT_EDIT_CRITICALCHANGE);
       }
       // 저장하지 않았으면 위에서 그래프를 읽어 바꾼 값도 되돌립니다(SPEC-20261224-rest-mnode-neural REQ-10, D-4).
       MetaFileName = oldMetaFileName;
       ProjectName = oldProjectName;
       m_Projectpath = oldProjectpath;
       next_node = oldNextNode;
       m_InArcList = oldInArcList;
       m_InArcName = oldInArcName;
       m_OutArcList = oldOutArcList;
       m_OutArcName = oldOutArcName;
       return(XMGESTAT_EDIT_NOCHANGE);
  }

  // 속성 대화상자를 띄우고, 설정을 저장했는지 돌려줍니다.
  // protected: headless 테스트가 창 없이 결과만 정하게 덮어씁니다(SPEC-20261224-rest-mnode-neural AC-5).
  protected boolean showSettings(JFrame frame)
  {
		XMMNodeNeuralDialog inputdlg = new XMMNodeNeuralDialog(frame,XMText.get("mnode.nn.title"),true,this);
		// 서버가 열 때의 조회를 거절했거나 닿지 않으면 창을 띄우지 않습니다. 저장 값은 그대로입니다(REQ-10).
		if (inputdlg.isOpenRejected())
		{
		  inputdlg.dispose();
		  connectionNotice.accept(frame, XMText.get("mnode.settingsReadFailed"));
		  return false;
		}
		inputdlg.setSize(atLeastLegacyDialogSize(inputdlg.getSize()));
	    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        Dimension dialogSize = inputdlg.getSize();

        if (dialogSize.height > screenSize.height)
           dialogSize.height = screenSize.height;
       if (dialogSize.width > screenSize.width)
          dialogSize.width = screenSize.width;
          inputdlg.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);

  	   inputdlg.show();
       return inputdlg.isSaved();
  }

  // Run


  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  transient JDialog m_dialog;
  int m_pbMin;
  int m_pbMax;

  public JDialog CreateDialog(JFrame frame)
  {
   return(new NeuralProBar(frame, this, XMText.get("mnode.nn.learning"), true));
  }


  public class ThreadProgress implements Runnable {
    public void run(){
    JProgressBar progressBar = ((NeuralProBar)m_dialog).jProgressBar1;

        int x = m_pbMin;
        int prevx = x;
        int gap = 100;
		float preTSS = 0.0f;
		float TSS = 0.0f;

        progressBar.setMinimum(m_pbMin);
        progressBar.setMaximum(m_pbMax);
        progressBar.setValue(x);
        // 원격 실행이 아직 시작하지 않았거나 조회가 실패해도 창은 실행 스레드가 끝날 때까지 남습니다(REQ-11).
        while(isRunThreadAlive()){
            try {
              x = m_sMNodeNeuralNetwork.GetPBValue();
              progressBar.setValue(x);
              TSS = m_sMNodeNeuralNetwork.GetTSSValue();
              logger.debug("TSS = {}", TSS);
              if(TSS != preTSS)
              {
                ((NeuralProBar)m_dialog).setList(TSS);
                preTSS = TSS;
              }
            }
            catch (xmminer.xmclient.rest.XmApiException e){
              // 이번 값은 건너뛰고 아래에서 쉰 뒤 다시 묻습니다.
            }
            try {
                if (x == prevx && gap < 5000) {
                    gap += 100;
                }
                else if (x != prevx && gap > 100) {
                    gap -= 100;
                }
                Thread.sleep(gap);
            }
            catch (InterruptedException e){
            }
            prevx = x;
        }
        m_dialog.dispose();
    }
  }

  //Need Implement
  // 실행 스레드가 받은 서버 Run() 반환값입니다. 스레드가 값을 주지 못하고 끝나면 -1(실패)로 남습니다
  // (SPEC-20261224-model-node-defects REQ-7).
  transient volatile int m_serverResult = -1;

  public class ThreadRun implements Runnable{
    public void run() {
        try {
          m_serverResult = m_sMNodeNeuralNetwork.Run();
        }
        catch (xmminer.xmclient.rest.XmApiException e) {
          m_serverResult = -1;
        }
    }
  }

  private boolean isRunThreadAlive()
  {
    Thread run = m_threadRun;
    return run != null && run.isAlive();
  }

  // 서버 Run() 반환값을 노드 Run 상태로 바꿉니다. 0만 성공입니다(SPEC-20261224-model-node-defects REQ-7, D-5).
  static int runStatus(int serverResult)
  {
    return serverResult == 0 ? XMGESTAT_RUN_SUCCESS : XMGESTAT_RUN_ERROR;
  }

  // 진행 창 X를 눌렀을 때 창을 닫을지 정합니다. 실행 중이면 닫지 않고 중지만 요청하고, 실행이 이미
  // 끝났으면 창을 닫습니다(SPEC-20261224-model-node-defects REQ-10, REQ-12, D-10).
  static boolean shouldCloseOnX(boolean running)
  {
    return !running;
  }

  // 진행 창 X 리스너입니다. running이 참이면 stop만, 거짓이면 close만 부릅니다(판단은 shouldCloseOnX)
  // (SPEC-20261224-model-node-defects REQ-10, REQ-12, D-10).
  static java.awt.event.WindowListener closeHandler(java.util.function.BooleanSupplier running, Runnable stop, Runnable close)
  {
    return new WindowAdapter() {
      public void windowClosing(WindowEvent e) {
        if (shouldCloseOnX(running.getAsBoolean()))
          close.run();
        else
          stop.run();
      }
    };
  }

  public boolean IsRunning () {
    return (m_sMNodeNeuralNetwork.IsRunning());
  }

  public void StopRunning(){
    m_sMNodeNeuralNetwork.StopRunning();
  }

  // Need Implement
  public int Run(JFrame frame, XMGraph graph)
  {
	    if (!bEdit)
	    {  logger.warn("파라미터 세팅을 하지 않았습니다.!");
           return 1;  		  
	    }
	    
	    SetCORBA();
    try
    {
      m_sMNodeNeuralNetwork.setParameterFileName(ParameterFileName);
      m_sMNodeNeuralNetwork.setProjectName(ProjectName,next_node);
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      return XMGESTAT_RUN_ERROR;
    }
////////////////////////////파일 전송 끝/////////////////////

    m_sMNodeNeuralNetwork.clearStopRequested();
    m_serverResult = -1;
    if (!showProgress(frame))
    {
      return XMGESTAT_RUN_ERROR;
    }
    // 레거시는 중지해도 0을 돌려줍니다. 중지한 학습은 "실행 안 함"입니다(SPEC-20261224-rest-mnode-neural D-2).
    if (m_serverResult == 0 && m_sMNodeNeuralNetwork.stopRequested())
    {
      return XMGESTAT_RUN_NORUN;
    }
	return runStatus(m_serverResult);
  }

  // 진행 창 X 리스너입니다(SPEC-20261224-rest-mnode-neural REQ-11).
  protected java.awt.event.WindowListener progressCloseHandler(Runnable close)
  {
    // 원격 실행이 시작하기 전에도 닫지 않게 실행 스레드로 판단합니다(REQ-11).
    Runnable stop = () -> {
      try
      {
        StopRunning();
      }
      catch (xmminer.xmclient.rest.XmApiException e)
      {
        logger.error("Cannot stop the training on the server.");
      }
    };
    return closeHandler(this::isRunThreadAlive, stop, close);
  }

  // 진행 창을 만들고 실행·진행 스레드를 돌린 뒤 실행 스레드를 기다립니다. 기다리다 인터럽트되면 false입니다.
  // protected: headless 테스트가 창 없이 ThreadRun만 돌리게 덮어씁니다(SPEC-20261224-rest-mnode-neural AC-4).
  protected boolean showProgress(JFrame frame)
  {
	// Dialog

	m_dialog = CreateDialog(frame);//, m_sXNodeDB);
    // 창 닫기(X)는 창을 숨기지 않고 취소 버튼처럼 서버 학습에 중지를 요청합니다. 창은 학습이 멈춘 뒤
    // ThreadProgress가 닫습니다(SPEC-20261224-model-node-defects REQ-10, D-8).
    // @cc:careful 서버가 m_dialog.show() 전에 끝나면 ThreadProgress의 dispose가 먼저 지나가 창이 남으므로,
    // 실행이 끝난 뒤의 X는 창을 닫습니다(REQ-12, D-10: 실행 스레드 생존으로 판단).
    m_dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
    m_dialog.addWindowListener(progressCloseHandler(m_dialog::dispose));
    m_dialog.setSize(400, 150);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = m_dialog.getSize();
    if (dialogSize.height > screenSize.height)
      dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width)
      dialogSize.width = screenSize.width;
    m_dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);

    // GraphElement Server
    SetCORBA();
    // 진행 범위를 못 읽어도 실행은 합니다. 서버는 실행 전에 범위를 스스로 갱신합니다.
    m_pbMin = 0;
    m_pbMax = 100;
    try
    {
      m_pbMin = m_sMNodeNeuralNetwork.GetPBMin();
      m_pbMax = m_sMNodeNeuralNetwork.GetPBMax();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      logger.error("Cannot read the progress range from the server.");
    }

    // Thread
    if (m_threadRun == null || !m_threadRun.isAlive())
    {
      m_serverResult = -1;
      m_threadRun = new Thread(new ThreadRun());
      m_threadRun.start();
    }
    if (m_threadProgress == null || !m_threadProgress.isAlive())
    {
      m_threadProgress = new Thread(new ThreadProgress());
      m_threadProgress.start();
    }

    m_dialog.show();

    // 진행 창이 닫힌 뒤 실행 스레드를 기다려 서버 결과를 돌려줍니다. 0이 아니면 XMMinerFrame.ShowRunError가
    // "Running error at <노드 이름>." 안내를 띄웁니다(SPEC-20261224-model-node-defects REQ-7, D-5).
    // @cc:careful 진행 창은 서버가 m_bAlive를 내린 뒤 닫히므로 보통 바로 끝납니다. 창 닫기(X)는 중지 요청이므로
    // (REQ-10) 서버가 KeepRunning()을 다시 볼 때까지만 EDT가 여기서 기다립니다.
    try
    {
      m_threadRun.join();
    }
    catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();
      return false;
    }
    return true;
  }

}