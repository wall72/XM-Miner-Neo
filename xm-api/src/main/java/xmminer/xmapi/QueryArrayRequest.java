package xmminer.xmapi;

// 질의 노드 setQueryArray의 본문(SPEC-20261224-rest-dnode-query REQ-5, REQ-6). null 원소는 그대로 보냅니다.
public record QueryArrayRequest(String[] parse, int[] index, String[] opt, String[] ser) {
}
