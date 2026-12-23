package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.sql.*;

public class CXMDBConn {

  CXMSQLManager _SQLM ;

  Connection	_con = null ;
  String _Driver;
  String _DBName;

  boolean bb = false;

  // 드라이버 적재와 접속을 맡는 이음새(SPEC-20261223-oracle19c-only Plan 2, D-7).
  // 테스트는 가짜 JDBC 접속기를 넣어 실제 DB와 DriverManager에 접속하지 않습니다.
  interface Connector {
    void loadDriver(String driver) throws ClassNotFoundException;
    Connection connect(String url, java.util.Properties props) throws SQLException;
  }

  static final Connector DRIVER_MANAGER = new Connector() {
    public void loadDriver(String driver) throws ClassNotFoundException {
      Class.forName(driver);
    }
    public Connection connect(String url, java.util.Properties props) throws SQLException {
      return DriverManager.getConnection(url, props);
    }
  };

  static Connector connector = DRIVER_MANAGER;

  public CXMDBConn() {}

  //*--------------------------[dbConnect]---------------------------------
  //DB에 접속하는 Method
  //리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  public boolean dbConnect(String driver, String url, String loginID, String password) throws JavaException{
    try{
      _Driver = driver;
      connector.loadDriver(driver);
      java.util.Properties props = new java.util.Properties();
	  props.put("user", loginID);      // 필요하면 설정한다.
	  props.put("password", password);  // 필요하면 설정한다.
	  System.out.println(_Driver + ", " + url + ", " + loginID + ", " + password);
	  _con = connector.connect(url, props);
      _DBName = "use "+_con.getCatalog();
    }catch(SQLException e){
		e.printStackTrace();
      throw new JavaException(e.getMessage());
    }catch(ClassNotFoundException e){
		e.printStackTrace();
      throw new JavaException(e.getMessage());
    }
    DBMSDriverName(driver);
    bb = true;
	return true;
  }

  //*--------------------------[DBMSDriverName]---------------------------------*//
  //접속한 DBMS에 따라 SQL 클래스를 생성시킨다.
  void DBMSDriverName(String driver){
    if(driver.compareTo("oracle.jdbc.driver.OracleDriver") == 0){
      _SQLM = new CXMORASQL();
      _DBName = "";
    }else{
      _SQLM = new CXMMSSQL();
    }
  }

  //*--------------------------[dbDisConnect]---------------------------------*//
  //DB와의 접속을 끊는 Method
  //리턴값으로 성공하면 true, 실패하면 false를 리턴 한다.
  public boolean dbDisConnect() throws JavaException{
    try {
	  if (_con != null) _con.close();
      bb = false;
	}catch(SQLException  e4){
      throw new JavaException(e4.getMessage());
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