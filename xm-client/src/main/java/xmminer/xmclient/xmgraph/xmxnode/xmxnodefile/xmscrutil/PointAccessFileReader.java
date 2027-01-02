package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil;

import java.io.*;
import java.nio.charset.Charset;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.SourceCharset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// 서버 판독기의 사본입니다. 미리보기 줄은 서버 도우미 SourceCharset의 판별 결과(UTF-8 또는 CP949)로 풉니다.
// 예전에는 RandomAccessFile.readLine()의 Latin-1 문자열을 그대로 돌려줬습니다(SPEC-20261223-file-data-encoding REQ-6).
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

      if (!findex.hasNextIndex()) {
          try {
              long pos = findex.getLastIndex();
              logger.debug("next pos : {}", pos);
              datafile.seek(pos);
		          for (int i=0; i<numberOfLines; i++)   lines[i] = SourceCharset.readLine(datafile, charset);
              findex.addNewIndex(datafile.getFilePointer());
          } catch (IOException e) {}
      } else {
          try {
              long pos = findex.getNextIndex();
              logger.debug("next pos : {}", pos);
              datafile.seek(pos);
		          for (int i=0; i<numberOfLines; i++)   lines[i] = SourceCharset.readLine(datafile, charset);
          } catch (IOException e) {}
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
