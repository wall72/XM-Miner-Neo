/*
 *	programmed by Lee Hyun-Young : 2000. 4. 15
 */
package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Hashtable;
import java.util.TreeSet;
import java.util.Set;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmutil.CXMMetaDataSaver;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.CsvLine;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.SourceCharset;

public class ExtractRunner 
{

  	Hashtable enumList = new Hashtable();		// enumeration 타입에 대한 미생성 목록을 가지고 있다. 진행과정에서 생성
  	byte[] NULL_VALUE = "-".getBytes();
  	int rowUnit = 5;												// row index에 대한 byte 사이즈 단위, 최대값이 5로 fix되어 있음  
	final int MAX_ENUM_VALUES = 4096;			// 
	SimpleDateFormat dFormatter = null;
	int dateCount = 0;
	
  	// enumeration type들을 위한 list를 초기화한다.
  	// columnInfo에 이미 리스트가 존재하면 그것을 사용, 존재하지 않을면 새로 생성할 enumList에 추가
  	private void initNewEnumerationList(CXMColumnInfoManager colsInfo)
  	{
      		final String ENUMERATION = "ENUMERATION";
      		for (int i=0; i<colsInfo.numberOfColumns; i++) {
          		// column type이 enumeration 이면
          		if (colsInfo.colsInfoList[i].type.equals(ENUMERATION)) {
              			// column name이 필터링 정보의 키에 존재하지 않으면
              			if (!colsInfo.filterInfo.containsKey(colsInfo.colsInfoList[i].name)) {
                  				// 새로 생성할 enumeration list에 추가
//                  				System.out.println("# key is " + colsInfo.colsInfoList[i].name);
                  				enumList.put(colsInfo.colsInfoList[i].name, new TreeSet());
              			}// end of if
          		} else if (colsInfo.colsInfoList[i].type.equals("DATE")) {
							dateCount++;
          		}// end of if
      		}// end of for
  	}// end of initNewEnumerationList
  
 	// 데이터의 전체 row를 계산한다. 
 	public long calculateNumberOfLines(String filename)
  	{
    		System.out.println("\n calculate number of rows.....");
    		long count = 0;
    		try {
      				FileInputStream fi = new FileInputStream(filename);

      				byte[] b = "\n".getBytes();
      				byte crlf = b[0];
      				byte inbuffer[] = new byte[4096];

      				while (fi.available() > 0) {
          				int n = fi.read(inbuffer);
          				for (int i=0; i<n; i++) {
            						if (inbuffer[i] == crlf) {
              							count ++;
//              							if ( (count%500) == 0 ) System.out.print(count + "-");
            						}
          				}// end of for
      				} //end of while

      				fi.close();
    		} catch (Exception e) {
      				e.printStackTrace();
    		}
    		System.out.println("\n calculation end.......\n");
    		return count;  	
  	}// end of calculateNumberOfLines

	// 같은 설정으로 끝까지 추출할 때 데이터 행이 되는 줄의 수입니다. 원본을 읽지 못하면 0입니다.
	// extract의 줄 판정을 그대로 쓰고 파일은 쓰지 않습니다(SPEC-20261225-file-node-row-count REQ-1~REQ-3).
	// 판정이 상태(enumList, dateCount)를 쌓으므로 새 인스턴스에서 한 번만 부릅니다.
	public long countRows(String datafilename, CXMColumnInfoManager colsInfo, byte[] inColumnDelimiter,
			byte[] nullvalue, String datePattern, int ignoreLinePointer)
	{
		try {
			return extract(datafilename, null, null, colsInfo, inColumnDelimiter, nullvalue, new Keeper(),
					dateFormatter(datePattern), ignoreLinePointer, "count");
		} catch (RuntimeException e) {
			e.printStackTrace();
			return 0;
		}
	}

	public static SimpleDateFormat dateFormatter(String datePattern)
	{
		return new SimpleDateFormat(datePattern, java.util.Locale.KOREA);
	}

