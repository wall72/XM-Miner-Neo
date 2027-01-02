package xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import xmminer.xmlib.xmfileprocess.*;

// 고른 행의 번호로 출력 색인을 만듭니다. 임시 파일에 다 쓴 뒤 close가 출력 자리로 옮깁니다. 열기, 읽기, 쓰기, 닫기
// 가운데 하나라도 실패하면 IOException이고, 이때 discard를 부르면 이전 출력 색인이 그대로 남습니다.
// @cc:careful 예외를 삼키면 행이 빠진 출력이 실행 성공으로 저장됩니다.
public class XMDNodeNewIndexCreate
{
  private String root_path = System.getProperty("minerdir") + "/xmminer/user/";//"/XM-Miner/xmminer/user"); 수정 2002.09.22
  private String index_path = "/index/";
  private CXMNullCheck cnc = new CXMNullCheck();
  private List<IndexCopy> copies = new ArrayList<>();

  // 색인 파일 하나를 옮겨 적습니다.
  private static class IndexCopy
  {
      private final Path target;
      private final Path temp;
      private final RandomAccessFile input;
      private final byte[] number;
      private OutputStream output;

      IndexCopy(Path source, Path target, int row_numbers) throws IOException
      {
          this.target = target;
          temp = target.resolveSibling(target.getFileName()+".tmp");
          input = new RandomAccessFile(source.toFile(),"r");
          // 입력이 0행이면 옮길 번호가 없습니다.
          number = new byte[row_numbers==0 ? 0 : (int) (input.length()/row_numbers)];
      }

      void openOutput() throws IOException
      {
          Files.deleteIfExists(temp);
          output = new BufferedOutputStream(Files.newOutputStream(temp, StandardOpenOption.CREATE_NEW,
                  StandardOpenOption.WRITE));
      }

      void copy(int row_number) throws IOException
      {
          input.seek((long) (row_number-1)*number.length);
          input.readFully(number);
          output.write(number);
      }

      void closeStreams() throws IOException
      {
          try (input; OutputStream written = output)
          {
          }
      }

      void place() throws IOException
      {
          try
          {
              Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
          } catch (AtomicMoveNotSupportedException e)
            {
              Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
      }
  }

  public XMDNodeNewIndexCreate()
  {

  }

  public void setFileStatus(String project_name, String next_arc, String row_index, String new_row_index, int row_numbers)
      throws IOException
  {
      Path index = Path.of(root_path + project_name + index_path);
      open(index, row_index, next_arc, row_numbers);
      if (!cnc.nullCheck(new_row_index))
      {
           open(index, new_row_index, "new_"+next_arc, row_numbers);
      }
  }

  private void open(Path index, String source, String target, int row_numbers) throws IOException
  {
      IndexCopy copy = new IndexCopy(index.resolve(source+".nidx"), index.resolve(target+".nidx"), row_numbers);
      copies.add(copy);
      copy.openOutput();
  }

  public void setNewRowIndex(int row_number) throws IOException
  {
      for (IndexCopy copy : copies)
      {
          copy.copy(row_number);
      }
  }

  // 다 쓴 색인을 출력 자리에 놓습니다.
  public void close() throws IOException
  {
      for (IndexCopy copy : copies)
      {
          copy.closeStreams();
      }
      for (IndexCopy copy : copies)
      {
          copy.place();
      }
      copies.clear();
  }

  // close까지 마치지 못한 임시 파일을 치웁니다. close가 끝난 뒤에는 할 일이 없습니다.
  public void discard()
  {
      for (IndexCopy copy : copies)
      {
          try
          {
              copy.closeStreams();
          } catch (IOException e)
            {
              // 이미 실패한 실행입니다. 남은 파일을 마저 치웁니다.
            }
          copy.temp.toFile().delete();
      }
      copies.clear();
  }

}
