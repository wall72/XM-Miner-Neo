package xmminer.xmapi;

// getLines(file, numOfLines)의 본문(SPEC-20261224-rest-file-xnode REQ-3, REQ-4). count는 1~10000입니다(D-10).
public record FileLinesRequest(FilePathDto file, int count) {
}
