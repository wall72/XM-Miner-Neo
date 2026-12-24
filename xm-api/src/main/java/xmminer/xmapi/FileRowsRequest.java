package xmminer.xmapi;

// getRows(file, numberOfRows)의 본문(SPEC-20261224-rest-file-xnode REQ-3, REQ-4, REQ-11). 레거시가 구분자와 열 수를
// info에서 읽으므로 프록시가 기억한 info를 함께 보냅니다(D-1). count는 1~10000입니다(D-10).
public record FileRowsRequest(XNodeFileInfoDto info, FilePathDto file, int count) {
}
