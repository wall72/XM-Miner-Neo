package xmminer.xmapi;

// getDirectoryInfo()의 응답(SPEC-20261224-rest-file-xnode REQ-11). null과 null 원소는 그대로입니다.
public record DirectoryListValue(DirectoryEntryDto[] value) {
}
