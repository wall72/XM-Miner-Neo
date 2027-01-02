package xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute;

import java.util.function.Consumer;

import javax.swing.JPanel;

import xmminer.xmclient.rest.RemoteDNodeColumnCompute;

// Column Compute 설정 창의 내용입니다(SPEC-20270102-column-compute REQ-2, REQ-3, D-12).
public class ColumnComputePanel extends JPanel
{
  private static final long serialVersionUID = 1L;

  public transient Consumer<String> notice = message -> { };
  public transient Runnable close = () -> { };

  public ColumnComputePanel(RemoteDNodeColumnCompute server, String[] columns, String[] types, String name,
      String formula)
  {
  }

  public boolean isSaved()
  {
    return false;
  }
}
