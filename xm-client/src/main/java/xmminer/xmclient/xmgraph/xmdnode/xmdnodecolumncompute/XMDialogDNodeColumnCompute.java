package xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute;

import java.awt.Dimension;
import java.awt.Toolkit;

import javax.swing.JDialog;
import javax.swing.JFrame;

import xmminer.xmclient.xmlib.XMDialogFit;

// Column Compute 설정 창입니다(SPEC-20270102-column-compute D-12). 내용과 저장은 ColumnComputePanel이 맡습니다.
public class XMDialogDNodeColumnCompute extends JDialog
{
  private static final long serialVersionUID = 1L;

  public XMDialogDNodeColumnCompute(JFrame frame, String title, boolean modal, ColumnComputePanel panel)
  {
    super(frame, title, modal);
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    panel.close = this::dispose;
    getContentPane().add(panel);
    XMDialogFit.install(this);
    pack();
    Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
    setSize(Math.min(getWidth(), screen.width), Math.min(getHeight(), screen.height));
    // 더 줄이면 단추와 문구가 잘립니다. 키우면 표와 수식 영역이 늘어납니다.
    setMinimumSize(getSize());
    setLocation((screen.width - getWidth()) / 2, (screen.height - getHeight()) / 2);
  }
}
