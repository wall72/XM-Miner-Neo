package xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

// 고른 행의 번호로 출력 색인 하나를 만듭니다. 임시 파일에 다 쓴 뒤 close가 출력 자리로 옮깁니다. 열기, 쓰기, 닫기
// 가운데 하나라도 실패하면 IOException이고, 이때 discard를 부르면 이전 출력 색인이 그대로 남습니다.
// @cc:careful 예외를 삼키면 행이 빠진 출력이 실행 성공으로 저장됩니다.
public class XMDNodeNewIndexCreate
{
  private String root_path = System.getProperty("minerdir") + "/xmminer/user/";//"/XM-Miner/xmminer/user"); 수정 2002.09.22
  private String index_path = "/index/";
  private Path target;
  private Path temp;
  private OutputStream output;

  public XMDNodeNewIndexCreate()
  {

  }

  // 임시 파일이나 출력의 자리에 링크가 있으면 링크를 치우고 새 파일을 만듭니다. 링크가 가리키는 파일에는 쓰지 않습니다.
  public void setFileStatus(String project_name, String index_name) throws IOException
  {
      Path index = Path.of(root_path + project_name + index_path);
      target = index.resolve(index_name+".nidx");
      temp = index.resolve(index_name+".nidx.tmp");
      Files.deleteIfExists(temp);
      output = new BufferedOutputStream(Files.newOutputStream(temp, StandardOpenOption.CREATE_NEW,
              StandardOpenOption.WRITE));
  }

  // number는 입력의 행 색인에 적힌 행 번호 그대로입니다.
  public void setNewRowIndex(byte[] number) throws IOException
  {
      output.write(number);
  }

  // 다 쓴 색인을 출력 자리에 놓습니다.
  public void close() throws IOException
  {
      output.close();
      try
      {
          Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e)
        {
          Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
  }

  // 실패한 실행의 임시 파일을 치웁니다. close가 끝난 뒤에는 할 일이 없습니다.
  public void discard()
  {
      if (output != null)
      {
          try
          {
              output.close();
          } catch (IOException e)
            {
              // 이미 실패한 실행입니다. 남은 파일을 마저 치웁니다.
            }
          temp.toFile().delete();
      }
  }

}
