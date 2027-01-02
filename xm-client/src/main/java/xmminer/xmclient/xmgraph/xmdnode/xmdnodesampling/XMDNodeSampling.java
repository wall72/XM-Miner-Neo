
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
//																				//
//		Title : XM-Miner 클라이언트 샘플링 객체									//
//	 	2001년 3월 21일 수정 시작 (by 선지헌)									//
//		2001년 3월 22일 현재													//
//			   랜덤 샘플링과 클러스터 샘플링, 체계적 표본추출이 구현되어있음	//
//		Last update : 2001년 3월 28일 선지헌									//
//			- 체계적 표본추출 완료 (3월 22일)									//
//			- 객체에 추가할 정보(샘플링 방법, 추출행 갯수 etc)에 관한 수정		//
//			- Run 메서드에서의 에러처리											//
//																				//
//////////////////////////////////////////////////////////////////////////////////

package xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling;

import javax.swing.*;
import java.io.*;

import java.awt.*;
import java.awt.event.*;

import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDNodeSampling extends XMDNode implements Serializable
{
  private static final Logger logger = LoggerFactory.getLogger(XMDNodeSampling.class);

  // @cc:careful 저장본의 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(SPEC-20261225-open-project-guard REQ-6).
  private static final long serialVersionUID = 4575285335040279826L;

  //XMDialogDNodeSampling xds;
  public int previous_index;
  public int next_index;
  
  private int total_data_number = 0;	// 전체 데이터 수
  private int sampling_type = 0;	// 생성된 객체가 어떤 샘플링 방식이 선택되어져 있는가를 위한 변수
  private int sampling_number = 0;
  private int cluster_number = 1;
  private int cbox_idx = 0;
  private int sampling_rate = 0;
  private int K = 0;
  private int standard_column = 0;
  private int column_count = 0;

  public String project_name;
  private String previous_arc;
  private String next_arc;
  private String arc = "arc";

  private transient JOptionPane optionPane;	// 에러 메세지 출력을 위한것.

// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
  // Constructors (생성자)
  public XMDNodeSampling(int stat)
  {
    super(stat);
  }

  // 입력 에러 발생시 경고박스 표시
  // protected: headless 테스트가 기록기로 덮어씁니다(SPEC-20261224-rest-dnode-split AC-4).
  protected void showWarningInputError(JFrame frame, String msg)
  {
	  optionPane.showMessageDialog(frame, msg, XMText.get("notice.initError"),optionPane.WARNING_MESSAGE);
  }  
  
  // 전체 데이터 수 저장
  public void setTotalDataNumber(int tmp)
  {
	  total_data_number = tmp;
  }
  
  // 전체 데이터 수 얻어오기
  public int getTotalDataNumber()
  {
	  return total_data_number;
  }
  
  // 샘플링 방법 결정에 관한 정보 저장
  public void setSamplingType(int tmp)
  {
	sampling_type = tmp;
  }

  // 샘플링 방법 결정에 관한 정보 얻어오기
  public int getSamplingType()
  {
	return sampling_type;
  }

  // 추출행 갯수에 관한 정보 셋팅
  public void setSamplingNumber(int tmp)
  {
	sampling_number = tmp;
  }

  // 추출행 갯수에 관한 정보 얻어오기
  public int getSamplingNumber()
  {
	return sampling_number;
  }

  // 추출 비율에 관한 정보 저장
  public void setSamplingRate(int tmp)
  {
	sampling_rate = tmp;
  }

  // 추출 비율에 관한 정보 얻어오기
  public int getSamplingRate()
  {
	return sampling_rate;
  }

  // K에 관한 정보 저장
  public void setKValue(int tmp)
  {
	K = tmp;
  }

  // K에 관한 정보 얻어오기
  public int getKValue()
  {
	return K;
  }

  // 군집 갯수에 관한 정보 저장 (이 메서드는 층화 추출과 군집 추출에서 공유되어 사용된다.)
  public void setClusterNumber(int tmp)
  {
	cluster_number = tmp;
  }

  // 군집 갯수에 관한 정보 얻어오기 (이 메서드는 층화 추출과 군집 추출에서 공유되어 사용된다.)
  public int getClusterNumber()
  {
	return cluster_number;
  }

  // 복원추출인가 아닌가에 대한 정보 저장
  public void setCboxValue(int tmp)
  {
	cbox_idx = tmp;
  }

  // 복원추출인가 아닌가에 대한 정보 얻어오기
  public int getCboxValue()
  {
	return cbox_idx;
  }

  // 기준 컬럼 지정
  public void setStandardColumn(int tmp)
  {
	  standard_column = tmp;
  }
  
  // 기준 컬럼 정보 얻어오기
  public int getStandardColumn()
  {
	  return standard_column;
  }

  // 층화추출에서 선택된 데이터의 컬럼 갯수 저장
  public void setColumnCount(int tmp)
  {
	  column_count = tmp;
  }

  // 층화추출에서 선택된 데이터의 컬럼 갯수 얻어오기
  public int getColumnCount()
  {
	  return column_count;
  }
//////////////////////////////////////////////////////////////////////////////////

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
    return(new XMDNodeSampling(stat));
  }

  public String toString()
  {
    //return(super.toString() + ".XMDNodeSampling");
    return("XMDNodeSampling");
  }

  public String GetText()
  {
    //return(super.toString() + ".XMDNodeSampling");
    return(XMText.get("node.sampling"));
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
    next_index = GetInElement(0, graph).GetUniqueId();
    return(0);
  }

  // Paint

  //CORBA
  //transient xmminer.xmvbj.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling m_sDNodeSampling = null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-dnode-split REQ-11). 노드와 대화상자가 함께 씁니다.
  transient xmminer.xmclient.rest.RemoteDNodeSampling m_sDNodeSampling = null;

  private void SetCORBA()
  {
  	if (m_sDNodeSampling == null)
  	{
      m_sDNodeSampling = new xmminer.xmclient.rest.RemoteDNodeSampling();
  	}
  }

  // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구와 반환값을 확인합니다(SPEC-20261223-client-ui-english-dialogs REQ-3).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> connectionNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("notice.initError"),JOptionPane.WARNING_MESSAGE);

  // Edit
  public int Edit(JFrame frame, XMGraph graph)
  {
	SetCORBA();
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

	previous_index = GetInElement(0, graph).GetUniqueId();
    next_index = GetOutElement(0, graph).GetUniqueId();
	project_name = graph.GetProjectName();

    XMDialogDNodeSampling dds = new XMDialogDNodeSampling(frame, XMText.get("dnode.title.sampling"),true,m_sDNodeSampling,this);
  	Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension frameSize = dds.getSize();
    if (frameSize.height > screenSize.height)
        frameSize.height = screenSize.height;
    if (frameSize.width > screenSize.width)
        frameSize.width = screenSize.width;
    dds.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
    dds.setVisible(true);

// Modified by Sun Jee Hun ------------------------------------------------------//
	if (dds.getisModified() == true)	// 에디트 박스에서 확인을 누르면 변화가 있다.
	{
		return XMGESTAT_EDIT_CRITICALCHANGE;
	}
	else	// 그렇지 않고 취소를 누르면 변화 없다.
	{
		return XMGESTAT_EDIT_NOCHANGE;
	}
// ------------------------------------------------------------------------------//
  }

  // Run

  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  transient JDialog m_dialog;
  boolean m_bStopped;
  boolean m_bSuccess;
  private transient boolean m_bFailed;
  int m_pbMin;
  int m_pbMax;

  public JDialog CreateDialog(JFrame frame)
  {
    return(new DNodeDialogPrgBar(frame, XMText.get("dnode.progress.sampling"), true, this));
  }

  public class ThreadProgress implements Runnable {
    public void run(){
        JDialog shown = m_dialog;
        try
        {
            JProgressBar progressBar = ((DNodeDialogPrgBar)shown).jProgressBar1;

            int x = m_pbMin;
            progressBar.setMinimum(m_pbMin);
            progressBar.setMaximum(m_pbMax);
            progressBar.setValue(x);
            // 실행 스레드가 끝날 때까지 창을 둡니다. IsRunning()을 보면 원격 실행이 시작되기 전에 창이 닫혀, 끝나지 않은
            // 실행을 Run()이 "실행 안 함"으로 읽을 수 있습니다. 진행 값을 못 읽어도 창은 실행이 끝나면 닫힙니다.
            while(m_threadRun.isAlive())
            {
                try
                {
                    x = m_sDNodeSampling.GetPBValue();
                    progressBar.setValue(x);
                }
                catch (RuntimeException e)
                {
                    Thread.yield();
                }
            }
        }
        finally
        {
            // @cc:careful 창은 이벤트 스레드에서 닫습니다. 바로 닫으면 창이 뜨기 전에 끝난 실행에서 모달 창이 닫히지 않습니다.
            SwingUtilities.invokeLater(shown::dispose);
        }
    }
  }

  public class ThreadRun implements Runnable{
    public void run() {
        try
        {
            int r = m_sDNodeSampling.Run();
            m_bFailed = r != 0;
            m_bSuccess = (r == 0) && !m_bStopped;
        }
        // 거절(RUN_ACTIVE 등)과 연결 실패, 예상하지 못한 예외는 실패입니다. 원문은 출력하지 않습니다
        // (SPEC-20261224-rest-dnode-split REQ-10).
        catch (RuntimeException e)
        {
            m_bFailed = true;
        }
    }
  }

  public boolean IsRunning () {
    return (m_sDNodeSampling.IsRunning());
  }

  public void StopRunning(){
    // 먼저 표시합니다. 서버의 실행은 중지 요청의 응답보다 먼저 끝날 수 있고, 그것을 성공으로 읽으면 안 됩니다.
    m_bStopped = true;
    m_sDNodeSampling.StopRunning();
  }

