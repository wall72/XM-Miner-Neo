package xmminer.xmapi;

// 저장된 접속 정보 가운데 화면에 보일 것(SPEC-20261225-rest-db-node REQ-7). 비밀번호는 없습니다.
// 저장된 값이 없으면 둘 다 null입니다.
public record DbLoginInfo(String url, String loginId) {
}
