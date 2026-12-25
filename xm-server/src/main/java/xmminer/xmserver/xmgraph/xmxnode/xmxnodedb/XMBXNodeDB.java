package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.*;
import java.lang.*;
import java.awt.*;
import java.sql.*;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmlib.xmtable.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

public class XMBXNodeDB{

  //start member variables declaration
  String[] _Tables;
  String[][] obj;

  Statement _stmt = null ;

  CXMConvertType _CCT = new CXMConvertType();
  CXMDBConn _CDC ;
  CXMDataDBModule _CDDM;

  String _DBName;
  boolean lb_init = false;
  Connection _Con;

  String sql ;
  String colsNum;
  //end of member variables declaration

  //Constructor
  public XMBXNodeDB() {
    super();
// 	init();
   _CDC = new CXMDBConn();
  }

  // DB 문자 집합을 묻지 않습니다(SPEC-20261223-oracle19c-only REQ-9, D-6).
  public void classInit(){
    _DBName = _CDC.getDBName();
    _Con = _CDC._con;
    _CDDM = new CXMDataDBModule(_CDC, _DBName);
    lb_init = true;
  }

  // DB X노드는 Oracle만 지원합니다(SPEC-20261223-oracle19c-only REQ-2). 드라이버 이름 분기는 없앴습니다.
  public String[] getFKTable(String tabName){
    try{
      return _CDDM.ora_getFKTable(tabName);
    }catch(JavaException je){
      return null;
    }
  }

//*--------------------------[getColumnNames]---------------------------------*//
//선택되어진 테이블의 컬럼을 리턴한다.
//리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  public String[] getColumnAll(String tabName){
    try{ return _CDDM.getColumnAll(tabName); }
    catch(JavaException je){ return null; }
  }

  public String[] getColumnList(String tabName){
    try{ return _CDDM.getColumnList(tabName); }
    catch(JavaException je){ return null; }
  }

  public String[][] sqlGenView(String rowNum, String tabName, int rowSet){
    try{
      // 목록에 없는 테이블 이름은 SQL에 넣지 않습니다(SPEC-20261223-oracle19c-only REQ-7, REQ-8).
      _CDDM.checkTable(tabName);
      int row = _CDDM.getRowCount("select * from "+tabName);
      return _CDDM.ora_sqlGenSection(tabName, rowSet, row);
    }catch(JavaException je){
      String[][] ttt = new String[1][1];
      ttt[0][0] = "none";
      return ttt;
    }
  }

