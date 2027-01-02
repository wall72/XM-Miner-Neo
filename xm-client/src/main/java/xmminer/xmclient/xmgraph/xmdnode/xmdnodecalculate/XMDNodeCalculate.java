
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmgraph.xmdnode.xmdnodecalculate;

import javax.swing.*;
import java.io.*;

import java.awt.*;
import java.awt.event.*;
import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecalculate.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDNodeCalculate extends XMDNode implements Serializable
{
  private static final Logger logger = LoggerFactory.getLogger(XMDNodeCalculate.class);

  // @cc:careful 저장본의 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(SPEC-20261225-open-project-guard REQ-6).
  private static final long serialVersionUID = 2473130703129113106L;

  public int previous_index; 

  private transient XMDialogDNodeColumnSelect dcs;
  private transient XMDialogDNodeDataQuery ddq;
  private int dialog_status;

  // Constructors
  public XMDNodeCalculate(int stat)
  {
    super(stat);
  }

  public int OnCreate()
  {
    // Do not touch
    int err;
    if ((err = super.OnCreate()) != 0)
    {
      return(err);
    }
    return(0);
  }

  public int OnDelete()
  {
    // Do not touch
    int err;
    if ((err = super.OnDelete()) != 0)
    {
      return(err);
    }
    return(0);
  }

  public static XMGraphElement Create(int stat)
  {
    return(new XMDNodeCalculate(stat));
  }

  public String toString()
  {
    //return(super.toString() + ".XMDNodeCalculate");
    return("XMDNodeCalculate");
  }

  public String GetText()
  {
    //return(super.toString() + ".XMDNodeCalculate");
    return(XMText.get("node.calculate"));
  }

  // Operation
  public int OnConnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    // Do not touch
    int err;
    if ((err = super.OnConnectedFrom(frame, graph, element)) != 0)
    {
      return(err);
    }

    // chkeck validity of connectin from the 'element'
    if (GetInCount(graph) >= 1)   // maximumn in = 1
    {
      return(-1);
    }

    return(0);
  }

  public int OnConnectedTo(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    int err;
    if ((err = super.OnConnectedTo(frame, graph, element)) != 0)
    {
      return(err);
    }

    // chkeck validity of connectin to the 'element'
    if (GetOutCount(graph) >= 1)  // maximumn out = 1
    {
      return(-1);
    }

    return(0);
  }

  public int OnDisconnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    // Do not touch
    int err;
    if ((err = super.OnDisconnectedFrom(frame, graph, element)) != 0)
    {
      return(err);
    }

    return(0);
  }

  public int OnDisconnectedTo(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    // Do not touch
    int err;
    if ((err = super.OnDisconnectedTo(frame, graph, element)) != 0)
    {
      return(err);
    }

    return(0);
  }

  public void setDialog(XMDialogDNodeColumnSelect i_dialog, int i_index, int status)
  {
  	dcs = i_dialog;
  	previous_index = i_index;
  	dialog_status = status;
  }

  public void setDialog(XMDialogDNodeDataQuery i_dialog, int i_index, int status)
  {
  	ddq = i_dialog;
  	previous_index = i_index;
  	dialog_status = status;
  }


  // Paint

  //CORBA
  //xmminer.xmvbj.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate m_sDNodeCalculate = null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-dnode-query REQ-11). 노드와 대화상자가 함께 씁니다.
  transient xmminer.xmclient.rest.RemoteDNodeCalculate m_sDNodeCalculate = null;

  private void SetCORBA()
  {
	  if(m_sDNodeCalculate == null){
		  //m_sDNodeCalculate = xmminer.xmvbj.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculateHelper.bind(XMMiner.m_orb, "/xmminer_poa","XMDNodeCalculate".getBytes());
		  m_sDNodeCalculate = new xmminer.xmclient.rest.RemoteDNodeCalculate();
	  }
  }

  public int SetSchema(XMGraph graph)
  {
    return(0);
  }

  // Edit
  public int Edit(JFrame frame, XMGraph graph)
  {        
       
  	SetCORBA();
  	 logger.debug("dialog_status={}", dialog_status);
  	XMDialogDNodeCalculate ddc;
  	//XMDialogDNodeCalculate ddc = new XMDialogDNodeCalculate(frame,"데이터 계산(Calculate)",true,m_sDNodeCalculate,this,column_list,column_type);
  	if (dialog_status==0)
  	{
	    ddc = new XMDialogDNodeCalculate(frame,XMText.get("dnode.title.calculate"),true,m_sDNodeCalculate,this,dcs);
  	}
  	else 
  	{
	    ddc = new XMDialogDNodeCalculate(frame,XMText.get("dnode.title.calculate"),true,m_sDNodeCalculate,this,ddq);
        }
   			  Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
              Dimension frameSize = ddc.getSize();
              if (frameSize.height > screenSize.height)
                 frameSize.height = screenSize.height;
              if (frameSize.width > screenSize.width)
                 frameSize.width = screenSize.width;
              ddc.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
              ddc.setVisible(true);
              return XMGESTAT_EDIT_CRITICALCHANGE;
  }

  // Run

  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  transient JDialog m_dialog;
  boolean m_bStopped;
  boolean m_bSuccess;
  transient boolean m_bFailed;
  int m_pbMin;
  int m_pbMax;

  public JDialog CreateDialog(JFrame frame)
  {
    return(new DNodeDialogPrgBar(frame, XMText.get("dnode.progress.calculating"), true, this));
  }

  public class ThreadProgress implements Runnable {
    public void run(){
        JProgressBar progressBar = ((DNodeDialogPrgBar)m_dialog).jProgressBar1;

        int x = m_pbMin;
        int prevx = x;
        progressBar.setMinimum(m_pbMin);
        progressBar.setMaximum(m_pbMax);
        progressBar.setValue(x);
        // 실행 스레드가 끝날 때까지 창을 둡니다. IsRunning()을 보면 원격 실행이 시작되기 전에 창이 닫혀, 끝나지 않은
        // 실행을 Run()이 실패로 읽을 수 있습니다. 진행 값을 못 읽어도 창은 실행이 끝나면 닫힙니다.
        while(m_threadRun.isAlive())
        {
            try
            {
                x = m_sDNodeCalculate.GetPBValue();
                progressBar.setValue(x);
            }
            catch (xmminer.xmclient.rest.XmApiException e)
            {
                Thread.yield();
            }
        }
        m_dialog.dispose();
    }
  }

  public class ThreadRun implements Runnable{
    public void run() {
        try
        {
            int r = m_sDNodeCalculate.Run();
            m_bFailed = r != 0;
            m_bSuccess = (r == 0) && !m_bStopped;
        }
        // 거절(RUN_ACTIVE 등)과 연결 실패는 실패입니다. 원문은 출력하지 않습니다(SPEC-20261224-rest-dnode-query REQ-8).
        catch (xmminer.xmclient.rest.XmApiException e)
        {
            m_bFailed = true;
        }
    }
  }

  // 마지막 Run이 실패했습니다. 사용자가 중지한 실행은 실패가 아닙니다. 진행 창을 먼저 닫아 실행이 끝나지 않은 채
  // 돌아온 경우도 실패로 봅니다(SPEC-20261224-rest-dnode-query REQ-9).
  boolean hasRunFailed()
  {
    return m_bFailed || (!m_bSuccess && !m_bStopped);
  }

  public boolean IsRunning () {
    return (m_sDNodeCalculate.IsRunning());
  }

  public void StopRunning(){
    m_sDNodeCalculate.StopRunning();
    m_bStopped = true;
  }

  public int Run(JFrame frame, XMGraph graph)
  {
    // GraphElement Server
    SetCORBA();
    m_bStopped = false;
    m_bSuccess = false;
    m_bFailed = false;
    try
    {
      m_pbMin = m_sDNodeCalculate.GetPBMin();
      m_pbMax = m_sDNodeCalculate.GetPBMax();
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      m_bFailed = true;
      return XMGESTAT_RUN_NORUN;
    }

    showProgress(frame);
    logger.debug("m_bStopped={}", m_bStopped);
    logger.debug("m_bSuccess={}", m_bSuccess);

    // 중지했거나 실행이 성공으로 끝나지 않았으면 "실행 안 함"입니다(SPEC-20261224-rest-dnode-query REQ-8).
    return(m_bSuccess ? XMGESTAT_RUN_SUCCESS : XMGESTAT_RUN_NORUN);
  }

  // 진행 창을 만들고 실행·진행 스레드를 돌립니다. 창이 닫히면 돌아옵니다.
  // protected: headless 테스트가 창 없이 ThreadRun만 돌리게 덮어씁니다(SPEC-20261224-rest-dnode-query AC-4).
  protected void showProgress(JFrame frame)
  {
    m_dialog = CreateDialog(frame);
    m_dialog.setSize(400, 120);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = m_dialog.getSize();
    if (dialogSize.height > screenSize.height)
      dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width)
      dialogSize.width = screenSize.width;
    m_dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);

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

    m_dialog.show();
  }


}
