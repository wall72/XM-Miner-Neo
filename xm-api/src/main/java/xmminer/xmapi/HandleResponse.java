package xmminer.xmapi;

// 핸들 열기 응답: 핸들 ID와 레거시 Initialize의 반환 값(SPEC-20261223-rest-table-vnode REQ-3).
public record HandleResponse(String handle, int result) {
}
