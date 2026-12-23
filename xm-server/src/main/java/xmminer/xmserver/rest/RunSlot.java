package xmminer.xmserver.rest;

import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;

// 핸들 하나의 실행 상태: IDLE → RUNNING → DONE(결과) 또는 FAILED(-1)(SPEC-20261223-rest-table-vnode REQ-7, REQ-8).
// 이 객체의 잠금만 쓰므로 실행이 exclusive 잠금을 잡고 있어도 상태 조회는 기다리지 않습니다.
final class RunSlot {

    private String state = RunStates.IDLE;
    private int result;

    // RUNNING이면 RunActiveException(409)입니다. DONE·FAILED 뒤에는 다시 시작할 수 있습니다.
    synchronized void begin() {
        if (RunStates.RUNNING.equals(state)) {
            throw new RunActiveException();
        }
        state = RunStates.RUNNING;
        result = 0;
    }

    synchronized void finish(int r) {
        result = r;
        state = RunStates.DONE;
    }

    synchronized void fail() {
        result = RunStates.FAILED_RESULT;
        state = RunStates.FAILED;
    }

    // InitializeRunning 때 RUNNING이 아니면 IDLE로 되돌립니다. 지난 실행의 FAILED가 새 실행의 진행 창을 닫지 않게 합니다.
    synchronized void reset() {
        if (!RunStates.RUNNING.equals(state)) {
            state = RunStates.IDLE;
            result = 0;
        }
    }

    // running은 레거시 IsRunning()의 값입니다.
    synchronized RunStatus status(boolean running) {
        return new RunStatus(state, result, running);
    }
}