	// outfilepath가 null이면 세기 전용이라 버립니다.
	private static OutputStream output(String outfilepath, String folder, String name, String extension)
			throws FileNotFoundException
	{
		if (outfilepath == null) return OutputStream.nullOutputStream();
		return new FileOutputStream(outfilepath + folder + name + extension);
	}

  	public long extract(String datafilename, 								// source data filename
  									String outfilepath,						// new filename for extracted data
  									String outputnodename,
    								CXMColumnInfoManager colsInfo, 		// meta information
    								byte[] inColumnDelimiter, 						// column delimiter for source data file
    								byte[] nullvalue, 									// null value sign for source data file
    								Keeper keeper,										// 계속 진행할지 여부를 문의하기 위한 상태 플러그 내장
    								SimpleDateFormat formatter, 
    								int ignoreLinePointer, 
    								String prjname)			
  	{
    		System.out.println("extract is called. project name is " + prjname +  
    			" \n source filename is " + datafilename + " new name is " + outputnodename);
    		NULL_VALUE = nullvalue;
    		dFormatter = formatter;
    		String ERROR_FILE_EXTENTION = ".err";
    		byte[] CRLF = "\n".getBytes();
    		String delimiter = new String(inColumnDelimiter);
    		byte[] ERR_DEL = " : ".getBytes();
    		long numberOfLines = -1;
    		
    		try {
        			initNewEnumerationList(colsInfo);
			// 진행률용 줄 수입니다. 세기 전용에는 진행률이 없어 원본을 한 번 덜 읽습니다.
			if (outfilepath != null) {
				numberOfLines = calculateNumberOfLines(datafilename) - ignoreLinePointer + 1;
				System.out.println("\n number of all lines is " + numberOfLines);
				keeper.initCalculateRate(numberOfLines);
			}
    		} catch (Exception e) {
       			System.out.print("initialize new enumeration list...");
       			e.printStackTrace();
       			return 0;
    		}
    
    		int lineUnit = 1000;					// 줄 단위 (화면에 진행상태 출력, Keeper에 진행상태 기록, row index file write 단위) 
    		long rowStartPosition = 0;		//
    		String line;								// 읽어들인 문자열을 간진
    		byte inBuffer[];						// 읽어들인 문자열에 대한 byte[]
    		byte outBuffer[];					// out byte arrray
    		byte rowIndexBuffer[] = new byte [rowUnit*lineUnit];	// row index를 가지고 있는 배열
    		int rowIndexBufferIndex = 0;			// 위 배열에 대한 index
    		int sindex, slength;  // index for inBuffer ( point column start, column length )
    		int numberOfColumns = colsInfo.numberOfColumns;
    		int columnLocList[][] = new int[numberOfColumns][2];  //0:시작위치 1:length
    		int columnCount = 0;				// 컬럼 수
    		long lineCount = 0;					// 라인 수
    		long errLineCount = 0;			// 오류 라인 수
    		boolean checkResult = true;		// 현재의 줄이 오류가 있는지 없는 지 (true : 정상, false : 오류 발생)


    		try {
					// 원본은 UTF-8 또는 CP949로 판별해 열고 BOM을 건너뜁니다(SPEC-20261223-file-data-encoding REQ-1, REQ-3).
					BufferedReader fin = SourceCharset.open(datafilename);
					OutputStream fout = output(outfilepath, "data/", outputnodename, ".data");
					OutputStream foutCidx = output(outfilepath, "index/", outputnodename, ".cidx");
					OutputStream foutRidx = output(outfilepath, "index/", outputnodename, ".ridx");
					OutputStream fouterr = output(outfilepath, "index/", outputnodename, ERROR_FILE_EXTENTION);

        			for (int i=0; i<=ignoreLinePointer; i++) {
        					fin.readLine();
        			}
        		
        			while( 		 ((line = fin.readLine()) != null) 
        						&& (keeper.keepRunning()) 
        					) {  

							// .err에는 원본 줄을 적습니다. 값은 컬럼명·미리보기와 같은 규칙(CsvLine)으로 나눈 필드를 구분자 없이
							// 이어 붙인 inBuffer에서 읽습니다(SPEC-20261230-file-extractor-fixes REQ-3).
							// arc의 .data는 UTF-8로 씁니다(SPEC-20261223-file-data-encoding REQ-5, D-3).
							String[] fields = CsvLine.split(line, delimiter);
							byte[] lineBuffer = line.getBytes(StandardCharsets.UTF_8);
							int fieldStart[] = new int[fields.length];
							ByteArrayOutputStream values = new ByteArrayOutputStream(lineBuffer.length);
							for (int i=0; i<fields.length; i++) {
								fieldStart[i] = values.size();
								values.writeBytes(fields[i].getBytes(StandardCharsets.UTF_8));
							}
							inBuffer = values.toByteArray();
            				line = null;

            				for (int i=0; i<fields.length-1; i++) {
                   						if (columnCount >= numberOfColumns)  {
                   								checkResult = false;
                   								break;
                   						}
										sindex = fieldStart[i];
										slength = fieldStart[i+1] - sindex;
                   						columnLocList[columnCount][0] = sindex;
          	   							if (slength == 0) {
          	   									// if column is space then pass
                    							columnLocList[columnCount][1] = 0;
          	   							} else if ( 	 (slength == NULL_VALUE.length) 
          	   											&& (inBuffer[sindex] == NULL_VALUE[0]) 
          	   											&& equals(inBuffer,sindex,NULL_VALUE) 			) {
          	   									// if column equals null value then pass          	   		
                    							columnLocList[columnCount][1] = 0;
                						} else if (typeCheck(inBuffer, sindex, sindex+slength, columnCount, colsInfo)) {
                    							// if valid column, then put column and delimiter to out buffer
                    							columnLocList[columnCount][1] = slength;
                						} else {
                    							checkResult = false;
                    							break;
                						}
                   						columnCount++;
            				}// end of for

            				if ((checkResult == true) && ((columnCount+1) == numberOfColumns)) {
								sindex = fieldStart[columnCount];
								slength = inBuffer.length - sindex;
                				columnLocList[columnCount][0] = sindex;
        							if (slength == 0) {
                						columnLocList[columnCount][1] = 0;
          						} else if (		 (slength == NULL_VALUE.length) 
          	   									&& (inBuffer[sindex] == NULL_VALUE[0]) 
          	   									&& equals(inBuffer,sindex,NULL_VALUE)  ) {
                    					columnLocList[columnCount][1] = 0;
               					} else if (typeCheck(inBuffer, sindex, sindex+slength, columnCount, colsInfo)) {
                    					columnLocList[columnCount][1] = slength;
                				} else {  // mal formed rows
                   						checkResult = false;
                    					errLineCount++;
                    					fouterr.write((int)lineCount);                    					fouterr.write(ERR_DEL);
            	    						fouterr.write(lineBuffer);            	    						fouterr.write(CRLF);
                				}
                
                				if (checkResult) {
                    					// make new line to fit format and print to file
                   						outBuffer = makeOutputFormatLine(inBuffer,columnLocList, colsInfo.getColumnInfoList());
                    					fout.write(outBuffer);
										//------------------------
										//------------------------
                    					foutCidx.write(makeOutputColumnIndex(columnLocList, colsInfo.getColumnInfoList()));
                    					rowIndexBuffer = makeOutputRowIndex(rowIndexBuffer, rowIndexBufferIndex, rowStartPosition);
                    					rowIndexBufferIndex += rowUnit;
                    					rowStartPosition += outBuffer.length;
                    					lineCount++;
                				}// end of if
                	
            				} else { // mal formed rows
                				fouterr.write((int)lineCount);                				fouterr.write(ERR_DEL);
            						fouterr.write(lineBuffer);            		fouterr.write(CRLF);
            				}// end of else
           				
           				checkResult = true;
            				columnCount = 0;
            				if ( ((lineCount+errLineCount)%lineUnit) == 0 ) {
            						keeper.increaseRate(lineCount+errLineCount);
            						foutRidx.write(rowIndexBuffer);
            						rowIndexBufferIndex = 0;
            						System.out.print(" [" + prjname + "]" + lineCount + "  ");
            				}
        			}//end of while

        			foutRidx.write(rowIndexBuffer,0,rowIndexBufferIndex);
        			System.out.println(lineCount);
        			fout.close();
        			foutCidx.close();
        			foutRidx.close();
        			fouterr.close();
			fin.close();

			// 세기 전용은 여기서 끝냅니다. 아래는 index/와 meta/를 씁니다.
			if (outfilepath == null) return lineCount;

					createNumberIndex(outfilepath+"index/"+outputnodename+".nidx", lineCount);
        			unifyColumnInfo(colsInfo);
        			colsInfo.saveColumnInfoToMetaFormat(outfilepath+"meta/"+outputnodename);
        			prnEtcMeta(outfilepath, outputnodename, lineCount, colsInfo.getNumberOfColumns(), inColumnDelimiter, nullvalue);
					
					keeper.setState(false);

        			return lineCount;

    		} catch(Exception e){
	      			e.printStackTrace();
        			return 0;
    		}
  	}// end of extract

