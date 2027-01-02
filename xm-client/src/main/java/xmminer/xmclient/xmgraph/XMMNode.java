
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
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.*;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMMNode extends XMNode implements Serializable
{
  // @cc:careful 옛 저장본에 든 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(ProjectClassSerialVersionTest).
  private static final long serialVersionUID = 1670191585220778037L;
  private static final Logger logger = LoggerFactory.getLogger(XMMNode.class);

  // Constructors
  public XMMNode(int stat)
  {
    super(stat);
  }

  public static XMGraphElement Create(int stat)
  {
    switch (stat & XMGEFLAG_MNODE)
    {
    case XMGESTAT_MNODE_REGRESSION:
      return(XMMNodeRegression.Create(stat));
    case XMGESTAT_MNODE_ASSOCIATIONRULE:
      return(XMMNodeAssociationRule.Create(stat));
    case XMGESTAT_MNODE_SEQUENCERULE:
      return(XMMNodeSequenceRule.Create(stat));
    case XMGESTAT_MNODE_EPISODERULE:
      return(XMMNodeEpisodeRule.Create(stat));
    case XMGESTAT_MNODE_C45:
      return(XMMNodeC45.Create(stat));
    case XMGESTAT_MNODE_NEURALNETWORK:
      return(XMMNodeNeuralNetwork.Create(stat));
    default:
      logger.warn("Error: unknown stat for XMMNode.Create");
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
    return(super.toString() + ".XMMNode");
  }

  // Operation
  public String GetText()
  {
    return("XMGraphElement.XMNode.XMMNode");
  }

}