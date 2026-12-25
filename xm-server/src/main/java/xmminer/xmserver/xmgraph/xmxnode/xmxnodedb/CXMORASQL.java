package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.*;
import java.lang.*;
import java.util.Vector;

public class CXMORASQL extends CXMSQLManager{

  // 테이블·제약 이름과 행 번호는 SQL에 잇지 않고 ? 자리로 두어 바인딩합니다(SPEC-20261223-oracle19c-only REQ-6).
  // 제약 이름을 받던 getFKColumn·getFKRKColumn은 호출하던 다른 DBMS 경로와 함께 없앴습니다.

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

  //*--------------------------[getPKColumns]---------------------------------*//
  public String getPKColumns(){
    query = "SELECT COLUMN_NAME FROM USER_CONS_COLUMNS A, USER_CONSTRAINTS B " +
    "WHERE A.TABLE_NAME = ? AND B.CONSTRAINT_TYPE ='P' AND A.CONSTRAINT_NAME = B.CONSTRAINT_NAME";
    return query;
  }

  //*--------------------------[getForeignKeyColumns]---------------------------------*//
  // 조인에 쓰는 FK를 제약 이름별로, 열은 제약의 순서대로 읽습니다(SPEC-20261225-db-server-sql REQ-5).
  String getForeignKeyColumns() {
    return "SELECT C.CONSTRAINT_NAME, A.TABLE_NAME, A.COLUMN_NAME, B.TABLE_NAME, B.COLUMN_NAME "+
    "FROM USER_CONSTRAINTS C, USER_CONS_COLUMNS A, USER_CONS_COLUMNS B "+
    "WHERE C.CONSTRAINT_TYPE = 'R' AND A.TABLE_NAME = ? "+
    "AND A.CONSTRAINT_NAME = C.CONSTRAINT_NAME "+
    // 제약 이름은 스키마 안에서만 고유합니다. 다른 스키마를 가리키는 FK가 같은 이름의 제약에 붙지 않게 합니다.
    "AND B.OWNER = C.R_OWNER "+
    "AND B.CONSTRAINT_NAME = C.R_CONSTRAINT_NAME "+
    "AND A.POSITION = B.POSITION "+
    "ORDER BY C.CONSTRAINT_NAME, A.POSITION";
  }

  //*--------------------------[getPagedSql]---------------------------------*//
  // names는 sql의 결과 열 이름이고 호출하는 쪽이 만들거나 대조합니다. 시작·끝 행 번호는 ? 두 자리로 바인딩합니다.
  String getPagedSql(String[] names, String sql){
    String listcol = "";
    for(int i = 0; i < names.length ; i++){
      listcol = listcol + "list." + names[i] + ",";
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

}