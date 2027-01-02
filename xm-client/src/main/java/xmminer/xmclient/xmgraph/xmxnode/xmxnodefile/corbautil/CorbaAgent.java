package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;

import xmminer.xmclient.rest.RemoteXNodeFile;

import javax.swing.JPanel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// 파일 X노드 대화상자들이 서버 객체를 부르는 통로입니다. 레거시 객체 대신 REST 프록시를 들고 있습니다
// (SPEC-20261224-rest-file-xnode REQ-11).
public class CorbaAgent {
  private static final Logger logger = LoggerFactory.getLogger(CorbaAgent.class);

  public RemoteXNodeFile bxnodefile = null;
  public String prjname = null;

  public CorbaAgent(RemoteXNodeFile xnodefile, String name)
  {
    bxnodefile = xnodefile;
    prjname = name;
  }

  public void extract(int id)
  {
      logger.debug("extract [ coabaagent ] is called");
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
  public boolean isExtracted()
  {
      return bxnodefile.isExtracted();
  }

  public RemoteXNodeFile getInterface() { return bxnodefile; }

  // 헤더 파일을 읽어 반영했으면 true입니다. 먼저 읽기만 해 보고, 실패하면 노드 설정을 바꾸지 않습니다.
  public boolean parcing(FilePath hdrdata) {
      try {
          XMXNodeFileInfo header = bxnodefile.readHeaderFile(hdrdata);
          if (header == null || header.delimiter == null || header.delimiter.isEmpty()) return false;
          bxnodefile.parcingHeaderFile(hdrdata);
          return true;
      } catch (Exception e) {
          logger.error("parcing failed: {}", e.getMessage());
          return false;
      }
  }
  public boolean parcing(String delimiter, int i, int j) {
      try {
          bxnodefile.parcing(delimiter, i, j);
          return true;
      } catch (Exception e) {
          logger.error("parcing failed: {}", e.getMessage());
          return false;
      }
  }
  public void setAllInfo(XMXNodeFileInfo info) {
      try {
          bxnodefile.setAllInfo(info);
      } catch (Exception e) {
          //System.out.println(e.getMessage());
          logger.error("setAllInfo failed", e);
      }
  }
  public XMXNodeFileInfo getAllInfo() {
      return bxnodefile.getAllInfo();
  }
}
