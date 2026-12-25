package xmminer.xmapi;

// 저장된 DB 추출 설정(SPEC-20261225-rest-db-node REQ-8, REQ-9). 저장한 것이 없으면 빈 배열입니다.
public record DbSettings(String[] columns, String[] types, String[] tables) {
}
