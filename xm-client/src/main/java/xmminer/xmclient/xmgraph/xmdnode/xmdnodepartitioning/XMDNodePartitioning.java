
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
//																				//
//		Title : XM-Miner 클라이언트 파티셔닝 객체								//
//	 	2001년 4월 14일 수정 시작 (by 선지헌)									//
//		Last update : 2001년 4월 18일 선지헌									//
//																				//
//////////////////////////////////////////////////////////////////////////////////

package xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning;

import javax.swing.*;
import java.io.*;
import java.awt.*;
import java.awt.event.*;
import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDNodePartitioning extends XMDNode implements Serializable
{
  private static final Logger logger = LoggerFactory.getLogger(XMDNodePartitioning.class);

  // @cc:careful 저장본의 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(SPEC-20261225-open-project-guard REQ-6).
  private static final long serialVersionUID = -6493695464238069784L;

  public int previous_index;
  public int training_index;
  public int validation_index;
  public String project_name;
  private String previous_arc;
  private String training_arc;
  private String validation_arc;
  private String arc = "arc";

// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
	private int total_data_number;
	private int partitioning_type;
	private int column_count;

	private int partitioning_number_of_training;
	private int partitioning_rate_of_training;
	private int partitioning_number_of_testing;
	private int partitioning_rate_of_testing;

	private String partitioning_range_of_training;
	private String partitioning_range_of_testing;

	private transient JOptionPane optionPane;	// 에러 메세지 출력을위한

	public void setColumnCount(int tmp)
	{
		column_count = tmp;
	}
	public int getColumnCount()
	{
		return column_count;
	}

	public void setPartitioningRangeOfTraining(String tmp)
	{
		partitioning_range_of_training = tmp;
	}
	public String getPartitioningRangeOfTraining()
	{
		return partitioning_range_of_training;
	}

	public void setPartitioningRangeOfTesting(String tmp)
	{
		partitioning_range_of_testing = tmp;
	}
	public String getPartitioningRangeOfTesting()
	{
		return partitioning_range_of_testing;
	}

	public void setPartitioningType(int tmp)
	{
		partitioning_type = tmp;
	}
	public int getPartitioningType()
	{
		return partitioning_type;
	}

	public void setTotalDataNumber(int tmp)
	{
		total_data_number = tmp;
	}
	public int getTotalDataNumber()
	{
		return total_data_number;
	}

	public void setPartitioningNumberOfTraining(int tmp)
	{
		partitioning_number_of_training = tmp;
	}
	public int getPartitioningNumberOfTraining()
	{
		return partitioning_number_of_training;
	}

	public void setPartitioningRateOfTraining(int tmp)
	{
		partitioning_rate_of_training = tmp;
	}
	public int getPartitioningRateOfTraining()
	{
		return partitioning_rate_of_training;
	}

	public void setPartitioningNumberOfTesting(int tmp)
	{
		partitioning_number_of_testing = tmp;
	}
	public int getPartitioningNumberOfTesting()
	{
		return partitioning_number_of_testing;
	}

	public void setPartitioningRateOfTesting(int tmp)
	{
		partitioning_rate_of_testing = tmp;
	}
	public int getPartitioningRateOfTesting()
	{
		return partitioning_rate_of_testing;
	}

	// protected: headless 테스트가 기록기로 덮어씁니다(SPEC-20261224-rest-dnode-split AC-4).
	protected void showWarningDialog(JFrame frame, String msg, String title)
	{
		optionPane.showMessageDialog(frame, msg, title, optionPane.WARNING_MESSAGE);
	}
//////////////////////////////////////////////////////////////////////////////////

  // Constructors
  public XMDNodePartitioning(int stat)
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
    return(new XMDNodePartitioning(stat));
  }

  public String toString()
  {
    //return(super.toString() + ".XMDNodePartitioning");
    return("XMDNodePartitioning");
  }

  public String GetText()
  {
    //return(super.toString() + ".XMDNodePartitioning");
    return(XMText.get("node.partitioning"));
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
    if (GetOutCount(graph) >= 2)  // maximumn out = 1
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

  // Paint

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

  //CORBA
  //transient xmminer.xmvbj.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning m_sDNodePartitioning = null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-dnode-split REQ-11). 노드와 대화상자가 함께 씁니다.
  transient xmminer.xmclient.rest.RemoteDNodePartitioning m_sDNodePartitioning = null;

  private void SetCORBA()
  {
  	if (m_sDNodePartitioning == null)
  	{
  		//m_sDNodePartitioning = xmminer.xmvbj.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioningHelper.bind(XMMiner.m_orb, "/xmminer_poa","XMDNodePartitioning".getBytes());
      m_sDNodePartitioning = new xmminer.xmclient.rest.RemoteDNodePartitioning();
  	}
  }

  // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구와 반환값을 확인합니다(SPEC-20261223-client-ui-english-dialogs REQ-3).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> connectionNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("notice.initError"),JOptionPane.WARNING_MESSAGE);

  // Edit
  public int Edit(JFrame frame, XMGraph graph)
  {
    // 연결되지 않은 노드는 스키마를 읽기 전에 선택한 언어로 안내하고 끝냅니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
    // 출력은 학습용과 검증용 두 개가 모두 있어야 합니다.
    if (GetInElement(0, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noInput"));
      return XMGESTAT_EDIT_NOCHANGE;
    }
    if (GetOutElement(0, graph) == null || GetOutElement(1, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noOutput"));
      return XMGESTAT_EDIT_NOCHANGE;
    }
    previous_index = GetInElement(0, graph).GetUniqueId();
    training_index = GetOutElement(0, graph).GetUniqueId();
    validation_index = GetOutElement(1, graph).GetUniqueId();

	XMNode errNode;
    if ((errNode = GetSchema(graph)) != null)
    {
      JOptionPane.showMessageDialog(frame, XMText.singleLine(XMText.format("notice.cannotGetSchema", errNode.GetName())));
      return(XMGESTAT_EDIT_NOCHANGE);
    }

  	project_name = graph.GetProjectName();

	SetCORBA();

	XMDialogDNodePartitioning ddp = new XMDialogDNodePartitioning(frame,XMText.get("dnode.title.partitioning"),true,m_sDNodePartitioning,this);
  	Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
       Dimension frameSize = ddp.getSize();
       if (frameSize.height > screenSize.height)
           frameSize.height = screenSize.height;
       if (frameSize.width > screenSize.width)
           frameSize.width = screenSize.width;
       ddp.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
       ddp.setVisible(true);

		if (ddp.isModified() == false)
		{
			return XMGESTAT_EDIT_NOCHANGE;
		}
		else
		{
			return XMGESTAT_EDIT_CRITICALCHANGE;
		}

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
    return(new DNodeDialogPrgBar(frame, XMText.get("dnode.progress.partitioning"), true, this));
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
                    x = m_sDNodePartitioning.GetPBValue();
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
            int r = m_sDNodePartitioning.Run();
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
    return (m_sDNodePartitioning.IsRunning());
  }

  public void StopRunning(){
    // 먼저 표시합니다. 서버의 실행은 중지 요청의 응답보다 먼저 끝날 수 있고, 그것을 성공으로 읽으면 안 됩니다.
    m_bStopped = true;
    m_sDNodePartitioning.StopRunning();
  }

// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
// 실행
	public int Run(JFrame frame, XMGraph graph)
	{
		try
		{
			if (total_data_number == 0 || partitioning_number_of_training == 0 || partitioning_number_of_testing == 0)
			{
				throw new Exception();
			}	
		}
		catch (Exception e)
		{
			showWarningDialog(frame, XMText.get("dnode.notInitialized"), XMText.get("notice.initError"));
			return(1);
		}

		// 연결 안내는 Edit와 같은 문구로 띄우고, 반환값은 기존 오류 값 1을 둡니다(SPEC-20261223-client-ui-english-dialogs REQ-2, REQ-3).
		if (GetInElement(0, graph) == null)
		{
			connectionNotice.accept(frame, XMText.get("notice.noInput"));
			return(1);
		}
		if (GetOutElement(0, graph) == null || GetOutElement(1, graph) == null)
		{
			connectionNotice.accept(frame, XMText.get("notice.noOutput"));
			return(1);
		}
		previous_index = GetInElement(0, graph).GetUniqueId();
		training_index = GetOutElement(0, graph).GetUniqueId();
		validation_index = GetOutElement(1, graph).GetUniqueId();

		project_name = graph.GetProjectName();
		setPreviousArc();
		setTrainingArc();
		setValidationArc();

		// 진행 창만 닫은 앞 실행이 아직 돌고 있습니다. showProgress는 이때 새 실행을 시작하지 않습니다.
		if (m_threadRun != null && m_threadRun.isAlive())
		{
			return XMGESTAT_RUN_ERROR;
		}
		// 서버가 거절하거나 닿지 않으면 실행 오류입니다(SPEC-20261224-rest-dnode-split REQ-10).
		try
		{
			return runOnServer(frame);
		}
		catch (xmminer.xmclient.rest.XmApiException e)
		{
			return XMGESTAT_RUN_ERROR;
		}
	}

	// 실패는 실행 오류(XMGESTAT_RUN_ERROR)이고 안내는 부르는 쪽(ShowRunError)이 띄웁니다. 여기서 이유를 안내한 경우는
	// 1을 돌려줍니다.
	// @cc:careful 안내를 띄우고 실행 오류를 돌려주면 실패 하나에 창이 두 번 뜹니다.
	private int runOnServer(JFrame frame)
	{
	// GraphElement Server
		SetCORBA();
		m_bStopped = false;
		m_bSuccess = false;
		m_bFailed = false;
		int r = m_sDNodePartitioning.setFileStatus(project_name,previous_arc,training_arc,validation_arc,"run");
		if (r!=0) 
		{
			showWarningDialog(frame, XMText.get("dnode.notInitialized"), XMText.get("notice.initError"));
			return(1);
		}

		String [] column_list = m_sDNodePartitioning.getColumnList();

		try
		{
			if ((total_data_number != m_sDNodePartitioning.getTotalRows()) || (column_list.length != column_count))
			{
				throw new Exception();
			}
		}
		// 연결 실패는 입력이 바뀐 것이 아닙니다. Run이 실행 오류로 돌려줍니다.
		catch (xmminer.xmclient.rest.XmApiException e)
		{
			throw e;
		}
		catch (Exception e)
		{
			showWarningDialog(frame, XMText.get("dnode.dataChanged"), XMText.get("notice.initError"));
			return(1);
		}

		m_pbMin = m_sDNodePartitioning.GetPBMin();
		m_pbMax = m_sDNodePartitioning.GetPBMax();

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

	// 진행 창을 만들고 실행·진행 스레드를 돌립니다. 창이 닫히면 돌아옵니다.
	// protected: headless 테스트가 창 없이 ThreadRun만 돌리게 덮어씁니다(SPEC-20261224-rest-dnode-split AC-4).
	protected void showProgress(JFrame frame)
	{
		m_dialog = CreateDialog(frame);
		m_dialog.setSize(400, 120);
		Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
		Dimension dialogSize = m_dialog.getSize();

		if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
		if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;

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
//////////////////////////////////////////////////////////////////////////////////

  private void setPreviousArc()
  {
      previous_arc = arc+previous_index;
  }

  private void setTrainingArc()
  {
      training_arc = arc+training_index;
  }

  private void setValidationArc()
  {
      validation_arc = arc+validation_index;
  }
}
