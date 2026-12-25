package xmminer.xmapi;

// DB X노드 테이블 전체 보기의 한 페이지 요청(SPEC-20261225-rest-db-node REQ-2).
public record DbTableViewRequest(String table, int rowSet) {
}
