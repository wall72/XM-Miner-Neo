
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.io.*;
import java.util.*;

import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMMNodeRegression extends XMMNode implements Serializable
{
  // @cc:careful 옛 저장본에 든 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(ProjectClassSerialVersionTest).
  private static final long serialVersionUID = 4616383195945006026L;
  private static final Logger logger = LoggerFactory.getLogger(XMMNodeRegression.class);

  // Constructors
  public XMMNodeRegression(int stat)
  {
    super(stat);
  }

  public int OnCreate()
  {
    //System.out.println("XMMNodeRegression.OnCreate");
    return(0);
  }

  public int OnDelete()
  {
    //System.out.println("XMMNodeRegression.OnDelete");
    return(0);
  }

  public static XMGraphElement Create(int stat)
  {
    return(new XMMNodeRegression(stat));
  }

  public boolean FillInitialContent(XMGraph graph)
  {
    if (!super.FillInitialContent(graph))
    {
      return(false);
    }

    return(true);
  }

  // Serialize
  /*
  private void writeObject(ObjectOutputStream out) throws IOException
  {
  }

  private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException
  {
  }
  */

  public String toString()
  {
    return("XMMNodeRegression");
  }

  // Operation
  public String GetText()
  {
    return(XMText.get("node.regression"));
  }

  public int OnConnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    //System.out.println("XMMNodeRegression.OnConnectedFrom");
    if (GetInCount(graph) <= 1)
    {
      return(0);
    }
    else
    {
      JOptionPane.showMessageDialog(frame, XMText.get("mnode.oneInputOnly"), XMText.get("mnode.error"),
          JOptionPane.WARNING_MESSAGE);
      return(-1);
    }
  }

  public int OnConnectedTo(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    //System.out.println("XMMNodeRegression.OnConnectedTo");
    if (GetOutCount(graph) <= 1)
    {
      return(0);
    }
    else
    {
      JOptionPane.showMessageDialog(frame, XMText.get("mnode.oneOutputOnly"), XMText.get("mnode.error"),
          JOptionPane.WARNING_MESSAGE);
      return(-1);
    }
  }

  public int OnDisconnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    //System.out.println("XMMNodeRegression.OnDisconnectedFrom");
    return(0);
  }

  public int OnDisconnectedTo(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    //System.out.println("XMMNodeRegression.OnDisconnectedTo");
    return(0);
  }

  // Popup Menu
  class popupNodeShowResult_actionPerformed implements java.awt.event.ActionListener
  {
    JFrame m_frame;
    XMGraph m_graph;
    XMMNodeRegression m_node;

    public popupNodeShowResult_actionPerformed(JFrame frame, XMGraph graph, XMMNodeRegression node)
    {
      m_frame = frame;
      m_graph = graph;
      m_node = node;
    }

    public void actionPerformed(ActionEvent e)
    {
      if (m_graph != null && m_node != null && m_node.m_retRun == XMGraphElement.XMGESTAT_RUN_SUCCESS)
      {
	JDialog dialog = new XMDialogShowMNodeRegression(m_frame, XMText.get("mnode.reg.resultTitle"), m_graph, m_node, true);
	//dialog.setSize(700, 500);
	Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
	Dimension dialogSize = dialog.getSize();
	if (dialogSize.height > screenSize.height)
	dialogSize.height = screenSize.height;
	if (dialogSize.width > screenSize.width)
	dialogSize.width = screenSize.width;
	dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
	dialog.show();
        ((XMMinerFrame)m_frame).Invalidate();
      }
    }
  }

  public JPopupMenu CreatePopupMenu(JFrame frame, XMGraph graph)
  {
    JPopupMenu popupNode = new JPopupMenu();
    JMenuItem popupNodeProperties = new JMenuItem();
    JMenuItem popupNodeRename = new JMenuItem();
    JMenuItem popupNodeAddVisual = new JMenuItem();
    JMenuItem popupNodeRunAlone = new JMenuItem();
    JMenuItem popupNodeRun2Here = new JMenuItem();
    JMenuItem popupNodeShowResult = new JMenuItem();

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
    popupNodeShowResult.setMnemonic('S');
    popupNodeShowResult.setText(XMText.get("popup.showResult"));
    popupNodeShowResult.addActionListener(new popupNodeShowResult_actionPerformed(frame, graph, this));

    popupNode.add(popupNodeProperties);
    popupNode.add(popupNodeRename);
    popupNode.addSeparator();
    popupNode.add(popupNodeAddVisual);
    popupNode.addSeparator();
    popupNode.add(popupNodeRunAlone);
    popupNode.add(popupNodeRun2Here);
    popupNode.addSeparator();
    popupNode.add(popupNodeShowResult);

    return(popupNode);
  }

  // CORBA
  //transient xmminer.xmvbj.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression m_sMNodeRegression = null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-mnode-regression REQ-1, REQ-12). 노드, 대화상자, 진행 창이 함께 씁니다.
  transient xmminer.xmclient.rest.RemoteMNodeRegression m_sMNodeRegression = null;

  private void SetCORBA()
  {
    if (m_sMNodeRegression == null)
    {
      // Get the manager Id
      // Locate an account manager. Give the full POA name and the servant ID.
        //m_sMNodeRegression = xmminer.xmvbj.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegressionHelper.bind(XMMiner.m_orb, "/xmminer_poa", "XMMNodeRegression".getBytes());
        m_sMNodeRegression = new xmminer.xmclient.rest.RemoteMNodeRegression();
    }
  }

  // Schema
  public int SetSchema(XMGraph graph)
  {
    if (m_y == null || m_x == null)
    {
      return(1);
    }
    try
    {
      // DialogVNode CORBA Server
      SetCORBA();
    }
    catch (Exception exception)
    {
      return(1);
    }

    String projectName = graph.GetProjectName();
    XMVNode inNode;
    if ((inNode = (XMVNode)GetInElement(0, graph)) == null)
    {
      logger.warn("Input node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    String metaFilename = inNode.GetMetaFilename();
    XMVNode outNode;
    if ((outNode = (XMVNode)GetOutElement(0, graph)) == null)
    {
      logger.warn("Output node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    String nextMetaFilename = outNode.GetMetaFilename();

    m_sMNodeRegression.Initialize(projectName, metaFilename);
    try
    {
      int ret = m_sMNodeRegression.SetSchema(nextMetaFilename, m_y, m_x, m_bIntercept);
      m_sMNodeRegression.Finalize();
      return(ret);
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      // 거절되거나 닿지 않은 스키마는 성공이 아닙니다(SPEC-20261224-rest-mnode-regression REQ-9).
      logger.error("SetSchema failed: {}", e.code());
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
  }

  // Edit
  public String m_y = null;
  public String m_x[] = null;
  public boolean m_bIntercept = true;

  transient public boolean m_bEditOK = false;

  // 지운 고정 setSize 값입니다. 대화상자 생성자가 pack() 전에 실패해도 이보다 작게 뜨지 않게 합니다(SPEC-20261223-client-ui-english-dialogs REQ-5).
  static final int LEGACY_DIALOG_WIDTH = 500;
  static final int LEGACY_DIALOG_HEIGHT = 400;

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
    // 연결됐지만 앞 노드를 실행하지 않은 경우는 아래 catch의 "Data was not prepared."가 그대로 맡습니다.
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
    // MNodeRegression Server
    // 지난 확인 값이 남으면 X로 닫아도 "변경"이 되므로 열 때마다 지웁니다(REQ-11).
    m_bEditOK = false;
    String previousY = m_y;
    String previousX[] = m_x;
    boolean previousIntercept = m_bIntercept;
    try
    {
      showSettings(frame, graph);
    }
    catch (Exception e)
    {
      logger.error("Edit failed", e);
      showNotice(frame, XMText.get("notice.dataNotPrepared"));
    }
    if (!m_bEditOK)
    {
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    // 설정이 바뀌면 지난 결과를 버립니다(REQ-10, D-2). 남기면 Show Result가 지난 계수를 새 변수에 붙입니다.
    if (!java.util.Objects.equals(previousY, m_y) || !java.util.Arrays.equals(previousX, m_x)
        || previousIntercept != m_bIntercept)
    {
      m_retRun = XMGraphElement.XMGESTAT_RUN_NORUN;
      m_b = null;
      SetStatRun(XMGraphElement.XMGESTAT_RUN_NORUN);
    }
    return(XMGESTAT_EDIT_CRITICALCHANGE);
  }

  // 속성 창을 띄웁니다. protected: headless 테스트가 창 없는 대역으로 덮어씁니다(SPEC-20261224-rest-mnode-regression AC-4).
  protected void showSettings(JFrame frame, XMGraph graph) throws Exception
  {
    JDialog dialog = new XMDialogEditMNodeRegression(frame, XMText.get("mnode.reg.title"), graph, this, true);
    dialog.setSize(atLeastLegacyDialogSize(dialog.getSize()));
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = dialog.getSize();
    if (dialogSize.height > screenSize.height)
      dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width)
      dialogSize.width = screenSize.width;
    dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    dialog.show();
  }

  protected void showNotice(JFrame frame, String message)
  {
    JOptionPane.showMessageDialog(frame, message);
  }

  // Run
  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  transient JDialog m_dialog;
  transient boolean m_bStopped;
  public int m_retRun = XMGraphElement.XMGESTAT_RUN_NORUN;

  public String m_nextMetaFilename;

  public double m_b[];
  public double m_yy;
  public double m_bxy;
  public int m_df;

  public JDialog CreateDialog(JFrame frame)
  {
    //System.out.println("XMMNodeRegression.CreateDialog");
    return(new XMDialogMNodeRegression(frame, this, XMText.get("mnode.reg.progressTitle"), true));
  }

  public class ThreadProgress implements Runnable
  {
    // 지난 실행의 진행 스레드가 다음 실행의 창을 닫지 않게, 시작할 때의 실행 스레드와 창을 씁니다.
    public void run()
    {
      Thread worker = m_threadRun;
      XMDialogMNodeRegression dialog = (XMDialogMNodeRegression)m_dialog;
      int x, prevx, gap, pbMin = 1, pbMax = 100;

      // 서버는 첫 실행이 InitializeRunning을 부르기 전에는 범위 0~0을 돌려줍니다.
      try
      {
        int min = m_sMNodeRegression.GetPBMin();
        int max = m_sMNodeRegression.GetPBMax();
        if (max > min)
        {
          pbMin = min;
          pbMax = max;
        }
      }
      catch (xmminer.xmclient.rest.XmApiException e)
      {
        logger.error("Progress range failed: {}", e.code());
      }
      dialog.initProgress(pbMin, pbMax);
      dialog.setProgress(pbMin, XMText.get("lib.starting"));
      // 서버 상태가 아니라 실행 스레드가 끝날 때까지 창을 둡니다(REQ-7). 진행 값을 못 읽어도 아래에서 쉽니다.
      for (x = prevx = pbMin, gap = 100; worker.isAlive(); prevx = x)
      {
        try
        {
          x = m_sMNodeRegression.GetPBValue();
          dialog.setProgress(x, m_sMNodeRegression.GetPBDescription());
        }
        catch (xmminer.xmclient.rest.XmApiException e)
        {
          logger.error("Progress failed: {}", e.code());
        }
        if (x == prevx && gap < 5000)
        {
          gap += 100;
        }
        else if (x != prevx && gap > 100)
        {
          gap -= 100;
        }
        try
        {
          Thread.sleep(gap);
        }
        catch (InterruptedException e)
        {
        }
      }
      // 모달 창이 뜨기 전에 실행이 끝나면 여기서 바로 닫은 창이 다시 떠서 남습니다. 이벤트 스레드에 맡기면
      // 창이 뜬 뒤에 닫힙니다.
      SwingUtilities.invokeLater(dialog::dispose);
    }
  }

  // 실행 스레드가 받은 서버 Run() 반환값입니다. 스레드가 값을 주지 못하고 끝나면 실패로 남습니다.
  transient volatile int m_serverResult;

  // 노드 상태는 여기서 쓰지 않습니다. 창을 닫은 뒤에 끝난 실행이 노드를 성공으로 만들지 않게 합니다(REQ-6).
  public class ThreadRun implements Runnable
  {
    public void run()
    {
      try
      {
        m_serverResult = m_sMNodeRegression.Run(m_nextMetaFilename, m_y, m_x, m_bIntercept);
      }
      catch (xmminer.xmclient.rest.XmApiException e)
      {
        logger.error("Run failed: {}", e.code());
      }
    }
  }

  public boolean IsRunning ()
  {
    try
    {
      return(m_sMNodeRegression.IsRunning());
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      return(false);
    }
  }

  public void StopRunning ()
  {
    m_bStopped = true;
    try
    {
      m_sMNodeRegression.StopRunning();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      logger.error("StopRunning failed: {}", e.code());
    }
  }

  public int Run(JFrame frame, XMGraph graph)
  {
    if (m_y == null || m_x == null)
    {
      showNotice(frame, XMText.get("mnode.reg.variablesYX"));
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }

    // 진행 창을 닫은 앞선 실행이 아직 돌면 새로 시작하지 않습니다(REQ-6).
    if (m_threadRun != null && m_threadRun.isAlive())
    {
      return(XMGraphElement.XMGESTAT_RUN_NORUN);
    }

    // Global Parameters
    m_bStopped = false;
    m_retRun = XMGraphElement.XMGESTAT_RUN_NORUN;
    m_b = null;

    try
    {
      // DialogVNode CORBA Server
      SetCORBA();
    }
    catch (Exception exception)
    {
      JOptionPane.showMessageDialog(frame, XMText.get("notice.dataNotPrepared"));
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }

    String projectName = graph.GetProjectName();
    XMVNode inNode;
    if ((inNode = (XMVNode)GetInElement(0, graph)) == null)
    {
      logger.warn("Input node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    String metaFilename = inNode.GetMetaFilename();
    XMVNode outNode;
    if ((outNode = (XMVNode)GetOutElement(0, graph)) == null)
    {
      showNotice(frame, XMText.get("mnode.reg.outputNotDefined"));
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    m_nextMetaFilename = outNode.GetMetaFilename();

    m_sMNodeRegression.Initialize(projectName, metaFilename);
    m_sMNodeRegression.InitializeRunning();

    // Dialog
    m_dialog = openProgressDialog(frame);

    // Thread
    m_serverResult = XMGraphElement.XMGESTAT_RUN_ERROR;
    Thread worker = new Thread(new ThreadRun());
    m_threadRun = worker;
    worker.start();
    m_threadProgress = new Thread(new ThreadProgress());
    m_threadProgress.start();

    showProgressDialog(m_dialog);

    // 진행 창을 닫아 실행이 끝나기 전에 돌아왔으면 "실행 안 함"입니다(D-3).
    if (worker.isAlive())
    {
      return(XMGraphElement.XMGESTAT_RUN_NORUN);
    }

    int result = m_serverResult;
    // 결과 행을 쓰는 중의 중지는 레거시가 보지 않아 성공이 옵니다. 중지한 실행은 "실행 안 함"입니다(REQ-6).
    if (result == XMGraphElement.XMGESTAT_RUN_SUCCESS && m_sMNodeRegression.stopRequested())
    {
      result = XMGraphElement.XMGESTAT_RUN_NORUN;
    }
    // 결과를 읽은 뒤에만 성공입니다.
    if (result == XMGraphElement.XMGESTAT_RUN_SUCCESS)
    {
      try
      {
        double b[] = m_sMNodeRegression.GetResultB();
        double ss[] = m_sMNodeRegression.GetResultSS();
        m_b = b;
        m_yy = ss[0];
        m_bxy = ss[1];
        m_df = (int)ss[2];
      }
      catch (xmminer.xmclient.rest.XmApiException e)
      {
        logger.error("Result failed: {}", e.code());
        result = XMGraphElement.XMGESTAT_RUN_ERROR;
      }
    }
    if (result != XMGraphElement.XMGESTAT_RUN_SUCCESS && result != XMGraphElement.XMGESTAT_RUN_NORUN)
    {
      result = XMGraphElement.XMGESTAT_RUN_ERROR;
      showNotice(frame, XMText.get("mnode.reg.runFailed"));
    }
    m_retRun = result;

    m_sMNodeRegression.FinalizeRunning();
    m_sMNodeRegression.Finalize();

    return(m_retRun);
  }

  // 진행 창을 만들고 크기와 위치를 정합니다. protected: headless 테스트가 창 없는 대역을 돌려줍니다(SPEC-20261224-rest-mnode-regression AC-3).
  protected JDialog openProgressDialog(JFrame frame)
  {
    JDialog dialog = CreateDialog(frame);
    //dialog.setSize(700, 500);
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

}
