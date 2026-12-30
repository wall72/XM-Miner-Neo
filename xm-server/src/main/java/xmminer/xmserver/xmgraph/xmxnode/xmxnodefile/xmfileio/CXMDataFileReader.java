package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;
import java.io.*;

// 원본은 SourceCharset으로 판별해 열고, 구분자는 바이트가 아니라 문자 단위로 찾습니다.
// 바이트 인덱스로 String을 자르면 한글 열에서 StringIndexOutOfBoundsException이 났습니다
// (SPEC-20261223-file-data-encoding REQ-1, REQ-4).
public class CXMDataFileReader
{
	private String filename = null;
	private String delimiter = null;
	private int numberOfColumns = -1;
	BufferedReader in = null;
	private int ignoreLinePointer = -1;

	public CXMDataFileReader(String fname, String d)
	{
		filename = fname;
		delimiter = d;
	}

	public void setIgnoreLinePointer(int i) { ignoreLinePointer = i; }
	public int getIgnoreLinePointer() { return ignoreLinePointer; }

	public int calNumberOfColumns()
	{
		try {
			BufferedReader fin = SourceCharset.open(filename);

			if (ignoreLinePointer >= 0)
				for (int i=0; i<= ignoreLinePointer; i++) fin.readLine();

			int columnCount = calculateColumnCount(fin.readLine());
			numberOfColumns = columnCount;
			fin.close();
			return columnCount;
		} catch (IOException e) {
			return -1;
		}
	}

	// 원본 파일의 index번째 줄(0부터)입니다. 그 줄이 없으면 null입니다.
	public String readLine(int index) throws IOException
	{
		try (BufferedReader fin = SourceCharset.open(filename)) {
			String line = fin.readLine();
			for (int i=0; i<index && line != null; i++) line = fin.readLine();
			return line;
		}
	}

	public void setNumberOfColumns(int numOfCols)
	{
		numberOfColumns = numOfCols;
	}

	public String[][] readRows(int numOfRows) throws IOException
	{
		String[][] rows = new String[numOfRows][numberOfColumns];
		int rowCount = 0;
		String line = null;

		if (in == null) {
			in = SourceCharset.open(filename);
		}

		if (ignoreLinePointer >= 0)
			for (int i=0; i<= ignoreLinePointer; i++) in.readLine();

		while ( ((line = in.readLine()) != null) && (rowCount <numOfRows) ) {
			String[] fields = CsvLine.split(line, delimiter);
			if (fields.length == numberOfColumns) {
				rows[rowCount] = fields;
				rowCount++;
			}// end of if
		}// end of while

		for (; rowCount<numOfRows; rowCount++) {
			for (int i=0; i<numberOfColumns; i++) {
				rows[rowCount][i] = new String("");
			}
		}
		return rows;
	}// end of readRows

	public void close() throws IOException
	{
		if (in != null) in.close();
	}

	// 구분자가 겹치지 않게 앞에서부터 셉니다. 빈 구분자는 레거시처럼 예외로 끝납니다(레거시는 delimiter[0]의 AIOOBE).
	private int calculateColumnCount(String line)
	{
		return CsvLine.split(line, delimiter).length;
	}

}
