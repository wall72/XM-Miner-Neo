package xmminer.xmapi;

// String을 돌려주는 레거시 메서드의 응답(SPEC-20261223-rest-table-vnode REQ-5). null은 null입니다.
public record StringValue(String value) {
}
