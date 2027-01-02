package xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule;

import java.awt.Dimension;
import java.awt.Toolkit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import xmminer.xmapi.EpisodeCodes;
import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.RemoteMNodeEpisodeRule;
import xmminer.xmclient.rest.XmApiException;
import xmminer.xmclient.xmgraph.XMDialogGraphElement;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMMNode;
import xmminer.xmclient.xmgraph.XMNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Episode Rule 노드입니다(SPEC-20270102-episode-rule). 시간 창에서 자주 나오는 순서 있는 규칙을 찾습니다.
// 결과는 뒤 데이터 노드의 표이므로 Show Rule 메뉴가 없습니다. 설정은 서버의 메타 파일에 있고, 프로젝트 파일에는 노드만
// 저장합니다.
public class XMMNodeEpisodeRule extends XMMNode
{
  private static final Logger logger = LoggerFactory.getLogger(XMMNodeEpisodeRule.class);

  // @cc:careful 저장본에 드는 값입니다. 바꾸면 저장한 프로젝트가 열리지 않습니다(SPEC-20270102-episode-rule REQ-10).
  private static final long serialVersionUID = 1L;

  // 진행 창을 먼저 닫아 실행이 끝나는 것을 보지 못했습니다. 서버의 결과 값(EpisodeCodes)과 겹치지 않습니다.
  private static final int NOT_FINISHED = -2;

  private static final long PROGRESS_MILLIS = 100;

  // 노드와 설정 창이 함께 쓰는 REST 프록시입니다.
  transient RemoteMNodeEpisodeRule m_sMNodeEpisode;
  transient JDialog m_dialog;
  transient Thread m_threadRun;
  transient int m_pbMin;
  transient int m_pbMax;

  // 연결 안내를 띄우는 곳입니다. headless 테스트가 기록기로 바꿔 끼웁니다.
  // @cc:careful 제품 코드에서는 바꾸지 않습니다. 바꾼 테스트는 끝나면 원래 값으로 되돌립니다.
  public static BiConsumer<JFrame, String> connectionNotice = (owner, message) -> JOptionPane.showMessageDialog(owner,
      message, XMText.get("notice.initError"), JOptionPane.WARNING_MESSAGE);

  public XMMNodeEpisodeRule(int stat)
  {
    super(stat);
  }

  public static XMGraphElement Create(int stat)
  {
    return(new XMMNodeEpisodeRule(stat));
  }

  public String toString()
  {
    return("XMMNodeEpisodeRule");
  }

  public String GetText()
  {
    return(XMText.get("node.episode"));
  }

