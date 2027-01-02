package xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule;

import java.util.function.Consumer;

import javax.swing.JPanel;

import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmclient.rest.RemoteMNodeEpisodeRule;

// Episode Rule 설정 창의 내용입니다(SPEC-20270102-episode-rule REQ-2, REQ-3).
public class EpisodeRulePanel extends JPanel
{
  private static final long serialVersionUID = 1L;

  public transient Consumer<String> notice = message -> { };
  public transient Runnable close = () -> { };

  public EpisodeRulePanel(RemoteMNodeEpisodeRule server, String[] columns, String[] types,
      EpisodeSettingRequest settings)
  {
  }

  public boolean isSaved()
  {
    return false;
  }
}
