package xmminer.xmapi;

// 메타 파일의 키 하나를 읽는 요청(SPEC-20261224-rest-mnode-neural REQ-3).
public record MetaKeyRequest(String projectName, String metaFile, String key) {
}
