package xmminer.xmapi;

// 계산 노드 setFileStatus의 본문(SPEC-20261224-rest-dnode-query REQ-3).
public record CalculateStatusRequest(String projectName, String previousArc) {
}
