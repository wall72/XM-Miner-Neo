package xmminer.xmapi;

// String[][]을 돌려주는 레거시 메서드의 응답(SPEC-20261223-rest-table-vnode REQ-5). null과 null 원소는 그대로입니다.
public record StringTableValue(String[][] value) {
}
