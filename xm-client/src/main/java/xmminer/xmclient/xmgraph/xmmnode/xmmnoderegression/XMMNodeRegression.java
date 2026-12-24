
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

public class XMMNodeRegression extends XMMNode implements Serializable
{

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
    return("Regression");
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
      JOptionPane.showMessageDialog(frame, "1개의 입력노드만 가능합니다.", "오류", JOptionPane.WARNING_MESSAGE);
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
      JOptionPane.showMessageDialog(frame, "1개의 출력노드만 가능합니다.", "오류", JOptionPane.WARNING_MESSAGE);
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
	JDialog dialog = new XMDialogShowMNodeRegression(m_frame, "Regression Result", m_graph, m_node, true);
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
    popupNodeProperties.setText("Properties");
    popupNodeProperties.addActionListener(new popupNodeProperties_actionPerformed(frame, graph, this));
    popupNodeRename.setMnemonic('R');
    popupNodeRename.setText("Rename");
    popupNodeRename.addActionListener(new popupNodeRename_actionPerformed(frame, graph, this));
    popupNodeAddVisual.setMnemonic('D');
    popupNodeAddVisual.setText("Add Data");
    popupNodeAddVisual.addActionListener(new popupNodeAddVisual_actionPerformed(frame, graph, this));
    popupNodeRunAlone.setMnemonic('A');
    popupNodeRunAlone.setText("Run alone");
    popupNodeRunAlone.addActionListener(new popupNodeRunAlone_actionPerformed(frame, graph, this));
    popupNodeRun2Here.setMnemonic('H');
    popupNodeRun2Here.setText("Run to here");
    popupNodeRun2Here.addActionListener(new popupNodeRun2Here_actionPerformed(frame, graph, this));
    popupNodeShowResult.setMnemonic('S');
    popupNodeShowResult.setText("Show Result");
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
      System.out.println("Input node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    String metaFilename = inNode.GetMetaFilename();
    XMVNode outNode;
    if ((outNode = (XMVNode)GetOutElement(0, graph)) == null)
    {
      System.out.println("Output node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    String nextMetaFilename = outNode.GetMetaFilename();

    m_sMNodeRegression.Initialize(projectName, metaFilename);
    int ret = m_sMNodeRegression.SetSchema(nextMetaFilename, m_y, m_x, m_bIntercept);
    m_sMNodeRegression.Finalize();

    return(ret);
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
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, "Initialization Error", JOptionPane.WARNING_MESSAGE);

  public int Edit(JFrame frame, XMGraph graph)
  {
    // 연결되지 않은 노드는 스키마를 읽기 전에 안내하고 끝냅니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
    // 연결됐지만 앞 노드를 실행하지 않은 경우는 아래 catch의 "Data was not prepared."가 그대로 맡습니다.
    if (GetInElement(0, graph) == null)
    {
      connectionNotice.accept(frame, "No input node is connected.");
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    XMNode errNode;
    if ((errNode = GetSchema(graph)) != null)
    {
      JOptionPane.showMessageDialog(frame, "Cannot get the schema of " + errNode.GetName() + ".");
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    // MNodeRegression Server
    try
    {
      showSettings(frame, graph);
    }
    catch (Exception e)
    {
      e.printStackTrace();
      showNotice(frame, "Data was not prepared.");
    }
    return(m_bEditOK ? XMGESTAT_EDIT_CRITICALCHANGE : XMGESTAT_EDIT_NOCHANGE);
  }

  // 속성 창을 띄웁니다. protected: headless 테스트가 창 없는 대역으로 덮어씁니다(SPEC-20261224-rest-mnode-regression AC-4).
  protected void showSettings(JFrame frame, XMGraph graph) throws Exception
  {
    JDialog dialog = new XMDialogEditMNodeRegression(frame, "Regression V1.0", graph, this, true);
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
    return(new XMDialogMNodeRegression(frame, this, "Regression", true));
  }

  public class ThreadProgress implements Runnable
  {
    public void run()
    {
      int x, prevx, gap, pbMin, pbMax;
      String description;

      pbMin = m_sMNodeRegression.GetPBMin();
      pbMax = m_sMNodeRegression.GetPBMax();
      ((XMDialogMNodeRegression)m_dialog).initProgress(pbMin, pbMax);
      ((XMDialogMNodeRegression)m_dialog).setProgress(pbMin, "Starting ...");
      for (x = prevx = pbMin, gap = 100; IsRunning(); prevx = x)
      {
        x = m_sMNodeRegression.GetPBValue();
        description = m_sMNodeRegression.GetPBDescription();
        ((XMDialogMNodeRegression)m_dialog).setProgress(x, description);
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
      m_dialog.dispose();
    }
  }

  public class ThreadRun implements Runnable
  {
    public void run()
    {
      m_retRun = m_sMNodeRegression.Run(m_nextMetaFilename, m_y, m_x, m_bIntercept);
    }
  }

  public boolean IsRunning ()
  {
    return(m_sMNodeRegression.IsRunning());
  }

  public void StopRunning ()
  {
    m_sMNodeRegression.StopRunning();
    m_bStopped = true;
  }

  public int Run(JFrame frame, XMGraph graph)
  {
    if (m_y == null || m_x == null)
    {
      showNotice(frame, "Variables Y and X are not specified.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }

    // Global Parameters
    m_bStopped = false;
    m_retRun = XMGraphElement.XMGESTAT_RUN_NORUN;

    try
    {
      // DialogVNode CORBA Server
      SetCORBA();
    }
    catch (Exception exception)
    {
      JOptionPane.showMessageDialog(frame, "Data was not prepared.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }

    // Dialog
    m_dialog = openProgressDialog(frame);

    String projectName = graph.GetProjectName();
    XMVNode inNode;
    if ((inNode = (XMVNode)GetInElement(0, graph)) == null)
    {
      System.out.println("Input node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    String metaFilename = inNode.GetMetaFilename();
    XMVNode outNode;
    if ((outNode = (XMVNode)GetOutElement(0, graph)) == null)
    {
      showNotice(frame, "Output node is not defined.");
      return(XMGraphElement.XMGESTAT_RUN_ERROR);
    }
    m_nextMetaFilename = outNode.GetMetaFilename();

    m_sMNodeRegression.Initialize(projectName, metaFilename);
    m_sMNodeRegression.InitializeRunning();

    // Thread
    if (m_threadRun == null || !m_threadRun.isAlive())
    {
      m_threadRun = new Thread(new ThreadRun());
      m_threadRun.start();
    }
    if (m_threadProgress == null || !m_threadProgress.isAlive())
    {
      m_threadProgress = new Thread(new ThreadProgress());
      m_threadProgress.start();
    }

    showProgressDialog(m_dialog);

    switch (m_retRun)
    {
      case XMGraphElement.XMGESTAT_RUN_SUCCESS:
        m_b = m_sMNodeRegression.GetResultB();
	double m_ss[] = m_sMNodeRegression.GetResultSS();
        m_yy = m_ss[0];
        m_bxy = m_ss[1];
        m_df = (int)m_ss[2];
	break;
      case XMGraphElement.XMGESTAT_RUN_ERROR:
        showNotice(frame, "Error: while performing Regression");
	break;
      case XMGraphElement.XMGESTAT_RUN_NORUN:
      default:
        break;
    }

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