   private void prnEtcMeta(String outfilepath, String outputnodename, long rowNum, int colNum, byte[] del, byte[] nullValue)
   {
   			System.out.println(" new file name is " + outfilepath+outputnodename + "row # " + rowNum + " col # " + colNum);
   			CXMMetaDataSaver file = new CXMMetaDataSaver();
   			file.setFileStatus(outfilepath+"meta/"+outputnodename);
   			file.setProfile("PREVIOUS_NODE", "XMXNodeFile");
   			file.setProfile("DATA_FILE", outputnodename);
   			file.setProfile("ROW_INDEX", outputnodename);
   			file.setProfile("NUMBER_OF_ROWS", new Long(rowNum).toString());
   			file.setProfile("COLUMN_DELIMITER", new String(del));
   			file.setProfile("NULL_VALUE", new String(nullValue));
   			file.close();
   	}
  	private void createNumberIndex(String filename, long lineCount) throws Exception
  	{
  			int unit=1;
  			int n;
  			long tmpCount = lineCount;
  			byte[] number;
  			FileOutputStream out = new FileOutputStream(filename);

  			while ( tmpCount >= 128 ) {
  					tmpCount = tmpCount >> 7;
  					unit++;
  			}
  			
//			System.out.println("unit size is " + unit);
  			
  			for (int i=0; i<lineCount; i++) {
  					number = new byte[unit];
					n = i+1;
  					for (int j=0; j<unit; j++) {
  							number[j] = (byte)(n&127);
  							n = n >> 7;
  					}
  					out.write(number);
  			}
  		
  			out.close();
  	}// end of createNumberIndex
  	
