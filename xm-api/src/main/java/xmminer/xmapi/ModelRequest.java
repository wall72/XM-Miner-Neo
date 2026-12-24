package xmminer.xmapi;

// C4.5 모델의 프로젝트와 모델 이름(SPEC-20261224-rest-mnode-c45 REQ-3). 상태·트리·실행 요청이 씁니다.
public record ModelRequest(String projectName, String modelName) {
}
