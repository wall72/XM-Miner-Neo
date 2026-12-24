package xmminer.xmapi;

// 메타 파일 하나에 쓸 값들(SPEC-20261224-rest-mnode-c45 REQ-5). 있는 파일의 다른 키는 그대로 남습니다.
public record MetaFile(String metaFile, MetaEntry[] entries) {
}