  	// 새로 생성된 enumeration list를 기존의 filter info와 통합한다.
  	private void unifyColumnInfo(CXMColumnInfoManager colsInfo)
  	{
      		Object keys[] = enumList.keySet().toArray();
      		for (int i=0; i<enumList.size(); i++) {
          		colsInfo.filterInfo.put((String)keys[i], enumList.get((String)keys[i]));
      		}
  	}// end of unifyColumnInfo
/*
  	private byte[] makeOutputFormatLine(byte inBuffer[], int columnLocList[][], ColumnInfoType[] cTypeList)
  	{
      		// calculate outputLine length
      		int outLength = 0;
     		int numberOfColumns = columnLocList.length;
      		for (int i=0; i<numberOfColumns; i++) {
          		if (cTypeList[i].use) {
              					outLength = outLength + columnLocList[i][1];
              	}// end of if
      		}// end of for

      		byte[] outBuffer = new byte[outLength];
      		int outBufferIndex = 0;
      		for (int i=0; i<numberOfColumns; i++) {
        			if (cTypeList[i].use) {
              					for (int j=0; j<columnLocList[i][1]; j++, outBufferIndex++)
                  						outBuffer[outBufferIndex] = inBuffer[columnLocList[i][0]+j];
        			}// end of if
      		}// end of for
      		return outBuffer;
  	}// end of makeOutputFormatLine

*/
  	private byte[] makeOutputFormatLine(byte inBuffer[], int columnLocList[][], ColumnInfoType[] cTypeList)
  	{
      		// calculate outputLine length
      		int outLength = 0;
     		int numberOfColumns = columnLocList.length;
      		String date[] = new String[dateCount];
      		long d = 0;
      		int dcount = 0;

			//=======================
			int tmpsize;
			boolean datechecked = false;
			//=======================
      		for (int i=0; i<numberOfColumns; i++) {
          		if (cTypeList[i].use) {
              			if (cTypeList[i].type.equals("DATE")) {
              				if ( columnLocList[i][1]>0) {
              					if ( (columnLocList[i][1] == NULL_VALUE.length) 
              							&& (inBuffer[columnLocList[i][0]] == NULL_VALUE[0]) 
              							&& equals(inBuffer,columnLocList[i][0],NULL_VALUE) ) {
 										date[dcount++] = null;
 									} else {             				
              						try {
              							d = (dFormatter.parse(new String(inBuffer, columnLocList[i][0], columnLocList[i][1])).getTime()) / 1000;
              							date[dcount] = Long.toString(d);
										//=================================
										if (datechecked == false)
										{
										  tmpsize = columnLocList[i][1];
										  columnLocList[i][1] = date[dcount].length();
                                          for (int j=i+1; j<numberOfColumns; j++) columnLocList[i][0] = columnLocList[i][0] - tmpsize - date[dcount].length();
										  datechecked = true;
										}
										//=================================
              							outLength += date[dcount++].length();
              						} catch (ParseException e) {}
              					}// end of else
              				} else {
              					date[dcount++] = null;
              				}
              			} else { 
              					outLength = outLength + columnLocList[i][1];
              			}
              	}// end of if
      		}// end of for

			dcount = 0;
      		byte[] outBuffer = new byte[outLength];
      		int outBufferIndex = 0;
      		for (int i=0; i<numberOfColumns; i++) {
        			if (cTypeList[i].use) {
        					if (cTypeList[i].type.equals("DATE")) {
        							if (date[dcount] != null) {
        									for (int j=0; j<date[dcount].length(); j++, outBufferIndex++) 
        											outBuffer[outBufferIndex] = (byte)date[dcount].charAt(j);
        							}	
        							dcount ++;
        					} else {
              					for (int j=0; j<columnLocList[i][1]; j++, outBufferIndex++)
                  						outBuffer[outBufferIndex] = inBuffer[columnLocList[i][0]+j];
                  		}
        			}// end of if
      		}// end of for
      		date = null;
      		return outBuffer;
  	}// end of makeOutputFormatLine
  
