package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.*;
import java.lang.*;
import java.awt.*;
import java.sql.*;
import java.util.Vector;
import java.text.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmlib.xmtable.*;

public class CXMDataDBModule {

  CXMDBConn _CDC ;
  Connection _Con;
  Statement	_stmt= null ;
  ResultSet	_rs = null ;
  ResultSetMetaData _rsmd = null ;

  String[] _Tables;
  String _Val;
  String[][] obj;
  String _DBName;

  static  Vector _VEC = new Vector();
  CXMConvertType _CCT = new CXMConvertType();

  FileOutputStream FOS ;

  public CXMDataDBModule(CXMDBConn cdc, String DBName) {
    _CDC = cdc;
    _Con = cdc._con;
    _DBName = DBName;
  }

  // 드라이버 예외 메시지는 값·SQL·URL을 담을 수 있으므로 출력하거나 클라이언트로 보내지 않고
  // 오류 코드와 SQLState만 남깁니다(SPEC-20261223-oracle19c-only REQ-5, 개정 2판 D-10).
  static String dbError(SQLException e) {
    return "DB error (code " + e.getErrorCode() + ", SQLState " + e.getSQLState() + ")";
  }

  // JavaException은 이 패키지가 만든 영문 메시지라 그대로 쓰고, 그 밖의 예외는 클래스 이름만 남깁니다.
  static String safeMessage(Exception e) {
    if (e instanceof SQLException) return dbError((SQLException) e);
    if (e instanceof JavaException) return e.getMessage();
    return "DB error (" + e.getClass().getSimpleName() + ")";
  }

  // 이름 대조(SPEC-20261223-oracle19c-only REQ-7, REQ-8). SQL에 넣는 테이블·열 이름은 같은 접속의
  // 테이블 목록(USER_TABLES·USER_VIEWS)과 그 테이블의 열 목록(ResultSetMetaData)에 대소문자까지 정확히 있어야 합니다.
  // 목록에 없으면 SQL을 실행하지 않고 이름을 담지 않은 영문 메시지로 거절합니다.
  // 목록에 있어도 따옴표 없는 Oracle 식별자가 아니면 거절합니다(보안 리뷰: 따옴표 식별자는 공백·따옴표·;·-- 등을
  // 담을 수 있는데 SQL에는 따옴표 없이 들어갑니다). 첫 글자는 문자, 이어서 문자·숫자·_·$·#만 받습니다.
  // 한글 같은 비ASCII 문자도 받습니다. 소문자가 있으면 따옴표 없이 쓸 때 다른 이름(대문자)으로 풀리므로 거절합니다.
  static boolean isPlainIdentifier(String name) {
    if (name == null || name.isEmpty() || !Character.isLetter(name.codePointAt(0))) return false;
    for (int i = 0; i < name.length(); ) {
      int cp = name.codePointAt(i);
      if (!(Character.isLetterOrDigit(cp) || cp == '_' || cp == '$' || cp == '#')) return false;
      if (Character.isLowerCase(cp)) return false;
      i += Character.charCount(cp);
    }
    return true;
  }

  void checkTable(String tableName) throws JavaException {
    if (!isPlainIdentifier(tableName)) throw new JavaException("Table name is not a plain Oracle identifier.");
    String[] tables = getTableNames();
    for (int i = 0; i < tables.length; i++) {
      if (tables[i].equals(tableName)) return;
    }
    throw new JavaException("Table name is not in the table list of this connection.");
  }

  void checkColumn(String tableName, String columnName) throws JavaException {
    if (!isPlainIdentifier(columnName)) throw new JavaException("Column name is not a plain Oracle identifier.");
    String[] columns = getColumnNames(tableName);
    for (int i = 0; i < columns.length; i++) {
      if (columns[i].equals(columnName)) return;
    }
    throw new JavaException("Column name is not in the column list of its table.");
  }

