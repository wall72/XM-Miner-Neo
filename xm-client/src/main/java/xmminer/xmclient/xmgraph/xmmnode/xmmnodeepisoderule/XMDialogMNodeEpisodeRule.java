package xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule;

import java.awt.Dimension;
import java.awt.Toolkit;

import javax.swing.JDialog;
import javax.swing.JFrame;

import xmminer.xmclient.xmlib.XMDialogFit;

// Episode Rule 설정 창입니다(SPEC-20270102-episode-rule REQ-2). 내용과 저장은 EpisodeRulePanel이 맡습니다.
public class XMDialogMNodeEpisodeRule extends JDialog
{
  private static final long serialVersionUID = 1L;

  public XMDialogMNodeEpisodeRule(JFrame frame, String title, boolean modal, EpisodeRulePanel panel)
  {
    super(frame, title, modal);
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    panel.close = this::dispose;
    getContentPane().add(panel);
    XMDialogFit.install(this);
    pack();
    Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
    setSize(Math.min(getWidth(), screen.width), Math.min(getHeight(), screen.height));
    // 더 줄이면 단추와 문구가 잘립니다. 키우면 컬럼 표가 늘어납니다.
    setMinimumSize(getSize());
    setLocation((screen.width - getWidth()) / 2, (screen.height - getHeight()) / 2);
  }
}
