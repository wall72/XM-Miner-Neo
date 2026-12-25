package xmminer.xmapi;

// 선택한 열·테이블로 만드는 SQL의 요청(SPEC-20261225-rest-db-node REQ-2). rowSet은 미리보기의 시작 행이고
// SQL 보기에서는 쓰지 않습니다.
public record DbQueryRequest(String[] columns, String[] tables, int rowSet) {
}
