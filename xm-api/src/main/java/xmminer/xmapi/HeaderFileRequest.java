package xmminer.xmapi;

// parcingHeaderFile(hdr)의 본문(SPEC-20261224-rest-file-xnode REQ-3, REQ-11): 프록시가 기억한 info와 헤더 파일.
public record HeaderFileRequest(XNodeFileInfoDto info, FilePathDto header) {
}
