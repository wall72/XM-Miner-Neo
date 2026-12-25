package xmminer.xmapi;

// DB 추출 실행 요청(SPEC-20261225-rest-db-node REQ-10). index는 출력 데이터 노드 번호(arc&lt;index&gt;)입니다.
public record DbRunRequest(String projectName, int index) {
}
