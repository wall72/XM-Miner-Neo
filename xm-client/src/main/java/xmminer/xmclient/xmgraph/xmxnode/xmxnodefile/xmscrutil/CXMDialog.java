package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil;

import javax.swing.JPanel;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.ImageIcon;
import xmminer.xmclient.XMText;

public class CXMDialog //extends JPanel
{
	
	public static String selectLocation(JFrame frame,String[] loc, String initPos)
	{
    ImageIcon icon = null;//new ImageIcon("orange.gif");
		return (String)JOptionPane.showInputDialog(frame,
					XMText.get("file.chooseLocation"),
					XMText.get("file.title.extraction"),
					JOptionPane.PLAIN_MESSAGE,
					icon,
					loc,
					initPos);
	}
  public static String getInputStringDialog(JFrame frame, String msg)
  {
    return JOptionPane.showInputDialog(frame,
            XMText.get("file.inputString"),
            XMText.get("file.title.extraction"),
            JOptionPane.QUESTION_MESSAGE);
  }

	public static String selectType(JFrame frame,String[] type, String initPos)
	{
    ImageIcon icon = null;//new ImageIcon("orange.gif");
		return (String)JOptionPane.showInputDialog(frame,
					XMText.get("file.chooseType"),
					XMText.get("file.title.extraction"),
					JOptionPane.PLAIN_MESSAGE,
					icon,
					type,
					initPos);
	}

	public static void notReadyMessage(JPanel panel)
	{
		JOptionPane.showMessageDialog(panel,
					XMText.get("file.notReady"),
					XMText.get("file.title.extraction"),
					JOptionPane.INFORMATION_MESSAGE);
	}

	public static void msgDialog(JPanel panel, String msg)
	{
		JOptionPane.showMessageDialog(panel,
					XMText.get("file.sent"),
					XMText.get("file.title.extraction"),
					JOptionPane.INFORMATION_MESSAGE);
	}

	// 받은 메시지를 보이고, 없으면 기본 문구를 씁니다.
	static String errorText(String msg)
	{
		return msg == null || msg.isBlank() ? XMText.get("file.error") : msg;
	}

	public static void errorDialog(JPanel panel, String msg)
	{
		JOptionPane.showMessageDialog(panel,
					errorText(msg),
					XMText.get("file.title.extraction"),
					JOptionPane.ERROR_MESSAGE);
	}

	public static void errorDialog(JFrame frame, String msg)
	{
		JOptionPane.showMessageDialog(frame,
					errorText(msg),
					XMText.get("file.title.extraction"),
					JOptionPane.ERROR_MESSAGE);
	}

  public static int confirmExtractionDialog(JFrame frame, String datafile, String headerfile)
  {
    Object[] options = {XMText.get("file.yes"), XMText.get("file.no")};
    return JOptionPane.showOptionDialog(frame,
          XMText.get("file.newDataName") + datafile + "\n" + XMText.get("file.newHeaderName") + headerfile + "\n"
          + XMText.get("file.confirmCreate"),
          XMText.get("file.title.extraction"),
          JOptionPane.YES_NO_OPTION,
          JOptionPane.QUESTION_MESSAGE,
          null,
          options,
          options[0]);
  }

  public static int questionDialog(JPanel panel, String msg)
  {
    Object[] options = {XMText.get("file.yes"), XMText.get("file.no")};
    return JOptionPane.showOptionDialog(panel,
          msg,
          XMText.get("file.title.extraction"),
          JOptionPane.YES_NO_OPTION,
          JOptionPane.QUESTION_MESSAGE,
          null,
          options,
          options[0]);
  }

  public static int confirmExtractionDialog(JPanel panel, String datafile)
  {
    Object[] options = {XMText.get("file.yes"), XMText.get("file.no")};
    return JOptionPane.showOptionDialog(panel,
          XMText.get("file.newDataName") + datafile + "\n"
          + XMText.get("file.confirmCreate"),
          XMText.get("file.title.extraction"),
          JOptionPane.YES_NO_OPTION,
          JOptionPane.QUESTION_MESSAGE,
          null,
          options,
          options[0]);
  }

  public static String getInputStringDialog(JPanel panel, String msg)
  {
    return JOptionPane.showInputDialog(panel,
            XMText.get("file.inputString"),
            XMText.get("file.title.extraction"),
            JOptionPane.QUESTION_MESSAGE);
  }

}
