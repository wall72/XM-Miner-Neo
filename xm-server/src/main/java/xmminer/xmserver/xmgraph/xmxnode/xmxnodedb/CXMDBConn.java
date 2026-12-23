package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.sql.*;

public class CXMDBConn {

  CXMSQLManager _SQLM ;

  Connection	_con = null ;
  String _Driver;
  String _DBName;

  boolean bb = false;

  // Oracle 19c Thin 드라이버만 씁니다(SPEC-20261223-oracle19c-only REQ-2, D-1).
  static final String ORACLE_DRIVER = "oracle.jdbc.OracleDriver";
  static final String ORACLE_THIN_PREFIX = "jdbc:oracle:thin:@";

  // 접속을 맡는 이음새(SPEC-20261223-oracle19c-only Plan 2, D-7).
  // 테스트는 가짜 JDBC 접속기를 넣어 실제 DB와 DriverManager에 접속하지 않습니다.
  // ojdbc17은 서비스 로더로 DriverManager에 등록되므로 Class.forName을 부르지 않습니다.
  interface Connector {
    Connection connect(String url, java.util.Properties props) throws SQLException;
  }

  static final Connector DRIVER_MANAGER = DriverManager::getConnection;

  static Connector connector = DRIVER_MANAGER;

  public CXMDBConn() {}

  //*--------------------------[dbConnect]---------------------------------
  //DB에 접속하는 Method
  //리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  // 저장된 드라이버 이름은 무시하고 늘 Oracle로 접속합니다(D-3). URL·ID·비밀번호는 출력하지 않고,
  // 드라이버 오류 문구도 URL이나 자격 증명을 담을 수 있어 예외 메시지에 넣지 않습니다(REQ-3, REQ-5).
  public boolean dbConnect(String driver, String url, String loginID, String password) throws JavaException{
    if(url == null || !url.startsWith(ORACLE_THIN_PREFIX)){
      throw new JavaException("Only Oracle thin URLs (" + ORACLE_THIN_PREFIX + "...) are supported.");
    }
    try{
      _Driver = ORACLE_DRIVER;
      java.util.Properties props = new java.util.Properties();
	  props.put("user", loginID);      // 필요하면 설정한다.
	  props.put("password", password);  // 필요하면 설정한다.
	  _con = connector.connect(url, props);
      _DBName = "";
    }catch(SQLException e){
      throw new JavaException("Could not connect to the Oracle database (error code " + e.getErrorCode() + ").");
    }
    _SQLM = new CXMORASQL();
    bb = true;
	return true;
  }

  //*--------------------------[dbDisConnect]---------------------------------*//
  //DB와의 접속을 끊는 Method
  //리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  public boolean dbDisConnect() throws JavaException{
    try {
	  if (_con != null) _con.close();
      bb = false;
	}catch(SQLException  e4){
      throw new JavaException(CXMDataDBModule.dbError(e4)); // 드라이버 메시지를 넣지 않습니다(REQ-5).
	}
	return true;
  }

  public Connection getConn(){
    return _con;
  }

  public boolean ConCheck(){
    return bb;
  }

  public String getDBName(){
    return _DBName+" ";
  }

  public String getDriverName(){
    return _Driver;
  }

  public CXMSQLManager getSQLManager(){
    return _SQLM;
  }

}