  	// .data와 meta의 NUMBER_OF_COLUMNS처럼 사용 컬럼만 적습니다(SPEC-20261230-file-extractor-fixes REQ-17).
  	private byte[] makeOutputColumnIndex(int columnLocList[][], ColumnInfoType[] cTypeList)
  	{
  			ByteArrayOutputStream out = new ByteArrayOutputStream(2*columnLocList.length);
  			int cIndex =0;
  			for (int i=0; i<columnLocList.length; i++) {
  					if (!cTypeList[i].use) continue;
  					cIndex += columnLocList[i][1];
					out.write(cIndex&127);
					out.write(cIndex >> 7);
			}
			return out.toByteArray();
  	}// end of makeOutputFormatLine
  
  	private byte[] makeOutputRowIndex(byte[] buffer, int index, long rowLength) 
  	{
  			for (int i=0; i<rowUnit; i++) {
  					buffer[index+i] = (byte)(rowLength&127);
  					rowLength = rowLength >> 7;
  			}
  			return buffer;
  	}// end of makeOutputRowIndex

  	private boolean typeCheck(byte buffer[], int sindex, int findex, int columnCount, CXMColumnInfoManager colsInfo)
  	{
      		if (colsInfo.colsInfoList[columnCount].use) {
      
          		if (colsInfo.colsInfoList[columnCount].type.equals("INTEGER"))
            				return checkInteger(buffer,sindex,findex);
          		if (colsInfo.colsInfoList[columnCount].type.equals("FLOAT"))
            				return checkFloat(buffer,sindex,findex);
          		if (colsInfo.colsInfoList[columnCount].type.equals("DATE"))
            				return checkDate(buffer,sindex,findex);
          		if (colsInfo.colsInfoList[columnCount].type.equals("ENUMERATION")) {
							TreeSet en = (TreeSet)colsInfo.getFilterInfo().get(colsInfo.colsInfoList[columnCount].name);
            				// 기존 enumeration list에 포함되어 있는지 확인한다.
							if (en != null) return en.contains(new String(buffer, sindex,findex-sindex));
            				else {
                  				// 새로운 enumeration list에 추가한다.
                  				Object obj = enumList.get(colsInfo.colsInfoList[columnCount].name);
                  				if (obj instanceof TreeSet) {
              							TreeSet newEnum = (TreeSet)enumList.get(colsInfo.colsInfoList[columnCount].name);
                						if (newEnum.size() < MAX_ENUM_VALUES) {
                								newEnum.add(new String(buffer, sindex,findex-sindex));
                								return true;
                						} else {
//                  								System.out.println("put key is " + colsInfo.colsInfoList[columnCount].name);
                  								enumList.put(colsInfo.colsInfoList[columnCount].name, new String("filename"));
                  								// makeTreeSetToFile(filename, newEnum);
                  								return true;
                  						}
                  				} else if (obj instanceof String) {
                  						// putFile();
                  						return true;
                  				}
            				}// end of else
          		}// end of if 
          		return true;
      		}// end of if
      		return true;
  	}// end of typeCheck