//SQL문 생성기를 통해서 생성된 SQL을 실행시 그 값을 부분적으로 넘겨준다.(현재 20개씩 보여준다.)
//colList는 컬럼 리스트를   tabList는 테이블 리스트를
//sql는 실제 sql문을   rowSet은 가지고 오는 로우의 시작점을 의미한다.
  public String[][] sqlGenPreview(String[] colList, String[] tabList, String sql, int rowSet) throws XNodeDBException {
    try{
      // 열·테이블 이름을 목록과 대조한 뒤에만 클라이언트 SQL을 실행합니다(REQ-7, REQ-8, D-5).
      _CDDM.checkColumns(colList, tabList);
      _CDDM.ora_sqlVerifyCheck(sql);
      int rowCnt = _CDDM.getRowCount(sql);
      return _CDDM.ora_sqlGenSection(colList, tabList, sql, rowSet, rowCnt);
    }catch(JavaException je){
      throw new XNodeDBException(je.getMessage());
    }
  }

  public String[][] sqlQuery(String sql){
    try{
      String[][] str2Arr;
      this.classInit();
      _CDDM.checkTable(sql); // 여기서 sql은 테이블 이름입니다(REQ-7, REQ-8).
      sql = "select * from "+sql +" where rownum < 21";
      int rcnt = this.getRowCount(sql);
      if (rcnt > 20) rcnt = 20;
      str2Arr = _CDDM.ora_sqlQuery(sql, rcnt);
      return str2Arr;
    }catch(JavaException je){
       return null;
    }
  }

  public boolean dbDisConnect(){
    try{ return _CDC.dbDisConnect(); }
    catch(JavaException je){ return false; }
  }

  public String[] getTableNames(){
    try{
      classInit();
      return _CDDM.getTableNames();
    }catch(JavaException je){
      return null;
    }
  }

  public String[] ColumnOnlyOnesqlQuery(String query){ // throws JavaException {
    try{
      String[] str2Arr;
      int rcnt = this.getRowCount(sql);
      str2Arr = _CDDM.ora_ColumnOnlyOnesqlQuery(sql, rcnt);
      return str2Arr;
    }catch(JavaException je){
      return null;
    }
  }

  public String getProfile(String key, String projectname){
    CXMMetaDataReader mdr = new CXMMetaDataReader();
    mdr.setFileStatus(projectname, "xnodedb");
    String value = mdr.getProfile(key);
    mdr.close();
    return value;
  }

  public String[] getProfiles(String key, String projectname){
    CXMMetaDataReader mdr = new CXMMetaDataReader();
    mdr.setFileStatus(projectname, "xnodedb");
    String[] values = mdr.getProfiles(key);
    mdr.close();
    return values;
  }

  public void setProfile(String key, String value, String projectname){
    CXMMetaDataSaver mds = new CXMMetaDataSaver();
    mds.setFileStatus(projectname, "xnodedb");
    mds.setProfile(key, value);
    mds.close();
  }

  public void setProfiles(String key, String[] values, String projectname){
    CXMMetaDataSaver mds = new CXMMetaDataSaver();
    mds.setFileStatus(projectname, "xnodedb");
    mds.setProfiles(key, values);
    mds.close();
  }

  public  boolean dbConnect(String driver, String url, String loginID, String password) throws XNodeDBException {
    try{
      return _CDC.dbConnect(driver, url, loginID, password);
    }catch(JavaException e){
      throw new XNodeDBException(e.getMessage());
    }
  }

  public int getRowCount(String a) throws JavaException {
    this.classInit();
    return _CDDM.getRowCount(a);
  }

  int m_pbMin ;
  int m_pbMax ;
  int m_pbValue;
  int max ;
  int min = 1;

  public int GetPBMin () {    // must be called by client and only once!
    // IMPLEMENT:
    SetPBMin();
    return m_pbMin;
  }

  public void SetPBMin () {
    m_pbMin = min;
  }

  public int GetPBMax (int index, String projectname) {    // must be called by client and only once!
    // IMPLEMENT:
    SetPBMax(index, projectname);
    return m_pbMax;
  }

  public void SetPBMax (int index, String projectname) {
    CXMMetaDataReader cdr = new CXMMetaDataReader();
    cdr.setFileStatus(projectname, "xnodedb");
  	sql = cdr.getProfile("sql");
   	colsNum = cdr.getProfile("colnum");
   	cdr.close();
   	try{
      m_pbMax  = getRowCount(sql);
   	} catch (Exception e) {
      // 드라이버 메시지 대신 오류 코드·SQLState만 찍습니다(SPEC-20261223-oracle19c-only REQ-5).
      System.err.println("SetPBMax : " + CXMDataDBModule.safeMessage(e));
   	}
  }

  public int GetPBValue () {
    // IMPLEMENT:
    return m_pbValue;
  }

  public void SetPBValue (int x) {
    // IMPLEMENT:
    m_pbValue = x;
  }

  boolean m_bStop;
  boolean m_bAlive;

  public int PerformRunning(int index, String projectpath, String projectname){
   	m_pbMin = 1;
    // SQL·값을 출력하지 않습니다(SPEC-20261223-oracle19c-only REQ-5).
    try{
      _CDDM.ora_sqlExeStart(sql, _CCT.str2Int(colsNum), projectpath, projectname);
      _CDDM.ora_sqlExeRun(sql, this);
      _CDDM.ora_sqlExeEnd(_CCT.str2Int(colsNum), projectpath, projectname,index);
      return(0);
    }catch(JavaException je){
      System.out.println("JavaException : "+CXMDataDBModule.safeMessage(je));
      return -1;
    }
  }


  // 골격(SPEC-20261225-db-server-sql Plan 2)
  public void InitRunning() {
  }

  public String GetRunError() {
    return null;
  }

  public int GetPBMax() {
    return m_pbMax;
  }

  public String getSql(String[] colList, String[] tabList) throws XNodeDBException {
    return "";
  }

  public String[][] sqlGenPreview(String[] colList, String[] tabList, int rowSet) throws XNodeDBException {
    return new String[][] {{"NONE"}};
  }

  public boolean MetaDataCreate(String[] colList, String[] tabList, String[] typeList, int index, String projectname)
      throws XNodeDBException {
    return true;
  }

  public int Run (int index, String projectpath, String projectname) {
    // IMPLEMENT:
    SetPBMax(index, projectname);
    m_bStop = false;
    m_bAlive = true;
    int r = PerformRunning(index, projectpath, projectname);
    //Stop 처리 필요...e.g. meta-data 처리...
    m_bAlive = false;
    m_bStop = true;
    return(r);
  }

  public boolean KeepRunning () {
    return(!m_bStop);
  }

  public boolean StopRunning () {
    // IMPLEMENT:
    m_bStop = true;
    return true;
  }

  public boolean IsRunning () {
    // IMPLEMENT:
    return(m_bAlive);
  }

  public boolean MetaDataCreate(String[] colList, String[] typeList, int index, String projectname){
    try{
      CXMMetaDataReader cdr = new CXMMetaDataReader();
      cdr.setFileStatus(projectname, "xnodedb");
      String sql = cdr.getProfile("sql");
      cdr.close();
      CXMMetaDataSaver cmds = new CXMMetaDataSaver();
      cmds.deleteAllProfile();
      cmds.setFileStatus(projectname, "arc"+index);
      cmds.setProfile("PREVIOUS_NODE", "XMXNodeDB");
      cmds.setProfile("DATA_FILE", "arc"+index);
      cmds.setProfile("NUMBER_OF_COLUMNS", _CCT.int2Str(colList.length));
      cmds.setProfiles("COLUMN_LIST", colList);
      cmds.setProfile("ROW_INDEX", "arc"+index);
      String[] a = new String[colList.length];
      for(int i = 0; i < colList.length;i++){
        a[i] = _CCT.int2Str(i+1);
        cmds.setProfile(colList[i],typeList[i]);
      }
      cmds.setProfiles("COLUMN_INDEX", a);
      int numRows  = getRowCount(sql);
      cmds.setProfile("NUMBER_OF_ROWS",_CCT.int2Str(numRows));
      cmds.close();
      CXMSetMetaDataColumnProperty c = new  CXMSetMetaDataColumnProperty();
      c.setColumnProperty(projectname, "arc"+index);
    }catch(Exception eee){
      System.out.println(CXMDataDBModule.safeMessage(eee));
    }
    return true;
  }

//  public static ServerMonitorPage monitor = null;
//  private void init() {
//    java.util.ResourceBundle res = java.util.ResourceBundle.getBundle("xmminer.xmserver.ServerResources");
//    String name = "XMBXNodeDB";
//    if(monitor==null){
////    monitor = ServerMonitor.addPage(this, name);
////    monitor.showObjectCounter(true);
////	  monitor.showReadCounter(true);
////	  monitor.showWriteCounter(true);
//      ServerMonitor.register(name);
//    }
////    monitor.updateObjectCounter(1);
//    ServerMonitor.log(ServerResources.format(res.getString("created"), name));
//  }
}