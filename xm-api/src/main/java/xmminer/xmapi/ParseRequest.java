package xmminer.xmapi;

// parcing(delimiter, cnamePointer, ignoreLinePointer)의 본문(SPEC-20261224-rest-file-xnode REQ-3, REQ-11).
// 레거시가 info의 srcdata를 읽으므로 프록시가 기억한 info를 함께 보냅니다(D-1).
public record ParseRequest(XNodeFileInfoDto info, String delimiter, int columnNameLine, int ignoreLine) {
}
