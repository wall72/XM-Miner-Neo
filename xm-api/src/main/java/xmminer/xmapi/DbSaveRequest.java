package xmminer.xmapi;

// DB 추출 설정 저장 요청(SPEC-20261225-rest-db-node REQ-8). index는 출력 데이터 노드 번호, treeRow는 창의 트리 선택
// 줄입니다. columns가 비면 설정을 비웁니다.
public record DbSaveRequest(String projectName, String[] columns, String[] types, String[] tables, int index,
        int treeRow) {
}
