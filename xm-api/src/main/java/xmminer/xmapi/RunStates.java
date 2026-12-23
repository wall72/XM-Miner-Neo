package xmminer.xmapi;

// 핸들마다의 실행 상태: IDLE → RUNNING → DONE 또는 FAILED(SPEC-20261223-rest-table-vnode REQ-7, REQ-8).
public final class RunStates {

    public static final String IDLE = "IDLE";
    public static final String RUNNING = "RUNNING";
    public static final String DONE = "DONE";
    public static final String FAILED = "FAILED";

    // FAILED일 때의 result입니다.
    public static final int FAILED_RESULT = -1;

    private RunStates() {
    }
}
