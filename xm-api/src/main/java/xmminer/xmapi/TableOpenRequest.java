package xmminer.xmapi;

// 표 열기 본문: XMBCORBATable.Initialize의 인자(SPEC-20261223-rest-table-vnode REQ-3).
// projectPath는 레거시 시그니처대로 보내지만 서버는 쓰지 않고 앱 홈 경로를 씁니다(REQ-12, D-11).
public record TableOpenRequest(String projectPath, String projectName, String metaFilename, int id) {
}
