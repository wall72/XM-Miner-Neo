package xmminer.xmapi;

// 속성 창의 저장 하나(SPEC-20261224-rest-mnode-c45 REQ-5, REQ-6). 서버는 모든 파일의 모든 값을 검사한 뒤에 차례로 씁니다.
public record MetaWriteRequest(String projectName, MetaFile[] files) {
}
