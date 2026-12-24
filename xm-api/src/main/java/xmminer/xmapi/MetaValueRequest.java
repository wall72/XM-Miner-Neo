package xmminer.xmapi;

// 메타 파일에 키의 값 하나를 쓰는 요청(SPEC-20261224-rest-mnode-neural REQ-3, REQ-5, REQ-6).
public record MetaValueRequest(String projectName, String metaFile, String key, String value) {
}
