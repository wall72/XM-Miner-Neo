package xmminer.xmapi;

// GetRows(nStart, nRows)의 본문(SPEC-20261223-rest-table-vnode REQ-5).
public record RowsRequest(int start, int count) {
}
