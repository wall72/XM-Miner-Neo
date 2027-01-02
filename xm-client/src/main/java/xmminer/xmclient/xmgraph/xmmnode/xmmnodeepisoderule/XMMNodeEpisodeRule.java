package xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule;

import java.util.function.BiConsumer;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JProgressBar;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMMNode;

// Episode Rule 노드입니다(SPEC-20270102-episode-rule).
public class XMMNodeEpisodeRule extends XMMNode
{
  private static final long serialVersionUID = 1L;

  transient JDialog m_dialog;

  public static BiConsumer<JFrame, String> connectionNotice = (owner, message) -> { };

  public XMMNodeEpisodeRule(int stat)
  {
    super(stat);
  }

  public static XMGraphElement Create(int stat)
  {
    return(new XMMNodeEpisodeRule(stat));
  }

  protected void showWarning(JFrame frame, String message, String title)
  {
  }

  protected void showDialog(JFrame frame, EpisodeRulePanel panel)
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
