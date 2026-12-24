package xmminer.xmapi;

// 메타 파일 전체를 읽는 요청(SPEC-20261224-rest-mnode-c45 REQ-3).
public record MetaFileRequest(String projectName, String metaFile) {
}
