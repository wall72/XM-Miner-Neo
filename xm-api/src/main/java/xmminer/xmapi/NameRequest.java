package xmminer.xmapi;

// 문자열 인자 하나(프로필 이름, 열 이름)를 받는 메서드의 본문(SPEC-20261223-rest-table-vnode REQ-5).
public record NameRequest(String name) {
}