// RUN (실행)
// Modified by Sun Jee Hun ------------------------------------------------------//
  public int Run(JFrame frame, XMGraph graph)
  {
	// 연결 안내는 Edit와 같은 문구로 띄우고, 반환값은 기존 오류 값 1을 둡니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
	// @cc:careful 이 확인은 아래 try 밖에 둡니다. 안에 두면 finally의 close()가 아직 열지 않은 메타 파일을 닫다가 NPE를 던집니다.
	if (GetInElement(0, graph) == null)
	{
		connectionNotice.accept(frame, XMText.get("notice.noInput"));
		return(1);
	}
	if (GetOutElement(0, graph) == null)
	{
		connectionNotice.accept(frame, XMText.get("notice.noOutput"));
		return(1);
	}
	// 진행 창만 닫은 앞 실행이 아직 돌고 있습니다. showProgress는 이때 새 실행을 시작하지 않습니다.
	if (m_threadRun != null && m_threadRun.isAlive())
	{
		return XMGESTAT_RUN_ERROR;
	}
	SetCORBA();
	int result = runOnServer(frame, graph);
	// 실행 뒤 메타를 다시 저장합니다. 저장에 실패하면 성공으로 돌려주지 않습니다(SPEC-20261224-rest-dnode-split REQ-10).
	try
	{
		m_sDNodeSampling.close();
	}
	catch (xmminer.xmclient.rest.XmApiException e)
	{
		if (result == XMGESTAT_RUN_SUCCESS)
		{
			return XMGESTAT_RUN_ERROR;
		}
	}
	return result;
  }

  // 실패는 실행 오류(XMGESTAT_RUN_ERROR)이고 안내는 부르는 쪽(ShowRunError)이 띄웁니다. 여기서 이유를 안내한 경우는 1을
  // 돌려줍니다(SPEC-20261224-rest-dnode-split REQ-10).
  // @cc:careful 안내를 띄우고 실행 오류를 돌려주면 실패 하나에 창이 두 번 뜹니다.
  private int runOnServer(JFrame frame, XMGraph graph)
  {
	try{

		previous_index = GetInElement(0, graph).GetUniqueId();
		next_index = GetOutElement(0, graph).GetUniqueId();

		project_name = graph.GetProjectName();
		setPreviousArc();
		setNextArc();

		// GraphElement Server

		m_bStopped = false;
		m_bSuccess = false;
		m_bFailed = false;

		int r = m_sDNodeSampling.setFileStatus(project_name,previous_arc, next_arc,"run");
		
		if (r!=0)
		{
			showWarningInputError(frame, XMText.get("dnode.notInitialized"));
			return(1);
		}

		String [] column_list = m_sDNodeSampling.getColumnList();

		//(column_list는 서버에서 읽은 컬럼수 정보, column_count는 객체가 원래 가지고 있던 컬럼수 정보이다.
		if (column_count == 0)
		{
			showWarningInputError(frame, XMText.get("dnode.notInitialized"));
			return(1);
		}

		if (column_list.length != column_count) 
		{
			showWarningInputError(frame, XMText.get("dnode.dataChanged"));
			return (1);
		}
		
		// m_sDNodeSampling.getTotalRows()는 서버에서 읽은 전체 데이터 수 정보, total_data_number는
		// 객체가 가지고 있던 전체 데이터 수 정보이다.
		if (m_sDNodeSampling.getTotalRows() != total_data_number)
		{
			showWarningInputError(frame, XMText.get("dnode.dataChanged"));
			return (1);
		}

		m_pbMin = m_sDNodeSampling.GetPBMin();
		m_pbMax = m_sDNodeSampling.GetPBMax();

		showProgress(frame);
		logger.debug("m_bStopped={}", m_bStopped);
		logger.debug("m_bSuccess={}", m_bSuccess);
		
		// 실패한 실행은 실행 오류입니다. 중지했거나 실행이 끝나기 전에 진행 창을 닫았으면 "실행 안 함"입니다. 사용자가
		// 요청해, 실패도 "실행 안 함"으로 두던 결정(SPEC-20261224-rest-dnode-split D-2)을 바꿨습니다.
		if (m_bFailed && !m_bStopped)
		{
			return XMGESTAT_RUN_ERROR;
		}
		return(m_bSuccess ? XMGESTAT_RUN_SUCCESS : XMGESTAT_RUN_NORUN);
	}
	// 서버가 거절하거나 닿지 않았습니다.
	catch (xmminer.xmclient.rest.XmApiException e)
	{
		return XMGESTAT_RUN_ERROR;
	}
	catch (Exception e)
	{
		showWarningInputError(frame, XMText.get("dnode.dataChanged"));
		return (1);
	}

  }

  // 진행 창을 만들고 실행·진행 스레드를 돌립니다. 창이 닫히면 돌아옵니다.
  // protected: headless 테스트가 창 없이 ThreadRun만 돌리게 덮어씁니다(SPEC-20261224-rest-dnode-split AC-4).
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
// ------------------------------------------------------------------------------//

  private void setPreviousArc()
  {
      previous_arc = arc+previous_index;
  }

  private void setNextArc()
  {
      next_arc = arc+next_index;
  }
}