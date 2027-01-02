package xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Frame;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import xmminer.xmclient.XMText;
import xmminer.xmclient.xmlib.XMDialogFit;

// Column Compute의 진행 창입니다. 모양은 샘플링의 진행 창과 같습니다.
public class DNodeDialogPrgBar extends JDialog
{
  private static final long serialVersionUID = 1L;

  private final transient XMDNodeColumnCompute node;
  final JProgressBar jProgressBar1 = new JProgressBar();

  public DNodeDialogPrgBar(Frame frame, String title, boolean modal, XMDNodeColumnCompute node)
  {
    super(frame, title, modal);
    this.node = node;
    jbInit();
    pack();
  }

  private void jbInit()
  {
    JTextArea message = new JTextArea();
    message.setBackground(new Color(204, 204, 204));
    message.setEditable(false);
    JButton cancel = new JButton(XMText.get("dnode.cancel"));
    cancel.addActionListener(e -> node.StopRunning());
    JPanel center = new JPanel(new BorderLayout(5, 0));
    center.add(new JScrollPane(message), BorderLayout.CENTER);
    center.add(cancel, BorderLayout.EAST);
    jProgressBar1.setPreferredSize(new Dimension(300, 30));
    JPanel panel = new JPanel(new BorderLayout(0, 5));
    panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
    panel.add(jProgressBar1, BorderLayout.NORTH);
    panel.add(center, BorderLayout.CENTER);
    setResizable(false);
    XMDialogFit.install(this);
    getContentPane().add(panel);
  }
}
