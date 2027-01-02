package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;
import java.io.*;
import java.nio.charset.Charset;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// 미리보기 줄은 원본 판별 결과(UTF-8 또는 CP949)로 풉니다. 예전에는 다음 줄이 KSC5601, 이전 줄이 Latin-1로
// 고정되어 있었습니다(SPEC-20261223-file-data-encoding REQ-6).
public class PointAccessFileReader {
  private static final Logger logger = LoggerFactory.getLogger(PointAccessFileReader.class);

  RandomAccessFile datafile;
	FileIndex findex;
	int numberOfLines;
	Charset charset;

	public PointAccessFileReader(String datafilename, int numOfLines)
	{
    try {
		  datafile = new RandomAccessFile(datafilename, "r");
      findex = new FileIndex(datafile.getFilePointer());
		  numberOfLines = numOfLines;
		  charset = SourceCharset.detect(datafilename);
    } catch (FileNotFoundException e) {}
    catch (IOException e) {}
	}

	public PointAccessFileReader(String datafilename, int numOfLines, FileIndex fi)
	{
    try {
		  datafile = new RandomAccessFile(datafilename, "r");
		  findex = fi;
		  numberOfLines = numOfLines;
		  charset = SourceCharset.detect(datafilename);

//      datafile.seek(fi.current);
    } catch (FileNotFoundException e) {}
    catch (IOException e) {}
	}

	public String[] readNextLines()
  {
		  String[] lines = new String[numberOfLines];
         int i = 0;

      if (!findex.hasNextIndex()) {
          try {
              long pos = findex.getLastIndex();
//              System.out.println("next pos : " + pos);
              datafile.seek(pos);
		        for (i=0; i<numberOfLines; i++) {
                  lines[i] = SourceCharset.readLine(datafile, charset);
                  // 파일 끝: 읽은 줄까지만 돌려줍니다(예전 NullPointerException 처리와 같습니다).
                  if (lines[i] == null) return Arrays.copyOf(lines, i);
              }
              findex.addNewIndex(datafile.getFilePointer());
          } catch (IOException e) {
          		logger.error("readNextLines failed: {}", e.getMessage());
          } catch (NullPointerException e) {
          		String[] tlines = new String[i];
          		for (int j=0; j<i; j++) tlines[j] = lines[j];
          		return tlines;
          }
      } else {
          try {
              long pos = findex.getNextIndex();
//              System.out.println("next pos : " + pos);
              datafile.seek(pos);
		        for (i=0; i<numberOfLines; i++) {
                  lines[i] = SourceCharset.readLine(datafile, charset);
                  if (lines[i] == null) return Arrays.copyOf(lines, i);
              }
          } catch (IOException e) {
          		logger.error("readNextLines failed: {}", e.getMessage());
          } catch (NullPointerException e) {
          		String[] tlines = new String[i];
          		for (int j=0; j<i; j++) tlines[j] = lines[j];
          		return tlines;
          }
      }

      return lines;
	}
  public String[] readPreviousLines()
  {
		  String[] lines = new String[numberOfLines];


          try {
              long pos = findex.getPreviousIndex();
              logger.debug("prev pos : {}", pos);
              datafile.seek(pos);
		          for (int i=0; i<numberOfLines; i++)   lines[i] = SourceCharset.readLine(datafile, charset);
          } catch (IOException e) {}


      return lines;
  }

  public FileIndex close()
  {
    try {
      datafile.close();
    } catch (IOException e) {}
    return findex;
  }
}