  // 입력과 출력은 하나씩입니다.
  public int OnConnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    int err = super.OnConnectedFrom(frame, graph, element);
    return(err != 0 ? err : GetInCount(graph) >= 1 ? -1 : 0);
  }

  public int OnConnectedTo(JFrame frame, XMGraph graph, XMGraphElement element)
  {
    int err = super.OnConnectedTo(frame, graph, element);
    return(err != 0 ? err : GetOutCount(graph) >= 1 ? -1 : 0);
  }

  public int SetSchema(XMGraph graph)
  {
    if (GetInElement(0, graph) == null)
    {
      logger.warn("Input node is not defined.");
      return(XMGESTAT_RUN_ERROR);
    }
    if (GetOutElement(0, graph) == null)
    {
      logger.warn("Output node is not defined.");
      return(XMGESTAT_RUN_ERROR);
    }
    return(0);
  }

  private void SetCORBA()
  {
    if (m_sMNodeEpisode == null)
    {
      m_sMNodeEpisode = new RemoteMNodeEpisodeRule();
    }
  }

  private boolean isConnected(JFrame frame, XMGraph graph)
  {
    if (GetInElement(0, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noInput"));
      return(false);
    }
    if (GetOutElement(0, graph) == null)
    {
      connectionNotice.accept(frame, XMText.get("notice.noOutput"));
      return(false);
    }
    return(true);
  }

  private int setFileStatus(XMGraph graph, String job)
  {
    return(m_sMNodeEpisode.setFileStatus(graph.GetProjectName(), "arc" + GetInElement(0, graph).GetUniqueId(),
        "arc" + GetOutElement(0, graph).GetUniqueId(), job));
  }

  // protected: headless 테스트가 기록기로 덮어씁니다.
  protected void showWarning(JFrame frame, String message, String title)
  {
    JOptionPane.showMessageDialog(frame, message, title, JOptionPane.WARNING_MESSAGE);
  }

  // Edit
  public int Edit(JFrame frame, XMGraph graph)
  {
    if (!isConnected(frame, graph))
    {
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    XMNode errNode;
    if ((errNode = GetSchema(graph)) != null)
    {
      // @cc:careful JOptionPane은 <html>로 시작하는 줄을 HTML로 그립니다. 노드 이름은 프로젝트 파일에서 오므로
      // 줄을 나누지 못하게 합니다.
      showWarning(frame, XMText.singleLine(XMText.format("notice.cannotGetSchema", errNode.GetName())),
          XMText.get("notice.initError"));
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    SetCORBA();
    EpisodeRulePanel panel = openPanel(graph);
    if (panel == null)
    {
      showWarning(frame, XMText.get("dnode.compute.openFailed"), XMText.get("notice.initError"));
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    showDialog(frame, panel);
    if (!panel.isSaved())
    {
      return(XMGESTAT_EDIT_NOCHANGE);
    }
    // 설정을 바꿔 저장하면 서버가 지난 결과를 지웁니다. 노드의 오른쪽 클릭 메뉴는 실행 상태를 되돌리지 않으므로 여기서 합니다.
    SetStatRun(XMGESTAT_RUN_NORUN);
    return(XMGESTAT_EDIT_CRITICALCHANGE);
  }

  // 입력 컬럼과 저장한 설정을 읽어 창의 내용을 만듭니다. 읽지 못하면 null입니다.
  private EpisodeRulePanel openPanel(XMGraph graph)
  {
    try
    {
      RemoteMNodeEpisodeRule server = m_sMNodeEpisode;
      return(setFileStatus(graph, "edit") != EpisodeCodes.RESULT_OK ? null : new EpisodeRulePanel(server,
          server.getColumnList(), server.getColumnType(), server.getSettings()));
    }
    catch (XmApiException e)
    {
      return(null);
    }
  }

  // 설정 창을 띄우고 닫힐 때까지 기다립니다. protected: headless 테스트가 창 없이 panel을 움직입니다.
  protected void showDialog(JFrame frame, EpisodeRulePanel panel)
  {
    new XMDialogMNodeEpisodeRule(frame, XMText.get("mnode.episode.title"), true, panel).setVisible(true);
  }

  // Run
  public int Run(JFrame frame, XMGraph graph)
  {
    if (!isConnected(frame, graph))
    {
      return(XMGESTAT_RUN_NORUN);
    }
    SetCORBA();
    int result = runOnServer(frame, graph);
    switch (result)
    {
    case EpisodeCodes.RESULT_OK:
      return(XMGESTAT_RUN_SUCCESS);
    case EpisodeCodes.RESULT_STOPPED:
      return(XMGESTAT_RUN_NORUN);
    case NOT_FINISHED:
      StopRunning();
      return(XMGESTAT_RUN_NORUN);
    default:
      // 모르는 값은 이유 없는 실패입니다.
      boolean known = result > 0 && result <= EpisodeCodes.RESULT_LIMIT_RULES;
      showWarning(frame, XMText.get("mnode.episode.result." + (known ? result : EpisodeCodes.RESULT_FAILED)),
          XMText.get("dnode.run.errorTitle"));
      return(XMGESTAT_RUN_ERROR);
    }
  }

  // EpisodeCodes의 RESULT_*나 NOT_FINISHED입니다.
  private int runOnServer(JFrame frame, XMGraph graph)
  {
    // 진행 창을 닫아 멈추는 중입니다. 지금 새로 시작하면 InitializeRunning이 그 중지를 지웁니다.
    if (m_threadRun != null && m_threadRun.isAlive())
    {
      return(EpisodeCodes.RESULT_FAILED);
    }
    // 창을 먼저 닫으면 스레드가 나중에 값을 적습니다. 다음 실행과 섞이지 않게 실행마다 따로 둡니다.
    AtomicInteger result = new AtomicInteger(NOT_FINISHED);
    RemoteMNodeEpisodeRule server = m_sMNodeEpisode;
    try
    {
      int ready = setFileStatus(graph, "run");
      if (ready != EpisodeCodes.RESULT_OK)
      {
        return(ready);
      }
      m_pbMin = server.GetPBMin();
      m_pbMax = server.GetPBMax();
      server.InitializeRunning();
    }
    catch (XmApiException e)
    {
      return(EpisodeCodes.RESULT_FAILED);
    }
    m_threadRun = new Thread(() -> {
      try
      {
        result.set(server.Run());
      }
      // 거절(RUN_ACTIVE 등)과 연결 실패는 실패입니다.
      catch (RuntimeException e)
      {
        result.set(EpisodeCodes.RESULT_FAILED);
      }
    });
    showProgress(frame, m_threadRun);
    return(result.get());
  }

  // 진행 창을 띄우고 run을 시작합니다. 창이 닫히면 돌아옵니다. protected: headless 테스트가 창 없이 run만 돌립니다.
  protected void showProgress(JFrame frame, Thread run)
  {
    XMDialogGraphElement dialog = new XMDialogGraphElement(frame, this, XMText.get("mnode.episode.learning"), true);
    m_dialog = dialog;
    dialog.setSize(400, 120);
    Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
    dialog.setLocation((screen.width - dialog.getWidth()) / 2, (screen.height - dialog.getHeight()) / 2);
    run.start();
    new Thread(() -> followProgress(run, dialog.jProgressBar1, dialog::dispose)).start();
    dialog.setVisible(true);
  }

  // run이 끝날 때까지 진행 값을 보이고 창을 닫습니다. 진행 값을 못 읽어도 창은 run이 끝나면 닫힙니다.
  // @cc:careful 창은 이벤트 스레드에서 닫습니다. 바로 닫으면 창이 뜨기 전에 끝난 실행에서 모달 창이 닫히지 않습니다.
  protected void followProgress(Thread run, JProgressBar bar, Runnable close)
  {
    SwingUtilities.invokeLater(() -> {
      bar.setMinimum(m_pbMin);
      bar.setMaximum(m_pbMax);
    });
    try
    {
      while (run.isAlive())
      {
        showValue(bar);
        run.join(PROGRESS_MILLIS);
      }
    }
    catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();
    }
    SwingUtilities.invokeLater(close);
  }

  private void showValue(JProgressBar bar)
  {
    try
    {
      int value = m_sMNodeEpisode.GetPBValue();
      SwingUtilities.invokeLater(() -> bar.setValue(value));
    }
    catch (XmApiException e)
    {
      // 다음 차례에 다시 읽습니다.
    }
  }

  public boolean IsRunning()
  {
    return(m_sMNodeEpisode != null && m_sMNodeEpisode.IsRunning());
  }

  // 중지를 전하지 못하면 실행은 계속되고, 그 결과는 Run이 알립니다.
  public void StopRunning()
  {
    try
    {
      m_sMNodeEpisode.StopRunning();
    }
    catch (XmApiException e)
    {
      logger.error("Cannot stop the run.");
    }
  }
}
