/**
 *		XMBXNodeFileImpl.java
 *		programmed by Lee, Hyun-Young
 *		2000. 6. 9
 */
package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import java.util.*;
import java.io.*;
import javax.swing.*;

import xmminer.xmlib.*;
import xmminer.xmserver.xmgraph.*;
import xmminer.xmlib.xmtable.CXMSetMetaDataColumnProperty;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmutil.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMBXNodeFile implements Runnable
{
  	private static final Logger logger = LoggerFactory.getLogger(XMBXNodeFile.class);

//   final String DIR_BACKUP_FILENAME = "dirbackup.info";
   
  	String _workfilepath = "";
  	String _errorlogfilename = "";
  	String _projectname = "";  
  	XMXNodeFileInfo _info = null;
  	CXMColumnInfoManager _cman = new CXMColumnInfoManager();
  	FileIndex findex = null;
  	int _numOfPreviewLines = 0;
  	FilePath previewFile = null;
  	String dirDelimiter = System.getProperty("file.separator");
  	Properties dirProperties = null;
  	CXMDirectoryManager dirManager[] = null;
	int outputID = 0;
	String datePattern = new String("yyyy-MM-dd");
	
  	public Keeper keeper = null;
  	private Thread thread;
  	
  	public XMBXNodeFile()
  	{
  			super();
//	init();
  	}

  	public void setProjectInfo(FilePath prj){
 			logger.debug("setProjectInfo [XMBXNodeFileImpl] is called... projectname is {}", _projectname);	
    		isDisconnect = false;

   			//2002.10.03 C/S 추가
			// env 파일은 앱 홈(minerdir) 아래에 있습니다. 읽지 못하면 작업 디렉터리에 프로젝트 폴더를 만들지 않고 돌아갑니다
			// (SPEC-20261222-client-resources-run REQ-5, REQ-6).
			String envfile = System.getProperty("minerdir") + "/environment.properties";
			try{
				dirProperties = new Properties();
				dirProperties.load(new FileInputStream(envfile));

				_workfilepath = dirProperties.getProperty("DIR1") + "/"; //prj.path[0]; 2002.09.29 C/S 수정
				logger.debug("_workfilepath = {}", _workfilepath);
    		} catch (IOException e) {
      			logger.error("setProjectInfo failed: {}", e.getMessage());
				return;
    		}

  			_projectname = prj.filename;
  			keeper = null;
  			thread = null;
			dir_init(envfile);
 			logger.debug("setProjectInfo [XMBXNodeFileImpl] is end... projectname is {}", _projectname);	
 			_workfilepath += _projectname + "/";
 			File dir = new File(_workfilepath);
 			if (!dir.exists()) {
 					if (dir.mkdir()) {
 							new File(_workfilepath+"meta").mkdir();
 							new File(_workfilepath+"data").mkdir();
 							new File(_workfilepath+"index").mkdir();
 					} else {
 							logger.warn("project directory creating Failure !!!");
 					}
 			}
  	}
  	
  	private boolean isDisconnect = false;
  	public void disconnect()
  	{
  			logger.debug("disconnect is called");
  			isDisconnect = true;		
  	}
  	public boolean isDisconnect()
  	{
  			logger.debug("isDisconnect is called");
  			return isDisconnect;
  	}
  	
  	public void dir_init(String propfilename)
  	{
    	try {
      			dirProperties = new Properties();
      			dirProperties.load(new FileInputStream(propfilename));
      			String dirDelimiter = dirProperties.getProperty("DIRECTORY_DELIMITER");
      			StringUtility u = new StringUtility();
      			int num = u.str2Int(dirProperties.getProperty("NUMBER_OF_DIRECTORIES"));
      			dirManager = new CXMDirectoryManager[num];
      			for (int i=0; i<num; i++) {
      					dirManager[i] = new CXMDirectoryManager("DIR"+i,true,dirProperties.getProperty("DIR"+i),dirDelimiter);
      					logger.debug("DIR{} : {}", i, dirProperties.getProperty("DIR"+i));
      			}// end of for
    	} catch (IOException e) {
      			logger.error("dir_init failed: {}", e.getMessage());
    	}
  	}// end of dir_init
  	
  	public void setDatePattern(String pattern)
  	{
  			_info.datePattern = pattern;
  	}
  	public String[] getAvailablePatterns()
  	{
  			String[] patterns = { "yyyy.MM.dd G 'at' hh:mm:ss z", 
  												"EEE, MMM d, ''yy", 
  												"yyyyy.MMMMM.dd GGG hh:mm aaa",
  												"h:mm a",
  												"yyyy-MM-dd" };
 			return patterns;
  	}

  	public void createMetafile(int outputID)
  	{
    		logger.debug("createMetafile [ExtractorImpl] is called.");

        	this.outputID = outputID;
    		_cman.setNumberOfColumns(_info.numberOfColumns);
    		_cman.setColumnInfoList(_info.columnInfo);
    		_cman.setEnumerationList(_info.enumList);

        	_cman.saveColumnInfoToMetaFormat(_workfilepath + "meta/arc" + outputID);
        	prnEtcMeta(_workfilepath + "meta/arc" + outputID, _cman.getNumberOfColumns(), _info.delimiter.getBytes(), _info.nullvalue.getBytes(), outputID);    
  	}// end of createMetafile

   private void prnEtcMeta(String newdatafilename, int colNum, byte[] del, byte[] nullValue, int outputID)
   {
   			CXMMetaDataSaver file = new CXMMetaDataSaver();
   			file.setFileStatus(newdatafilename);
   			file.setProfile("PREVIOUS_NODE", "XMXNodeFile");
   			file.setProfile("COLUMN_DELIMITER", new String(del));
   			file.setProfile("NULL_VALUE", new String(nullValue));
			file.setProfile("DATA_FILE", "arc"+outputID);
			file.setProfile("ROW_INDEX", "arc"+outputID);

			ExtractRunner runner = new ExtractRunner();
			
			// 임시 행 수는 추출과 같은 규칙으로 셉니다(SPEC-20261225-file-node-row-count REQ-1).
			long rows = runner.countRows(makeFilePath(_info.srcdata), _cman, del, nullValue,
					_info.datePattern, _info.ignoreLinePointer);
			file.setProfile("NUMBER_OF_ROWS", String.valueOf(rows));
   			file.close();
   	}
  	
  	public void PerformRunning(int outputID)
  	{
  			this.outputID = outputID;
  			start();
  	}// end of PerformRunning
  
  	public void start()
  	{
  			if (thread == null) {
  					thread = new Thread(this);
  					thread.start();
  			}
  	}// end of start
  
  	public void run() 
  	{
  			if (keeper == null) keeper = new Keeper();
  			try {
  				extract(outputID);
  			} finally {
  				keeper.setState(false);
  			}
  	}// end of run

  	// 추출하지 못하면 예외입니다. 실행 슬롯은 그 예외로 FAILED가 됩니다(FileNodeController.run).
  	public void extract(int outputID)
  	{
    		logger.debug("extract [ExtractorImpl] is called.");
    		_cman.setNumberOfColumns(_info.numberOfColumns);
    		_cman.setColumnInfoList(_info.columnInfo);
    		_cman.setEnumerationList(_info.enumList);
    
    		logger.debug("extract information....");
    		logger.debug("# of column : {} = {}", _info.numberOfColumns, _info.columnInfo.length);
    		logger.debug("# of enumerationlist : {}", _info.enumList == null ? 0 : _info.enumList.length);
    		logger.debug("datePattern : {}", _info.datePattern);
    
    		ExtractRunner runner = new ExtractRunner();
    		long lineCount;
    		try {
    		lineCount = runner.extract(makeFilePath(_info.srcdata),   //기존 데이터이름
				_workfilepath,
				"arc" + outputID,
//            _workfilepath + makeNewFilename(_info.srcdata.filename),   //새데이터 이름
            _cman,   //컬럼 정보
            _info.delimiter.getBytes(),         //컬럼 구분자
            _info.nullvalue.getBytes(),        //널값 표시 기호
            keeper,
             ExtractRunner.dateFormatter(_info.datePattern),
             _info.ignoreLinePointer,
            _projectname);
    		} catch (IOException e) {
    			logger.error("extract failed", e);
    			throw new UncheckedIOException(e);
    		} catch (RuntimeException e) {
    			logger.error("extract failed", e);
    			throw e;
    		}

    		// extracted row count를 .meta에 기록한다.
    		// 단 새로운 CXMMetaData를 이용할 것이므로 추하에 생성)
    		logger.info("{} rows is extracted successfully", long2Str(lineCount));
  	}// end of extract

  	public long getNumberOfProcessedLines()
  	{
  			return 0;
  	}

  	public int getProcessedRate()
  	{
  			logger.debug("@ GetRate messgae reached in {}", _projectname);  	
  			if (keeper == null) keeper = new Keeper();
  			return keeper.getRate();
  	}
  	
  	public void stop()
  	{
  			logger.debug("stop messgae reached in {}", _projectname);
  			keeper.setState(false);
  	}
  	
  	String long2Str(long i) throws NumberFormatException
  	{
      		Long ii = new Long(i);
      		return ii.toString();
  	}
  
  	String makeNewFilename(String srcfilename)
  	{
    		char[] NEWDATA_END = { '_', 'r', 'e', 's' };

    		char[] name = srcfilename.toCharArray();
    		int i,j;
    		for (i=name.length-1; i>=0; i--)
        			if (name[i] == '.') break;
    		char[] newname = new char[i+3];
    		for (j=0; j<i-1; j++)  newname[j] = name[j+1];
    		for (i=0; i<NEWDATA_END.length; i++) newname[j+i] = NEWDATA_END[i];
    		return new String(newname);
  	}

  	// 헤더 파일만 읽고 노드 상태는 바꾸지 않습니다. 컬럼 정보를 읽지 못하면 null입니다. 구분자가 없는 헤더는
  	// delimiter가 null입니다(SPEC-20261230-file-extractor-fixes REQ-8, REQ-15).
  	public XMXNodeFileInfo readHeaderFile(FilePath hdr)
  	{
  			String path = makeFilePath(hdr);
  			if (path == null) return null;
  			CXMColumnInfoManager cman = new CXMColumnInfoManager();
  			try {
  					cman.readColumnInfo(path);
  			} catch (FaultDataException e) {
  					return null;
  			}
  			CXMMetaDataReader mman = new CXMMetaDataReader();
  			mman.setFileStatus(path);
  			XMXNodeFileInfo info = new XMXNodeFileInfo();
  			info.hdrdata = hdr;
  			info.delimiter = mman.getProfile("COLUMN_DELIMITER");
  			info.numberOfColumns = cman.getNumberOfColumns();
  			info.columnInfo = cman.getColumnInfoList();
  			info.enumList = cman.getEnumerationList();
  			return info;
  	}// end of readHeaderFile

  	// 헤더를 읽고 구분자까지 있을 때만 반영합니다. 컬럼명 줄은 지우고 커멘트 줄은 남깁니다(REQ-7, REQ-8, D-6).
  	public void parcingHeaderFile(FilePath hdr)
  	{
 			logger.debug("parcingHeaderFile [XMBXNodeFileImpl] is called...");
  			XMXNodeFileInfo header = readHeaderFile(hdr);
  			if (header == null || header.delimiter == null || header.delimiter.isEmpty()) return;
  			if (_info == null) {
  					_info = new XMXNodeFileInfo();
  					_info.nullvalue = "";
  			}
  			_cman.removeFilterInfo();
  			_info.hdrdata = hdr;
  			_info.delimiter = header.delimiter;
  			_info.numberOfColumns = header.numberOfColumns;
  			_info.columnInfo = header.columnInfo;
  			_info.enumList = header.enumList;
  			_info.columnNameLinePointer = -1;
  	}// end of parcingHeaderFile

  	public void parcing(String delimiter, int cnamePointer, int ignoreLinePointer) 
  	{
 			logger.debug("setAllInfo [parcing] is called...");	
  			_cman.removeFilterInfo();
  			if (_info == null) {
  					_info = new XMXNodeFileInfo();
  					_info.hdrdata = new FilePath();
  					_info.nullvalue = "";
  			}	
  			_info.hdrdata.filename = "";
  			_info.delimiter = delimiter;
  			_info.columnNameLinePointer = cnamePointer;
  			_info.ignoreLinePointer = ignoreLinePointer; 
  			
  			try {
  					logger.debug("src data is {} , {}  {}  {}",
  							_info.srcdata.path[0], _info.srcdata.filename, cnamePointer, ignoreLinePointer);
  					CXMDataFileReader reader = new CXMDataFileReader(makeFilePath(_info.srcdata), delimiter);
  					// 컬럼명 줄이 있으면 원본의 그 줄에서, 없으면 건너뛸 줄 다음 줄에서 열 수를 셉니다
  					// (SPEC-20261230-file-extractor-fixes REQ-9). 컬럼명 줄이 파일 끝 너머면 첫 줄의 열 수와 기본 이름입니다.
  					if (cnamePointer == -1) {
  							reader.setIgnoreLinePointer(ignoreLinePointer);
  							_info.numberOfColumns = reader.calNumberOfColumns();
  							_info.columnInfo = makeDefaultColumnInfo(_info.numberOfColumns);
  					} else {
  							String line = reader.readLine(cnamePointer);
  							String[] cname = CsvLine.split(line != null ? line : reader.readLine(0), delimiter);
  							_info.numberOfColumns = cname.length;
  							_info.columnInfo = line != null ? makeDefaultColumnInfo(cname)
  									: makeDefaultColumnInfo(cname.length);
  					}
  			} catch (Exception e) {
  				logger.error("parcing failed", e);
  			}
  	}// end of parcing
  
  	private ColumnInfoType[] makeDefaultColumnInfo(String[] cname)
  	{   	  
    	  	ColumnInfoType[] cInfo = new ColumnInfoType[cname.length];
	  		for (int i=0; i<cname.length; i++) {
		  			cInfo[i] = new ColumnInfoType(cname[i].isEmpty() ? "CName_" + i : cname[i], "STRING", true);
	  		}
	  		return cInfo;
  	}// end of makeDefaultColumnInfo
   	private ColumnInfoType[] makeDefaultColumnInfo(int num)
  	{   	  
    	  	ColumnInfoType[] cInfo = new ColumnInfoType[num];
	  		for (int i=0; i<num; i++) {
		  			String name = "CName_" + i;
		  			cInfo[i] = new ColumnInfoType(name, "STRING", true);
	  		}
	  		return cInfo;
  	}// end of makeDefaultColumnInfo
 
 	public void setAllInfo(XMXNodeFileInfo info) 
 	{	
 				logger.debug("setAllInfo [XMBXNodeFileImpl] is called...");	
 				_info = info;	
 	}
 
  	public XMXNodeFileInfo getAllInfo() 
  	{ 	
 			logger.debug("getAllInfo [XMBXNodeFileImpl] is called...");	
  			return _info; 
  	}

  	public void fileUpload (String filename, byte[] buf)
  	{
    		try {
    				logger.debug("fileUpload [ExtractorImpl] is called. file is {} saved path is {}",
    						filename, _workfilepath);
    				OutputStream outStream = new FileOutputStream(_workfilepath+filename);
    				outStream.write(buf);
    				outStream.close();
    		} catch (Exception e) {
    				logger.error("fileUpload failed", e);
    		}
  	}
  	
  	public DirectoryType[] getInitDirectoryInfo()
	{
      		logger.debug("getInitDirectoryInfo is called...");
      		// 모든 Directory 정보를 담기위한 구조체를 생성한다.
      		int num = 1;
      		DirectoryType[] dirList = new DirectoryType[dirManager.length*2+1];
      		// Directory 정보를 하나로 병합한다.
      		dirList[0] = new DirectoryType();
      		dirList[0].nodeName = "ROOT";
      		dirList[0].nodeType = "folder";
      		dirList[0].nodeDate = " ";
      		dirList[0].nodeSize = " ";
      		dirList[0].childnodeNames = new String[dirManager.length];
      		dirList[0].childnodeNames[0] = "1";
      		dirList[0].childnodeNames[1] = "3";

      				dirList[1] = new DirectoryType();
      				dirList[1].nodeName = dirManager[0].name;	
      				dirList[1].nodeType = "folder";
      				dirList[1].nodeDate = " ";
      				dirList[1].nodeSize = " ";
      				String[] n1 = { "2" };
      				dirList[1].childnodeNames = n1;
      				dirList[2] = new DirectoryType();
      				dirList[2].nodeName = "temp";	
      				dirList[2].nodeType = "folder";
      				dirList[2].nodeDate = " ";
      				dirList[2].nodeSize = " ";
      				String[] n = { "NONE" };
      				dirList[2].childnodeNames = n;

      				dirList[3] = new DirectoryType();
      				dirList[3].nodeName = dirManager[1].name;	
      				dirList[3].nodeType = "folder";
      				dirList[3].nodeDate = " ";
      				dirList[3].nodeSize = " ";
      				String[] nn = { "4" };
      				dirList[3].childnodeNames = nn;
      				dirList[4] = new DirectoryType();
      				dirList[4].nodeName = "temp";	
      				dirList[4].nodeType = "folder";
      				dirList[4].nodeDate = " ";
      				dirList[4].nodeSize = " ";
      				dirList[4].childnodeNames = n;
/*
      		for (int i=0; i<dirManager.length; i++) {
      				dirList[i+1] = new DirectoryType();
      				dirList[i+1].nodeName = dirManager[i].name;	
      				dirList[i+1].nodeType = "folder";
      				dirList[i+1].nodeDate = " ";
      				dirList[i+1].nodeSize = " ";
      				String[] n = { "NONE" };
      				dirList[i+1].childnodeNames = n;
      		}
   */   		return dirList;
	}// end of getInitDirectoryInfo

  	//directory 정보를 Depth First Search 순서의 String 배열로 리턴
  	public DirectoryType[] getDirectoryInfo()
  	{
      		logger.debug("getDirectoryInfo is called...");
      		// Directory 정보를 읽어들인다.
      		DirectoryType[][] dir = new DirectoryType[dirManager.length][];
      		File dirFile = null;
      		try {
      			for (int i=0; i<dirManager.length; i++) {
//      				dirFile =  new File(_workfilepath+dirDelimiter+dirManager[i].name+".dir");
//      				if (dirFile.exists()) {
//      						dir[i] = readDirectoryInfo(dirFile);
//      				} else {
      						dir[i] = dirManager[i].getDirectoryInfo();
//      						writeDirectoryInfo(dirFile, dir[i]);
//      				}
      			}// end of for
      		} catch (Exception e) {
      			logger.error("getDirectoryInfo failed", e);
      		}

      		// 모든 Directory 정보를 담기위한 구조체를 생성한다.
      		int num = 1;
      		for (int i=0; i<dirManager.length; i++) num = num + dir[i].length;
      		DirectoryType[] dirList = new DirectoryType[num];

      		// Directory 정보를 하나로 병합한다.
      		dirList[0] = new DirectoryType();
      		dirList[0].nodeName = "ROOT";
      		dirList[0].nodeType = "folder";
      		dirList[0].nodeDate = " ";
      		dirList[0].nodeSize = " ";
      
      		for (int i=0; i<dirManager.length; i++)
        			dir[i][0].nodeName = dirManager[i].name;

      		dirList[0].childnodeNames = new String[dirManager.length];
      		dirList[0].childnodeNames[0] = "1";
      		dirList[0].childnodeNames[1] = "14";
      
      		int addCount = dir[0].length + 1;
      		try {
      				dirList[0].childnodeNames[0] = "1";
       			dirList[0].childnodeNames[1] = new Integer(addCount).toString();
      		} catch (NumberFormatException e) {
      				logger.error("getDirectoryInfo failed: {}", e.getMessage());
      		}

      		try {
       			for (int i=0; i<dir[0].length; i++) {
     						dirList[i+1] = new DirectoryType();
      						dirList[i+1] = dir[0][i];
      	
   							if ( 		 (dirList[i+1].childnodeNames.length > 0) 
   									&& (!dirList[i+1].childnodeNames[0].equals("NONE")) 
   								) { 
      	   							for (int n=0; n<dirList[i+1].childnodeNames.length; n++) {
      	   									int count = new Integer(dirList[i+1].childnodeNames[n]).intValue();
      										dirList[i+1].childnodeNames[n] = new Integer(count + 1).toString();
      	   							}
      						}// end of if
       			}// end of for
      		} catch (NumberFormatException e) {
      		}
      
      		try {
       			for (int i=dir[0].length+1; i<dir[0].length+1+dir[1].length; i++) {
     						dirList[i] = new DirectoryType();
      						dirList[i] = dir[1][i-dir[0].length-1];
   	
   							if ( 		 (dirList[i].childnodeNames.length > 0) 
   									&& (!dirList[i].childnodeNames[0].equals("NONE")) 
   								) { 
      	   							for (int n=0; n<dirList[i].childnodeNames.length; n++) {
      	   									int count = new Integer(dirList[i].childnodeNames[n]).intValue();
      										dirList[i].childnodeNames[n] = new Integer(count + addCount).toString();
      	   							}
      						}// end of if
      				}// end of for
      		} catch (NumberFormatException e) {
      		}
      		return dirList;
  	}  // end of getDirectoryInfo



/* *****************************************************
 *	getRows, getLines 관련
 * ***************************************************** */
  public java.lang.String[][] getRows(FilePath file, int numberOfRows) throws FaultDataException
  {
    	logger.debug("getRows [XMBXNodeFileImpl] is called... filename is {}   delimtier is {}",
    			makeFilePath(file), _info.delimiter);
    	String rows[][] = null;
		// 구분자나 헤더 파일을 고르기 전에는 열 수가 -1입니다. 배열을 만들지 않고 영문 메시지로 알립니다
		// (SPEC-20261223-file-data-encoding REQ-7, D-5, D-8). 두 인자 생성자라 getMessage()로도 읽힙니다.
		if (_info.numberOfColumns < 1) {
			String msg = "Select a delimiter or a header file first.";
			throw new FaultDataException(msg, msg);
		}
    	try {
    			CXMDataFileReader data = new CXMDataFileReader(makeFilePath(file),_info.delimiter);
    			data.setNumberOfColumns(_info.numberOfColumns);
    			// 추출처럼 커멘트·컬럼명 줄을 원본 줄 번호로 건너뜁니다(SPEC-20261230-file-extractor-fixes REQ-9).
    			data.setIgnoreLinePointer(_info.ignoreLinePointer);
    			rows = data.readRows(numberOfRows);
        	data.close();
    	} catch (IOException e) {
    			logger.error("getRows failed: {}", e.getMessage());
      }
    	return rows;
  }

  public java.lang.String[] getLines(FilePath file, int numOfLines) throws FaultDataException
  {
      previewFile = file;
      _numOfPreviewLines = numOfLines;

    	String lines[] = null;
      PointAccessFileReader freader;
//    	try {
      freader = new PointAccessFileReader(makeFilePath(previewFile),_numOfPreviewLines);

      lines = freader.readNextLines();
      findex = freader.close();
//    	} catch (IOException e) {

    	return lines;
  } //end of getLines

  public java.lang.String[] getDefaultNextLines() throws FaultDataException
  {
		logger.debug("getDefaultNextLines"); 
    	String lines[] = null;
      PointAccessFileReader freader;
//    	try {
        if (findex == null) {
            throw new FaultDataException("작동 순서를 제대로 따라 주세요.");
        } else {
            freader = new PointAccessFileReader(makeFilePath(previewFile), _numOfPreviewLines,findex);
        }

        lines = freader.readNextLines();
        findex = freader.close();
		logger.debug("getDefaultNextLines end"); 
//    	} catch (IOException e) {

    	return lines;
  } //end of getLines

  public java.lang.String[] getDefaultPreviousLines() throws FaultDataException
  {
		logger.debug("getDefaultPreviousLines"); 
     	String lines[] = null;
      PointAccessFileReader freader;
//    	try {
        if (findex == null) {
            throw new FaultDataException("작동 순서를 제대로 따라 주세요.");
        } else {
            freader = new PointAccessFileReader(makeFilePath(previewFile),  _numOfPreviewLines,findex);
        }

        lines = freader.readPreviousLines();
        findex = freader.close();
//    	} catch (IOException e) {

    	return lines;
  } //end of getLines

  public String[][] getNotExtractedRow()
  {
/*	System.out.println("getNotExtractedRow [ExtractorImpl] is called");
	CXMUtility util = new CXMUtility();

    	CXMMetaDataManager meta = new CXMMetaDataManager(makeFilePath(_errorlogpath, _errorlogfilename));
    	int num = util.str2Int(meta.getProfile("NUMBER_OF_ERRORS"));
    	ErrorRowType[] errRows = new ErrorRowType[num];

    	for (int i=0; i<num; i++)
    	{
    		errRows[i] = new ErrorRowType();
    		errRows[i].row = meta.getProfiles(util.int2Str(i));
    		errRows[i].errorColumn = 0;
    		errRows[i].message = "Error Row";
    	}                  */

    	return null;
  }
  public String[][] getNextNotExtractedRow()
  {
      return null;
  }

  	private String makeFilePath(FilePath file)
  	{
	  		for (int i=0; i<dirManager.length; i++) {
		  			if (file.path[0].equals(dirManager[i].name)) { 
		  					String filepath = new String(dirManager[i].rootPath);
		  					for (int j=1; j<file.path.length; j++) filepath = filepath + dirDelimiter + file.path[j];
		  					filepath = filepath + dirDelimiter + file.filename;
        					return filepath;
        			}
	  		}
    		logger.warn("Falut file name");
    		return null;
  	}

//  public static ServerMonitorPage monitor = null;
//  private void init() {
//    java.util.ResourceBundle res = java.util.ResourceBundle.getBundle("xmminer.xmserver.ServerResources");
//    String name = "XMBXNodeFile";
//    if (monitor == null) {
////    monitor = ServerMonitor.addPage(this, name);
////    monitor.showObjectCounter(true);
////	  monitor.showReadCounter(true);
////	  monitor.showWriteCounter(true);
//      ServerMonitor.register(name);
//    }
////    monitor.updateObjectCounter(1);
//    ServerMonitor.log(ServerResources.format(res.getString("created"), name));
//  }
}// end of XMXNodeFile CLASS