  // colList의 "테이블.열" 이름은 tabList에 든 테이블의 열이어야 합니다.
  void checkColumns(String[] colList, String[] tabList) throws JavaException {
    if (colList == null || tabList == null) throw new JavaException("Column and table lists are required.");
    java.util.List tables = java.util.Arrays.asList(tabList);
    for (int i = 0; i < tabList.length; i++) checkTable(tabList[i]);
    for (int i = 0; i < colList.length; i++) {
      int dot = colList[i] == null ? -1 : colList[i].indexOf(".");
      if (dot < 0 || !tables.contains(colList[i].substring(0, dot))) {
        throw new JavaException("Column name must be qualified with a table of this query.");
      }
      checkColumn(colList[i].substring(0, dot), colList[i].substring(dot + 1));
    }
  }

  private void createStmtQuery(String query) throws JavaException{
    try{
      if(_rs != null) _rs.close();
  	  if(_stmt != null) _stmt.close();
        _stmt  = _Con.createStatement();
     	_rs = _stmt.executeQuery(query);
        _rsmd = _rs.getMetaData();
    }catch(SQLException  e4){
      throw new JavaException(safeMessage(e4));
  	}
  }

  // 값(테이블·제약 이름, 행 번호)은 SQL에 잇지 않고 PreparedStatement로 바인딩합니다(SPEC-20261223-oracle19c-only REQ-6).
  private void preparedQuery(String query, Object... binds) throws JavaException{
    try{
      if(_rs != null) _rs.close();
      if(_stmt != null) _stmt.close();
      PreparedStatement ps = _Con.prepareStatement(query);
      _stmt = ps;
      for(int i = 0; i < binds.length; i++) ps.setObject(i + 1, binds[i]);
      _rs = ps.executeQuery();
      _rsmd = _rs.getMetaData();
    }catch(SQLException e4){
      throw new JavaException(safeMessage(e4));
    }
  }

  // 골격(SPEC-20261225-db-server-sql Plan 2)
  CXMExtractQuery extractQuery(String[] colList, String[] tabList) throws JavaException{
    return new CXMExtractQuery("");
  }

  int getRowCount(CXMExtractQuery query) throws JavaException{
    return 0;
  }

  String[][] ora_sqlGenSection(CXMExtractQuery query, int rowSet, int rowCnt) throws JavaException{
    return new String[][] {{"NONE"}};
  }

  public void ora_sqlVerifyCheck (String sql) throws JavaException{
    try{
      int idx = sql.indexOf("where");
      if(idx > 0){
        String select = sql.substring(0,idx);
        String where = "where rownum = 1 and "+sql.substring(idx + 6,sql.length());
        createStmtQuery(select + where);
      }else{
		createStmtQuery(sql + "where rownum = 1 ");
	  }
    }catch(JavaException je){
      throw new JavaException(je.getMessage());
    }
  }

  public int getRowCount(String a) throws JavaException{
    int rowCnt = 0;
    // 대문자로 바꾸지 않고 원래 글자 그대로 FROM 뒤를 씁니다. 대조한 이름과 문자열 값이 바뀌지 않게 합니다.
    int ind = -1;
    for(int i = 0; i + 4 <= a.length(); i++){
      if(a.regionMatches(true, i, "FROM", 0, 4)){ ind = i; break; }
    }
    a = a.substring(ind+4, a.length());

    a = _DBName + "select count(*) from "+a;
    try{
      this.createStmtQuery(a);
      _rs.next();
      rowCnt = _rs.getInt(1);
      _rs.close();
      _stmt.close();
    }catch(SQLException e){
      System.out.print("sqlGen : ");
	  System.err.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
	}catch(Exception e){
      System.out.print("sqlGen 2345: ");
	  System.err.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
    }
    return rowCnt;
  }

  public String[] getTableNames() throws JavaException{
    try {
	  String query = _CDC.getSQLManager().getTableSQL();
	  String name = _CDC.getSQLManager().getName();

      createStmtQuery(_DBName+query);
      _VEC.removeAllElements();

	  while(_rs.next()) {
	    _Val = _rs.getString(name);
		_Val = _Val.trim();
		_VEC.addElement(new String(_Val));
	  }

	  _rs.close();
	  _stmt.close();
	  _Tables = _CCT.vec2Str(_VEC);
      _VEC.removeAllElements();
	}catch(SQLException  e5){
	  System.out.print("getTableNames : ");
	  System.out.println(safeMessage(e5));
      throw new JavaException(safeMessage(e5));
	}
	return _Tables;
  }

