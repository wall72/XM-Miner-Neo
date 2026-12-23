package xmminer.xmapi;

// 실행 상태(SPEC-20261223-rest-table-vnode REQ-7, REQ-8, D-2).
// state는 RunStates의 값, result는 DONE일 때 레거시 Run의 반환 값이고 FAILED이면 -1입니다.
// running은 레거시 IsRunning()의 값입니다.
public record RunStatus(String state, int result, boolean running) {
}
