package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;

import xmminer.xmclient.rest.RemoteXNodeFile;

import javax.swing.JPanel;

// 파일 X노드 대화상자들이 서버 객체를 부르는 통로입니다. 레거시 객체 대신 REST 프록시를 들고 있습니다
// (SPEC-20261224-rest-file-xnode REQ-11).
public class CorbaAgent {

  public RemoteXNodeFile bxnodefile = null;
  public String prjname = null;

  public CorbaAgent(RemoteXNodeFile xnodefile, String name)
  {
    bxnodefile = xnodefile;
    prjname = name;
  }

  public void extract(int id)
  {
      System.out.println("extract [ coabaagent ] is called");
      bxnodefile.PerformRunning(id);
  }

  public void stop()
  {
      bxnodefile.stop();
  }
  public int getRate()
  {
      return bxnodefile.getProcessedRate();
  }

  public RemoteXNodeFile getInterface() { return bxnodefile; }

  public void parcing(FilePath hdrdata) {
      try {
          bxnodefile.parcingHeaderFile(hdrdata);
      } catch (Exception e) {
          System.out.println(e.getMessage());
      }
  }
  public void parcing(String delimiter, int i, int j) {
      try {
          bxnodefile.parcing(delimiter, i, j);
      } catch (Exception e) {
          System.out.println(e.getMessage());
      }
  }
  public void setAllInfo(XMXNodeFileInfo info) {
      try {
          bxnodefile.setAllInfo(info);
      } catch (Exception e) {
          //System.out.println(e.getMessage());
          e.printStackTrace();
      }
  }
  public XMXNodeFileInfo getAllInfo() {
      return bxnodefile.getAllInfo();
  }
}
