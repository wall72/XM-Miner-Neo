package xmminer.xmapi;

// 계산 노드 setCalOptionList의 본문(SPEC-20261224-rest-dnode-query REQ-5, REQ-6).
public record CalOptionRequest(String column, int[] option) {
}
