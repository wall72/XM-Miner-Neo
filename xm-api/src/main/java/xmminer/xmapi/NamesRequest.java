package xmminer.xmapi;

// SetQueryColumns(String[])의 본문(SPEC-20261223-rest-table-vnode REQ-5). null은 null로 보냅니다.
public record NamesRequest(String[] names) {
}
