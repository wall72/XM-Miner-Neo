package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.*;
import java.lang.*;
import java.util.Vector;

public class CXMORASQL extends CXMSQLManager{

  // 테이블·제약 이름과 행 번호는 SQL에 잇지 않고 ? 자리로 두어 바인딩합니다(SPEC-20261223-oracle19c-only REQ-6).
  // 제약 이름을 받던 getFKColumn·getFKRKColumn은 호출하던 MS-SQL 경로와 함께 없앴습니다.

  //*--------------------------[getTableSQL]---------------------------------*//
  //전체 테이블 리스트를 가지고 오는 SQL문 생성
  // 사용자 소유 테이블과 뷰만 읽습니다(REQ-6). 열 이름은 예전 tab 뷰와 같은 TNAME입니다.
  public String getTableSQL(){
    query = "SELECT TABLE_NAME TNAME FROM USER_TABLES UNION SELECT VIEW_NAME FROM USER_VIEWS ORDER BY 1";
    return query;
  }

  //*--------------------------[getFKTable]---------------------------------*//
  //Forign Key로 연결되어 있는 테이블 리스트를 가지고 오는 SQL 문
  public String  getFKTable() {
    query = "SELECT B.TABLE_NAME||'.'||B.COLUMN_NAME||'='||A.TABLE_NAME||'.'||A.COLUMN_NAME "+
    "FROM USER_CONS_COLUMNS A, USER_CONS_COLUMNS B, USER_CONSTRAINTS C "+
    " WHERE A.TABLE_NAME = ? " +
   	" AND A.CONSTRAINT_NAME = C.CONSTRAINT_NAME "+
    " AND B.CONSTRAINT_NAME = C.R_CONSTRAINT_NAME "+
    " AND A.POSITION = B.POSITION ";
    return query;
  }

  //*--------------------------[getName]---------------------------------*//
  public String  getName() {
    return "TNAME";
  }

  //*--------------------------[getCharSet]---------------------------------*//
  public String getCharSet(){
    query = "select value$ from sys.props$ where name = 'NLS_CHARACTERSET'";
    return query;
  }

  //*--------------------------[getPKColumns]---------------------------------*//
  public String getPKColumns(){
    query = "SELECT COLUMN_NAME FROM USER_CONS_COLUMNS A, USER_CONSTRAINTS B " +
    "WHERE A.TABLE_NAME = ? AND B.CONSTRAINT_TYPE ='P' AND A.CONSTRAINT_NAME = B.CONSTRAINT_NAME";
    return query;
  }

  //*--------------------------[getExeSql]---------------------------------*//
  // 열 이름은 호출하는 쪽이 목록과 대조합니다(REQ-7). 시작·끝 행 번호는 ? 두 자리로 바인딩합니다.
  public String getExeSql(String[] col_list, String[] tab_list, String sql){
    CXMConvertType ct = new CXMConvertType();
    String listcol = "";
    for(int i = 0; i < col_list.length ; i++){
      String col = col_list[i];
      col = "list."+ct.strCut(col) + ",";
      listcol = listcol + col;
    }
    listcol = listcol.substring(0,listcol.length() - 1);
    String query = "select " + listcol + " from( select list.num, "+ listcol +
                   " from( select rownum num, "+listcol +" from( "+ sql +") list ) list ) list"+
                   " where num > ? and num < ?" ;
    return query;
  }

  //*--------------------------[getColumnName]---------------------------------*//
  public String getColumnName(String tableName){
    String query = "select * from "+tableName+ " where rownum = 1";
    return query;
  }

  //*--------------------------[getColumnName]---------------------------------*//
  public String getSqlQuery(String query){
    query = query + " where rownum < 101 ";
    return query;
  }

  //*--------------------------[getRowCount]---------------------------------*//
  public String getRowCount(String query){
    query = "select * from "+query+ " where rownum < 41";
    return query;
  }

}