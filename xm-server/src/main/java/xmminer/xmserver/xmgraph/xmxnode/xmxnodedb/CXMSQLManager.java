package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.*;
import java.lang.*;
import java.util.Vector;

// 데이터 사전 질의는 값 자리를 ?로 두고 호출하는 쪽이 PreparedStatement로 바인딩합니다(SPEC-20261223-oracle19c-only REQ-6).
public class CXMSQLManager {
  Vector _V = new  Vector();
  String query = "";

  public String getTableSQL(){return null;}
  public String getFKTable() {return null;}    // ? 1개: 테이블 이름
  public String getName() {return null;}
  public Vector getFKColumn(String tableName, String conName) {return _V ;}
  public Vector getFKRKColumn(String tableName, String conName) {return _V ;}
  public String getCharSet(){return null;}
  public String getPKColumns(){return null;}    // ? 1개: 테이블 이름
  public String getExeSql(String[] col_list, String[] tab_list, String sql){return null;}    // ? 2개: 시작·끝 행 번호
  public String getColumnName(String tableName){return null;}
  public String getSqlQuery(String query){return null;}
  public String getRowCount(String query){return null;}
}