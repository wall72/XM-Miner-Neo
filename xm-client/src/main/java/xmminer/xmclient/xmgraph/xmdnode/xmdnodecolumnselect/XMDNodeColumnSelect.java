
//Title:        XM-Miner
//Version:      
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect;

import javax.swing.*;
import java.io.*;

import java.awt.*;
import java.awt.event.*;

import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMDNodeColumnSelect extends XMDNode implements Serializable
{
  private static final Logger logger = LoggerFactory.getLogger(XMDNodeColumnSelect.class);

  // @cc:careful 저장본의 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(SPEC-20261225-file-node-row-count REQ-11).
  private static final long serialVersionUID = 3760287864428566622L;

  public int previous_index;
  public int next_index;  
  public String project_name;
  private String previous_arc;
  private String next_arc;
  private String arc = "arc";
  
  // Constructors
  public XMDNodeColumnSelect(int stat)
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
    return(new XMDNodeColumnSelect(stat));
  }
  
  public String toString()
  {    
    return("XMDNodeColumnSelect");
  }
  
  public String GetText()
  {    
    return(XMText.get("node.columnSelect"));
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
  
  // Paint
  
  //CORBA
  //transient xmminer.xmvbj.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect m_sDNodeColumnSelect = null;
  // 서버 객체의 REST 프록시입니다(SPEC-20261224-rest-dnode-query REQ-11). 노드와 대화상자가 함께 씁니다.
  transient xmminer.xmclient.rest.RemoteDNodeColumnSelect m_sDNodeColumnSelect = null;
  
  private void SetCORBA()
  {  
  	if (m_sDNodeColumnSelect == null)
  	{
  		//m_sDNodeColumnSelect = xmminer.xmvbj.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelectHelper.bind(XMMiner.m_orb, "/xmminer_poa","XMDNodeColumnSelection".getBytes());	
		m_sDNodeColumnSelect = new xmminer.xmclient.rest.RemoteDNodeColumnSelect();
	}
   }

  public int SetSchema(XMGraph graph, XMVNode node)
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
    next_index = GetOutElement(0, graph).GetUniqueId();
    return(0);      
  }   

  // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼워 문구와 반환값을 확인합니다(SPEC-20261223-client-ui-english-dialogs REQ-3).
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static java.util.function.BiConsumer<JFrame, String> connectionNotice =
      (owner, message) -> JOptionPane.showMessageDialog(owner, message, XMText.get("notice.initError"),JOptionPane.WARNING_MESSAGE);

  // Run
  // 서버 출력의 행 색인을 지금 입력에 맞춥니다. 거절·연결 실패와 서버의 실패 값은 Run 오류입니다
  // (SPEC-20261225-file-node-row-count REQ-9, REQ-10).
  public int Run(JFrame frame, XMGraph graph)
  {
    // 연결 안내와 반환값 1은 샘플링·분할 Run과 같습니다.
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
    SetCORBA();
    try
    {
      int result = m_sDNodeColumnSelect.refreshRowIndex(graph.GetProjectName(),
          arc + GetInElement(0, graph).GetUniqueId(), arc + GetOutElement(0, graph).GetUniqueId());
      return(result == 0 ? XMGESTAT_RUN_SUCCESS : XMGESTAT_RUN_ERROR);
    }
    catch (xmminer.xmclient.rest.XmApiException e)
    {
      return(XMGESTAT_RUN_ERROR);
    }
  }

  // Edit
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
    previous_index = GetInElement(0, graph).GetUniqueId();  	
    next_index = GetOutElement(0, graph).GetUniqueId();
  	project_name = graph.GetProjectName();
  	SetCORBA();
	XMDialogDNodeColumnSelect dds =new XMDialogDNodeColumnSelect(frame,XMText.get("dnode.title.columnSelect"),true,m_sDNodeColumnSelect,this);
  	Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
       Dimension frameSize = dds.getSize();
       if (frameSize.height > screenSize.height)
           frameSize.height = screenSize.height;
       if (frameSize.width > screenSize.width)
           frameSize.width = screenSize.width;
       dds.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
       dds.setVisible(true);
       return XMGESTAT_EDIT_CRITICALCHANGE;
  } 
}