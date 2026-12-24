package xmminer.xmapi;

// 질의 노드 setReadStatus의 본문(SPEC-20261224-rest-dnode-query REQ-5, REQ-6).
public record ReadStatusRequest(int status, int queryOption) {
}
