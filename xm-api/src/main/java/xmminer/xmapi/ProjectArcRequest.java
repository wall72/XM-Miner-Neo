package xmminer.xmapi;

// 실행할 프로젝트와 다음 arc(SPEC-20261224-rest-mnode-neural REQ-3, REQ-7).
public record ProjectArcRequest(String projectName, String nextArc) {
}
