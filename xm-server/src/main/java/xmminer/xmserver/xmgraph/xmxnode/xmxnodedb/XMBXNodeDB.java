package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.*;
import java.lang.*;
import java.awt.*;
import java.sql.*;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmlib.xmtable.*;
import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.ServerText;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMBXNodeDB{
  private static final Logger logger = LoggerFactory.getLogger(XMBXNodeDB.class);

  //start member variables declaration
  String[] _Tables;
  String[][] obj;

  Statement _stmt = null ;

  CXMConvertType _CCT = new CXMConvertType();
  CXMDBConn _CDC ;
  volatile CXMDataDBModule _CDDM;

  String _DBName;
  boolean lb_init = false;
  Connection _Con;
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
      int row = _CDDM.countTable(tabName);
      return _CDDM.ora_sqlGenSection(tabName, rowSet, row);
    }catch(JavaException je){
      String[][] ttt = new String[1][1];
      ttt[0][0] = "none";
      return ttt;
    }
  }

  // 아래 세 메서드는 SQL 문장을 받지 않고 열·테이블 목록을 받아 서버가 SELECT를 만듭니다
  // (SPEC-20261225-db-server-sql REQ-2, REQ-3). 실패는 XNodeDBException의 message(요청의 언어)로 알립니다(REQ-12).

  // 화면에 보일 SQL입니다.
  public String getSql(String[] colList, String[] tabList) throws XNodeDBException {
    try{
      return query(colList, tabList).sql;
    }catch(Exception e){
      throw new XNodeDBException(CXMDataDBModule.safeMessage(e));
    }
  }

  //생성한 SQL의 결과를 rowSet번째 행부터 부분적으로 넘겨준다.(현재 20개씩 보여준다.)
  public String[][] sqlGenPreview(String[] colList, String[] tabList, int rowSet) throws XNodeDBException {
    try{
      CXMExtractQuery query = query(colList, tabList);
      return _CDDM.ora_sqlGenSection(query, rowSet, _CDDM.getRowCount(query));
    }catch(Exception e){
      throw new XNodeDBException(CXMDataDBModule.safeMessage(e));
    }
  }

  private CXMExtractQuery query(String[] colList, String[] tabList) throws JavaException {
    if(!_CDC.ConCheck()) throw new JavaException(ServerText.get("db.notConnected"));
    classInit();
    return _CDDM.extractQuery(colList, tabList);
  }

  public String[][] sqlQuery(String tabName){
    try{
      this.classInit();
      _CDDM.checkTable(tabName);
      int rcnt = _CDDM.countTable(tabName + " where rownum < 21");
      if (rcnt > 20) rcnt = 20;
      return _CDDM.ora_tableRows(tabName, rcnt);
    }catch(JavaException je){
       return null;
    }
  }

  // 닫기가 실패해도 이 노드는 미접속이 됩니다(SPEC-20261225-rest-db-node REQ-4, REQ-5).
  public boolean dbDisConnect(){
    try{ return _CDC.dbDisConnect(); }
    catch(JavaException je){ return false; }
    finally{
      _CDC = new CXMDBConn();
      _CDDM = null;
    }
  }

  public boolean isConnected(){
    return _CDC.ConCheck();
  }

  public String[] getTableNames(){
    try{
      classInit();
      return _CDDM.getTableNames();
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

  int m_pbMin ;
  volatile int m_pbMax ;
  volatile int m_pbValue;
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

  // 실행 스레드가 행 수를 센 뒤의 값입니다. 그 전에는 0입니다.
  public int GetPBMax () {
    return m_pbMax;
  }

  public int GetPBValue () {
    // IMPLEMENT:
    return m_pbValue;
  }

  public void SetPBValue (int x) {
    // IMPLEMENT:
    m_pbValue = x;
  }

  private final Object m_stopLock = new Object();
  private volatile boolean m_bStop;
  private volatile boolean m_bAlive;
  private boolean m_bCommitted;   // 추출 파일을 arc 파일로 바꾸기 시작했는지(m_stopLock으로 보호)
  private volatile String m_runError;

  // 실행 스레드를 띄우기 전에 부릅니다. Run은 중지 표시를 지우지 않으므로 시작 전에 누른 중지도 남습니다
  // (SPEC-20261225-db-server-sql REQ-9).
  public void InitRunning() {
    synchronized(m_stopLock){
      m_bStop = false;
      m_bCommitted = false;
    }
    m_pbMax = 0;
    m_pbValue = 0;
    m_runError = null;
  }

  // 마지막 Run이 실패한 이유(실행을 시작한 요청의 언어)입니다.
  public String GetRunError() {
    return m_runError;
  }

  // 저장된 sql 키는 읽지 않고 colList·tabList로 SQL을 다시 만듭니다(REQ-7). 돌려주는 값은 XMGEStatus의 값입니다.
  // SQL·값은 출력하지 않습니다(SPEC-20261223-oracle19c-only REQ-5).
  public int Run (int index, String projectpath, String projectname) {
    m_bAlive = true;
    try{
      if(m_bStop) return XMGEStatus.RUN_NORUN;
      if(!_CDC.ConCheck()) throw new JavaException(ServerText.get("db.notConnected"));
      classInit();
      CXMExtractQuery query = _CDDM.extractQuery(storedList("colList", projectname), storedList("tabList", projectname));
      m_pbMax = _CDDM.getRowCount(query);
      if(m_bStop) return XMGEStatus.RUN_NORUN;
      _CDDM.ora_sqlExeStart(projectname);
      int rows = _CDDM.ora_sqlExeRun(query, this);
      if(rows < 0 || !commit()) return XMGEStatus.RUN_NORUN;
      _CDDM.ora_sqlExeEnd(query.aliases.length, projectname, index, rows);
      saveRowCount(projectname, "arc"+index, rows);
      return XMGEStatus.RUN_SUCCESS;
    }catch(Exception e){
      // 중지(Statement.cancel)가 낸 조회 오류는 실패가 아닙니다.
      if(m_bStop) return XMGEStatus.RUN_NORUN;
      m_runError = CXMDataDBModule.safeMessage(e);
      logger.error("JavaException : {}", ServerText.english(m_runError));
      return XMGEStatus.RUN_ERROR;
    }finally{
      if(_CDDM != null) _CDDM.closeExtractFile();
      m_bAlive = false;
    }
  }

  private boolean commit() {
    synchronized(m_stopLock){
      if(m_bStop) return false;
      m_bCommitted = true;
      return true;
    }
  }

  private String[] storedList(String key, String projectname) throws JavaException {
    String[] values = null;
    try{
      values = getProfiles(key, projectname);
    }catch(RuntimeException e){
      // 설정 파일이 없으면 읽는 쪽이 예외를 냅니다.
    }
    if(values == null || values.length == 0 || (values.length == 1 && values[0].equals("nonenull"))){
      throw new JavaException(ServerText.get("db.extractNotConfigured"));
    }
    return values;
  }

  // 실제 추출 행 수를 arc 메타에 씁니다(REQ-10). CXMMetaDataSaver는 쓰기 실패를 알리지 않아 다시 읽어 확인합니다.
  private void saveRowCount(String projectname, String arc, int rows) throws JavaException {
    CXMMetaDataSaver mds = new CXMMetaDataSaver();
    mds.setFileStatus(projectname, arc);
    mds.setProfile("NUMBER_OF_ROWS", _CCT.int2Str(rows));
    mds.close();
    requireRowCount(projectname, arc, rows);
  }

  private void requireRowCount(String projectname, String arc, int rows) throws JavaException {
    String saved = null;
    try{
      CXMMetaDataReader mdr = new CXMMetaDataReader();
      mdr.setFileStatus(projectname, arc);
      saved = mdr.getProfile("NUMBER_OF_ROWS");
      mdr.close();
    }catch(RuntimeException e){
      // 메타 파일을 읽을 수 없습니다.
    }
    if(!_CCT.int2Str(rows).equals(saved)) throw new JavaException(ServerText.get("db.metadataNotWritten"));
  }

  public boolean KeepRunning () {
    return(!m_bStop);
  }

  // 진행 중인 조회를 끊습니다. 추출 파일을 arc 파일로 바꾸기 시작한 뒤에는 중지를 받지 않고 false를 돌려줍니다.
  public boolean StopRunning () {
    synchronized(m_stopLock){
      if(m_bCommitted) return false;
      m_bStop = true;
    }
    CXMDataDBModule module = _CDDM;
    if(m_bAlive && module != null) module.cancel();
    return true;
  }

  public boolean IsRunning () {
    // IMPLEMENT:
    return(m_bAlive);
  }

  // 메타 파일을 쓰기 전에 SQL 생성, 열 타입, 행 수 조회를 먼저 확인합니다(REQ-12).
  public boolean MetaDataCreate(String[] colList, String[] tabList, String[] typeList, int index, String projectname)
      throws XNodeDBException {
    try{
      CXMExtractQuery query = query(colList, tabList);
      int numRows = _CDDM.getRowCount(query);
      checkTypes(colList, typeList, projectname);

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
      cmds.setProfile("NUMBER_OF_ROWS",_CCT.int2Str(numRows));
      cmds.close();
      requireRowCount(projectname, "arc"+index, numRows);
      CXMSetMetaDataColumnProperty c = new  CXMSetMetaDataColumnProperty();
      c.setColumnProperty(projectname, "arc"+index);
      return true;
    }catch(Exception e){
      String message = CXMDataDBModule.safeMessage(e);
      logger.error("MetaDataCreate : {}", ServerText.english(message));
      throw new XNodeDBException(message);
    }
  }

  // lib 메타(datatype)에 없는 열 타입은 열 속성을 만들 수 없습니다.
  private void checkTypes(String[] colList, String[] typeList, String projectname) throws JavaException {
    if(typeList == null || typeList.length != colList.length){
      throw new JavaException(ServerText.get("db.columnTypeRequired"));
    }
    CXMMetaDataReader types = new CXMMetaDataReader();
    types.setFileStatus(projectname, "datatype");
    for(int i = 0; i < typeList.length; i++){
      String type = typeList[i] == null ? null : types.getProfile(typeList[i].toUpperCase());
      String[] property = type == null ? null : types.getProfiles(type + "_TYPE");
      if(property == null || property.length < 3){
        // 요청 값은 문구에 넣지 않습니다(SPEC-20261225-rest-db-node REQ-6).
        throw new JavaException(ServerText.get("db.columnTypeUnsupported"));
      }
    }
    types.close();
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
