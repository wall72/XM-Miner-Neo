package xmminer.xmapi;

// 열 선택·질의 노드 setFileStatus의 본문(SPEC-20261224-rest-dnode-query REQ-3).
public record NextArcStatusRequest(String projectName, String previousArc, String nextArc) {
}
