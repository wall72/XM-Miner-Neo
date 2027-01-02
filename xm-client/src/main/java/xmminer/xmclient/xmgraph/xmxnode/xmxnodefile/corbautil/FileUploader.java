package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil;

import java.nio.file.Files;
import java.nio.file.Paths;
import javax.swing.JPanel;

import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmclient.rest.RemoteXNodeFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// 업로드는 REST 프록시가 4 MiB 조각으로 보냅니다(SPEC-20261224-rest-file-xnode REQ-9, REQ-11).
public class FileUploader {
  private static final Logger logger = LoggerFactory.getLogger(FileUploader.class);

  RemoteXNodeFile bxnodefile = null;

  public FileUploader(RemoteXNodeFile extractor)
  {
  	bxnodefile = extractor;
  }
  public String questionDialog(String oldfilename)
  {
  	return CXMDialog.getInputStringDialog(new JPanel(), oldfilename + "\n"
          + xmminer.xmclient.XMText.get("file.uploadQuestion"));
  }
  // 읽거나 보내지 못하면 false입니다.
  public boolean upload(String oldfilename, String name)
  {
    try {
      bxnodefile.fileUpload(name, Files.readAllBytes(Paths.get(oldfilename)));
    } catch (Exception e) {
      logger.error("upload failed", e);
      return false;
    }
    return true;
  }
}