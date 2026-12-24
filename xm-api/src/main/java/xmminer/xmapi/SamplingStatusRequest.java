package xmminer.xmapi;

// 샘플링 노드 setFileStatus의 본문(SPEC-20261224-rest-dnode-split REQ-3, REQ-7).
public record SamplingStatusRequest(String projectName, String previousArc, String nextArc, String job) {
}
