package xmminer.xmapi;

// F표·V노드 열기 본문: Initialize(projectName, metaFilename)의 인자(SPEC-20261223-rest-table-vnode REQ-3).
public record NodeOpenRequest(String projectName, String metaFilename) {
}