  	/*  ASCII Code
   	 *  48 : 0,  57 : 9,  45 : -,  43 : +,  46 : .
   	 */
  	private boolean checkInteger(byte buffer[], int sindex, int findex)
   {
      		// 첫 글자를 체크한다. (+, -가 올수 있다.)
      		byte b = buffer[sindex];
      		if ((b < 48) || (b > 57)) {
        			if (b != 45)
          				if (b != 43) return false;
      		}
      		for (int i=sindex+1; i<findex; i++) {
              	if ((buffer[i] < 48) || (buffer[i] > 57)) return false;
      		}// end of for
      		return true;
  	}// end of checkInteger
  	private boolean checkFloat(byte buffer[], int sindex, int findex)
  	{
      		boolean dotFound = false;
      		// 첫 글자를 체크한다. (+, -가 올수 있다.)
      		byte b = buffer[sindex];
      		if ((b < 48) || (b > 57)) {
        			if (b != 45)
        					if (b != 43) return false;
      		}
      		for (int i=sindex+1; i<findex; i++) {
           		if ((buffer[i] < 48) || (buffer[i] > 57))  {
              			if ((dotFound == false) && (buffer[i] == 46)) 		dotFound = true;
              			else return false;
           		}
      		}// end of for
      		return true;
  	}
  	private boolean checkDate(byte buffer[], int sindex, int findex)
  	{
   			try {
    		 		dFormatter.parse(new String(buffer, sindex, findex-sindex));
    				return true;
    		} catch (ParseException e) {
    				return false;
    		}
  	}

  	private boolean checkString(byte buffer[], int sindex, int findex, int columnCount)
  	{
    		return true;
  	}

    private int str2Int(String str) throws NumberFormatException
    {
       		Integer i = new Integer(str);
       		return i.intValue();
    }
    private float str2Float(String str) throws NumberFormatException 
    {
       	Float f = new Float(str);
       	return f.floatValue();
    }
  	private String int2Str(int i) throws NumberFormatException
  	{
      		Integer ii = new Integer(i);
     		 return ii.toString();
  	}

  	private boolean equals(byte inBuffer[], int bufferIndex, byte delimiter[])
  	{
      	if (delimiter.length == 1) return true;
      	for (int i=1; i<delimiter.length; i++) 
          	if (inBuffer[bufferIndex+i] != delimiter[i]) return false;     			
      return true;
  	}// end of equals

}// end of class