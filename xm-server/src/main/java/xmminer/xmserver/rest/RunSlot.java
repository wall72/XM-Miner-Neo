package xmminer.xmserver.rest;

import xmminer.xmapi.RunStates;

// 핸들 하나의 실행 상태: IDLE → RUNNING → DONE(결과) 또는 FAILED(-1)(SPEC-20261223-rest-table-vnode REQ-7, REQ-8).
// 이 객체의 잠금만 쓰므로 실행이 exclusive 잠금을 잡고 있어도 상태 조회는 기다리지 않습니다.
final class RunSlot {

    private String state = RunStates.IDLE;
    private int result;

    // RUNNING이면 RunActiveException입니다.
    synchronized void begin() {
    }

    synchronized void finish(int r) {
    }

    synchronized void fail() {
    }

    // InitializeRunning 때 RUNNING이 아니면 IDLE로 되돌립니다.
    synchronized void reset() {
    }

    synchronized String state() {
        return state;
    }

    synchronized int result() {
        return result;
    }
}
