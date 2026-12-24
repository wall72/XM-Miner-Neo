package xmminer.xmapi;

// 레거시 DirectoryType(서버 폴더 트리의 한 항목)의 JSON 모양(SPEC-20261224-rest-file-xnode REQ-11, D-8).
public record DirectoryEntryDto(String nodeName, String nodeType, String nodeSize, String nodeDate,
        String[] childnodeNames) {
}
