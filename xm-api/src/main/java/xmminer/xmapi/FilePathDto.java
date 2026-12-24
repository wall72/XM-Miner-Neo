package xmminer.xmapi;

// 레거시 FilePath(루트 이름 DIR<i>, 하위 폴더 조각, 파일 이름)의 JSON 모양(SPEC-20261224-rest-file-xnode REQ-3, D-8).
// null과 null 원소는 그대로입니다.
public record FilePathDto(String[] path, String filename) {
}
