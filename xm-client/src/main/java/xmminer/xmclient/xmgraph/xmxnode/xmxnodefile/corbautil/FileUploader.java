package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil;

import java.nio.file.Files;
import java.nio.file.Paths;
import javax.swing.JPanel;

import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmclient.rest.RemoteXNodeFile;

// 업로드는 REST 프록시가 4 MiB 조각으로 보냅니다(SPEC-20261224-rest-file-xnode REQ-9, REQ-11).
public class FileUploader {

  RemoteXNodeFile bxnodefile = null;

  public FileUploader(RemoteXNodeFile extractor)
  {
  	bxnodefile = extractor;
  }
  public String questionDialog(String oldfilename)
  {
  	return CXMDialog.getInputStringDialog(new JPanel(), oldfilename + "\n"
          + "이 파일을 서버로 Upload 하시겠습니까? \n 그러시다면 서버에서의 파일 이름을 입력해주십시오.");
  }
  // 읽거나 보내지 못하면 false입니다.
  public boolean upload(String oldfilename, String name)
  {
    try {
      bxnodefile.fileUpload(name, Files.readAllBytes(Paths.get(oldfilename)));
    } catch (Exception e) {
      e.printStackTrace();
      return false;
    }
    return true;
  }
}