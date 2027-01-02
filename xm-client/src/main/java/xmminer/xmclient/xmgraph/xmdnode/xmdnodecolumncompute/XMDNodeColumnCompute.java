package xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute;

import java.util.function.BiConsumer;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JProgressBar;

import xmminer.xmclient.xmgraph.XMDNode;
import xmminer.xmclient.xmgraph.XMGraphElement;

// Column Compute 노드입니다(SPEC-20270102-column-compute).
public class XMDNodeColumnCompute extends XMDNode
{
  private static final long serialVersionUID = 1L;

  transient JDialog m_dialog;

  public static BiConsumer<JFrame, String> connectionNotice = (owner, message) -> { };

  public XMDNodeColumnCompute(int stat)
  {
    super(stat);
  }

  public static XMGraphElement Create(int stat)
  {
    return(new XMDNodeColumnCompute(stat));
  }

  protected void showWarning(JFrame frame, String message, String title)
  {
  }

  protected void showDialog(JFrame frame, ColumnComputePanel panel)
  {
  }

  protected void showProgress(JFrame frame, Thread run)
  {
  }

  protected void followProgress(Thread run, JProgressBar bar, Runnable close)
  {
  }

  public void StopRunning()
  {
  }
}
