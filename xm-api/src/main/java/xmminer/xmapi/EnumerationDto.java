package xmminer.xmapi;

// 레거시 EnumerationType의 JSON 모양(SPEC-20261224-rest-file-xnode REQ-11, D-8).
public record EnumerationDto(String key, String[] values) {
}
