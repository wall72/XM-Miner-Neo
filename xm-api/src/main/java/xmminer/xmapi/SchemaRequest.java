package xmminer.xmapi;

// 저장한 매개변수 메타로 결과 arc의 스키마를 쓰는 요청(SPEC-20261224-rest-mnode-neural REQ-3).
public record SchemaRequest(String projectName, String parameterFile) {
}
