
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmgraph;

import javax.swing.*;
import java.io.*;

import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecalculate.*;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//import xmminer.xmclient.xmgraph.xmdnode.xmdnodedatamerge.*;
//import xmminer.xmclient.xmgraph.xmdnode.xmdnodedatatransform.*;

public class XMDNode extends XMNode implements Serializable
{
  // @cc:careful 옛 저장본에 든 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(ProjectClassSerialVersionTest).
  private static final long serialVersionUID = -7903700391535791060L;
  private static final Logger logger = LoggerFactory.getLogger(XMDNode.class);

  // Constructors
  public XMDNode(int stat)
  {
    super(stat);
  }

  public static XMGraphElement Create(int stat)
  {
    switch (stat & XMGEFLAG_DNODE)
    {
    case XMGESTAT_DNODE_SAMPLING:
      return(XMDNodeSampling.Create(stat));
    case XMGESTAT_DNODE_PARTITIONING:
      return(XMDNodePartitioning.Create(stat));
    case XMGESTAT_DNODE_CALCULATE:
      return(XMDNodeCalculate.Create(stat));
    case XMGESTAT_DNODE_COLUMNCOMPUTE:
      return(XMDNodeColumnCompute.Create(stat));
    case XMGESTAT_DNODE_COLUMNSELECT:
      return(XMDNodeColumnSelect.Create(stat));
    case XMGESTAT_DNODE_DATAQUERY:
      return(XMDNodeDataQuery.Create(stat));
    default:
      logger.warn("Error: unknown stat for XMDNode.Create");
      return(null);
    }
  }

  public boolean FillInitialContent(XMGraph graph)
  {
    if (!super.FillInitialContent(graph))
    {
      return(false);
    }

    return(true);
  }

  public String toString()
  {
    return(super.toString() + ".XMDNode");
  }

  // Operation
  public String GetText()
  {
    return("XMGraphElement.XMNode.XMDNode");
  }

}
