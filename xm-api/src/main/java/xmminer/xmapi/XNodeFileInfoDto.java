package xmminer.xmapi;

// 레거시 XMXNodeFileInfo의 JSON 모양(SPEC-20261224-rest-file-xnode REQ-11, D-1, D-8). 필드 이름은 레거시와 같습니다.
public record XNodeFileInfoDto(FilePathDto srcdata, int columnNameLinePointer, int ignoreLinePointer,
        FilePathDto hdrdata, String delimiter, String datePattern, int numberOfColumns, ColumnInfoDto[] columnInfo,
        EnumerationDto[] enumList, String nullvalue) {
}