  // getCharSet(sys.props$ 질의)은 없앴습니다. 값은 JDBC getString 그대로 씁니다(SPEC-20261223-oracle19c-only REQ-9, D-6).

  //*--------------------------[getColumnNames]---------------------------------*//
  //선택되어진 테이블의 컬럼을 리턴한다.
  //리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  public String[] getColumnAll(String tableNames) throws JavaException{
	int         columnNum;
	checkTable(tableNames);
	_VEC.removeAllElements();
	try{
	  String query = _CDC.getSQLManager().getColumnName(tableNames);
      createStmtQuery(_DBName+query);
      columnNum = _rsmd.getColumnCount();
	  String val = "";
	  String test = "";
	  int leng = 0;
      String isNull = "";
	  for(int i = 1; i <= columnNum; i++){
		val = _rsmd.getColumnLabel(i);
		val= val+","+_rsmd.getColumnTypeName(i);
		leng = _rsmd.getColumnDisplaySize(i);
        test = _CCT.int2Str(leng);

        int nullable = _rsmd.isNullable(i);
        if(nullable == 0) isNull = "NOT NULL";
        else if(nullable == 1) isNull = "NULL";
        else isNull = "unKnown";

		val = val+","+test+","+isNull;
		_VEC.addElement(new String(val));
	  }

	  _rs.close();
	  _Tables = _CCT.vec2Str(_VEC);

	}catch(SQLException ee5){
	  System.out.print("getColumnNames : ");
	  System.out.println(safeMessage(ee5));
      throw new JavaException(safeMessage(ee5));
	}
	return _Tables;
  }

  //*--------------------------[getColumnNames]---------------------------------*//
  //선택되어진 테이블의 컬럼을 리턴한다.
  //리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  public String[] getColumnNames(String tableNames) throws JavaException{
	int         columnNum;
	checkTable(tableNames);
	_VEC.removeAllElements();
	try{
	  String query = _CDC.getSQLManager().getColumnName(tableNames);

      createStmtQuery(_DBName+query);
      columnNum = _rsmd.getColumnCount();
	  String val = "";
	  int ll = 0;
	  for (int i = 0; i < columnNum; i++){
		val = _rsmd.getColumnLabel(i+1);
		_VEC.addElement(new String(val));
	  }
	  _rs.close();
	  _stmt.close();
	  _Tables = _CCT.vec2Str(_VEC);

	}catch(SQLException ee5){
      throw new JavaException(safeMessage(ee5));
	}
	return _Tables;
  }

  public String[] ora_getPKColumn(String tableNames) throws JavaException{
    String  query = _CDC.getSQLManager().getPKColumns();
    try{
      _Tables = null;
      preparedQuery(query, tableNames);
 	  String val;

	  while(_rs.next()){
	    val = _rs.getString(1);
    	_VEC.addElement(new String(val));
	  }

	  _rs.close();
      _Tables = _CCT.vec2Str(_VEC);

    }catch(SQLException ee5){
	  System.out.println(safeMessage(ee5));
      throw new JavaException(safeMessage(ee5));
    }catch(Exception e5){
	  System.out.println(safeMessage(e5));
      throw new JavaException(safeMessage(e5));
    }
	return _Tables;
  }

  private String sqlMaker(String[] col, String tab){
    String query = "SELECT ";
    for(int n = 0; n < col.length; n++){
      query = query + col[n]+" ,";
    }
    query = query.substring(0,query.length() - 1);
    // 대조한 이름을 그대로 씁니다(대문자 변환 없음).
    return query + " FROM "+tab;
  }

  // 테이블의 열 이름(메타데이터)을 SQL에 넣기 전에 따옴표 없는 식별자인지 봅니다(REQ-7, REQ-8).
  private String[] plainColumnNames(String tabName) throws JavaException{
    String[] columns = getColumnNames(tabName);
    for(int i = 0; i < columns.length; i++){
      if(!isPlainIdentifier(columns[i])) throw new JavaException("Column name is not a plain Oracle identifier.");
    }
    return columns;
  }

  public String[][] ora_sqlGenSection(String tabName, int rowSet ,int rowCnt) throws JavaException{
    String[] columns = plainColumnNames(tabName);
    if(rowCnt < 1){
      obj = new String[1][1];
      obj[0][0] = "NONE";
      return obj;
    }

    String[] tableName = {tabName};
    String sql = sqlMaker(columns,tabName)   ;
    int rowUntil = rowSet + 20;

	try{
      if (rowCnt < rowUntil) rowUntil = rowCnt + 1;
      if(rowSet >= rowUntil) {
      obj = new String[1][1];
      obj[0][0] = "NONE";
      return obj;
    }

    String query = _CDC.getSQLManager().getExeSql(columns,tableName,sql);
    this.preparedQuery(query, rowSet - 1, rowUntil);
	int k = _rsmd.getColumnCount();

    obj = null;
    obj = new String[rowUntil - rowSet][k];
    String t ="";
    int tt = 0;

    String columnValue = "";

    while(_rs.next()){
      if(tt == rowUntil - rowSet) break;
      for (int i = 0; i < k; i++) {
        if(_rs.getString(i+1) != null) {
          columnValue = _rs.getString(i+1);
        }else columnValue = "값이 없어요!!!";
        obj[tt][i] = columnValue;
      }
      tt++;
    }

    if(tt == 0) {
      obj = new String[1][1];
      obj[0][0] = "NONE";
      return obj;
    }

    _rs.close();
    _stmt.close();
	
	}catch(SQLException ex){
      System.out.print("sqlGen : ");
	  System.err.println(safeMessage(ex));
      throw new JavaException(safeMessage(ex));
	}catch(Exception e){
      System.out.print("sqlGen 2ora: ");
	  System.err.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
    }
    return obj;
  }

  public String[][] ora_sqlGenSection(String[] colList, String[] tabList, String sql, int rowSet ,int rowCnt) throws JavaException{
    checkColumns(colList, tabList);
    if(rowCnt < 1){
      obj = new String[1][1];
      obj[0][0] = "NONE";
      return obj;
    }

    int rowUntil = rowSet + 20;
 
	try{
      if(rowCnt < rowUntil) rowUntil = rowCnt + 1;
      if(rowSet >= rowUntil){
        obj = new String[1][1];
        obj[0][0] = "NONE";
        return obj;
      }

      String query = _CDC.getSQLManager().getExeSql(colList,tabList,sql);
      this.preparedQuery(query, rowSet - 1, rowUntil);
      int k = _rsmd.getColumnCount();

      obj = null;
      obj = new String[rowUntil - rowSet][k];
      String t ="";
      int tt = 0;

      String columnValue = "";

      while(_rs.next()) {
        if(tt == rowUntil - rowSet) break;
        for(int i = 0; i < k; i++){
          if(_rs.getString(i+1) != null) {
            columnValue = _rs.getString(i+1);
          }else columnValue = "값이 없어요!!!";
            obj[tt][i] = columnValue;
        }
        tt++;
      }

      if(tt == 0) {
        obj = new String[1][1];
        obj[0][0] = "NONE";
        return obj;
      }

      _rs.close();
      _stmt.close();

    }catch(SQLException ex){
      System.out.print("sqlGen : ");
	  System.err.println(safeMessage(ex));
      throw new JavaException(safeMessage(ex));
	}catch(Exception e){
      System.out.print("sqlGen 2ora: ");
	  System.err.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
    }
    return obj;
  }

  public String[][] ora_sqlQuery(String sql, int rowCnt) throws JavaException{
    if(rowCnt < 1){
      obj = new String[1][1];
      obj[0][0] = "none";
      return obj;
    }

    try{
      this.createStmtQuery(sql);
	  int k = _rsmd.getColumnCount();

      if(rowCnt > 20) rowCnt = 20;
      obj = null;
      obj = new String[rowCnt][k];
      String t ="";
      int tt = 0;

      String columnValue = "";

      while(_rs.next()){
        if(tt == rowCnt) break;
        for(int i = 0; i < k; i++){
          if(_rs.getString(i+1) != null){
            columnValue = _rs.getString(i+1);
          }else columnValue = "값이 없어요!!!";
          obj[tt][i] = columnValue;
        }
        tt++;
      }

      _rs.close();
      _stmt.close();

    }catch(SQLException ex){
	   System.out.print("sqlGen : ");
	   System.err.println(safeMessage(ex));
       throw new JavaException(safeMessage(ex));
	}catch(Exception e){
      System.out.print("sqlGen 2ora: ");
	  System.err.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
    }
    return obj;
  }

  public String[] ora_ColumnOnlyOnesqlQuery(String sql, int rowCnt)  throws JavaException{
    try{
      this.createStmtQuery(sql);

      _Tables = null;
      _Tables = new String[rowCnt];
      String t ="";
      int tt = 0;

      String columnValue = "";

      while(_rs.next()){
        if(_rs.getString(1) != null){
          columnValue = _rs.getString(1);
        }else columnValue = " ";
          _Tables[tt] = columnValue;
          tt++;
      }

      _rs.close();
      _stmt.close();

    }catch(SQLException ex){
      System.out.print("ora_ColumnOnlyOnesqlQuery : ");
      System.err.println(safeMessage(ex));
      throw new JavaException(safeMessage(ex));
    }catch(Exception e){
      System.out.print("sqlGen 2ora: ");
      System.err.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
    }
    return _Tables;
  }

  public boolean  ora_sqlExeEnd(int colsNum, String projectpath, String projectname, int index) throws JavaException{
    try{
      FOS.close();

      CXMDBExtractRunner cder = new CXMDBExtractRunner();
      String devider = ";";

      long rows = cder.extract("temp.txt","arc"+String.valueOf(index),colsNum,devider.getBytes(), System.getProperty("minerdir") + "/xmminer/user/" + projectname + "/");
      // runner의 데이터·인덱스 쓰기 실패(-1)도 실행 실패로 돌려줍니다(SPEC-20261223-oracle19c-only REQ-11).
      if(rows < 0) throw new JavaException("Could not write the extracted data or index files.");
    }catch(JavaException je){
      throw je;
    }catch(Exception je){
      // 예외를 삼키지 않고 실행 실패(-1)로 돌려줍니다(SPEC-20261223-oracle19c-only REQ-11).
      throw new JavaException("Could not write the extracted data (" + je.getClass().getSimpleName() + ").");
    }

    return true;
  }

  // 추출한 값과 SQL은 출력하지 않습니다(SPEC-20261223-oracle19c-only REQ-5). NULL 칸은 빈 값으로 쓰고
  // 다음 행을 계속 읽으며(REQ-10, D-8), 그 밖의 예외는 실패로 돌려줍니다(REQ-11).
  // 드라이버 오류 문구는 값을 담을 수 있으므로 예외 메시지에는 행 번호와 오류 코드만 넣습니다.
  public boolean ora_sqlExeRun(String sql, XMBXNodeDB xx) throws JavaException{
    xx.SetPBValue(0);
    int u = 0;
    try{
      if(_rs != null) _rs.close();
	  if(_stmt != null) _stmt.close();
      _stmt  = _Con.createStatement();
      _rs = _stmt.executeQuery(sql);
      _rsmd = _rs.getMetaData();
      int k = _rsmd.getColumnCount();
      String c = "\n";
      byte[] enter = c.getBytes();

      while(_rs.next()){
        for(int ii = 0; ii < k ; ii++){
          if(xx.KeepRunning() == false) {
            _rs.close();
            _stmt.close();
            return false;
          }
// ★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★
// ★ 날짜는 이 부분을 고쳐야 한다 DB의 메타데이터(_rsmd)를 읽어서 datetime형이 있는 경우 이를 변환해서 넣는다
// ★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★★
//        if(u!=0) FOS.write(enter);
          String value = _rs.getString(ii+1);
          if(value != null) FOS.write(value.getBytes());
          if(ii != k-1) FOS.write(";".getBytes());
          //xx.SetRunMessage(_rs.getString(ii+1));
        }
		FOS.write(enter);
        xx.SetPBValue(u);
        u++;
      }
      _rs.close();
      _stmt.close();
    }catch(SQLException ex){
      throw new JavaException("Extraction failed at row " + (u + 1) + " (error code " + ex.getErrorCode() + ").");
    }catch(Exception e){
      throw new JavaException("Extraction failed at row " + (u + 1) + " (" + e.getClass().getSimpleName() + ").");
    }
    return true;
  }

  public boolean  ora_sqlExeStart(String sql,int colsNum, String projectpath, String projectname) throws JavaException{
    String projectfullpath = System.getProperty("minerdir") + "/xmminer/user/" + projectname + "/data/";
    CXMMetaDataSaver cmds = new CXMMetaDataSaver();
    cmds.setFileStatus(projectname, "xnodedb");

    cmds.setProfile("sql",sql);
    cmds.setProfile("colnum",_CCT.int2Str(colsNum));
    cmds.close();

    File dir = new File(projectfullpath);
 	if (!dir.exists()) dir.mkdir();
 
	try{
      FOS = new  FileOutputStream(projectfullpath+"temp.txt");
    }catch (FileNotFoundException cte){
      throw new JavaException(cte.getMessage());
    }
    return true;
  }

  public String[][] sqlGenPreview(String[] c, String[] d, String str) throws JavaException{
    checkColumns(c, d);
    String a = _CDC.getSQLManager().getExeSql(c, d, str);
    // 1~100번째 행(num > 0 and num < 101)만 가져오므로 행 수는 원래 질의의 행 수와 100 중 작은 값입니다.
    int rowCount = Math.min(this.getRowCount(str), 100);

    try{
      this.preparedQuery(a, 0, 101);

      int k = _rsmd.getColumnCount();

      obj = null;
      obj = new String[rowCount][k];
      String t ="";
      int tt = 0;

      String columnValue = "";

      while(_rs.next()){
        if(tt == rowCount) break;
        for(int i = 0; i < k; i++){
          if(_rs.getString(i+1) != null){
            columnValue = _rs.getString(i+1);
          }else columnValue = "값이 없어요!!!";
          obj[tt][i] = columnValue;
        }
        tt++;
      }
      _rs.close();
      _stmt.close();
    }catch(SQLException ex){
      System.out.print("sqlGen : ");
      System.err.println(safeMessage(ex));
      throw new JavaException(safeMessage(ex));
    }catch(Exception e){
      System.out.print("sqlGen 2_preview: ");
      System.err.println(safeMessage(e));
      obj = new String[1][1];
      obj[0][0] = "Null";
      throw new JavaException(safeMessage(e));
    }
    return obj;
  }

  public String[] ora_getFKTable(String tab_name) throws JavaException{
    checkTable(tab_name);
    String query = _CDC.getSQLManager().getFKTable();
    String[] value;
    try{
      this.preparedQuery(query, tab_name);
	  int i = 0;
	  String tName = "";
	  String con = "";

      _VEC.removeAllElements();

	  while(_rs.next()) {
        i++;
        _VEC.addElement(_rs.getString(1));
	  }
	  _rs.close();
	  _stmt.close();
      
	  if(i > 0){
        _Tables = _CCT.vec2Str(_VEC);
      }else{
        String[] er = new String[1];
        er[0] = "none";
        _Tables = er;
      }
    }catch(SQLException e){
      System.out.print("ora_getFKTable : ");
      System.out.println(safeMessage(e));
      throw new JavaException(safeMessage(e));
    }
    return _Tables;
  }

  public String  getTableDataViewSQL(String tableName){
    return _CDC.getSQLManager().getRowCount(tableName);
  }

  public String[] getColumnList(String tableName) throws JavaException {
    String[] test1;
    test1 = null;
    try{
      test1 = getColumnNames(tableName);
    }catch(JavaException e){
      throw new JavaException(safeMessage(e));
    }
    return test1;
  }

}