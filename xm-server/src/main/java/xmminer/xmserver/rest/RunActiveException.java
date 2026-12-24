package xmminer.xmserver.rest;

// 같은 핸들에서 실행이 이미 진행 중입니다(SPEC-20261223-rest-table-vnode REQ-8). 응답은 409 RUN_ACTIVE입니다.
public final class RunActiveException extends RuntimeException {

    public RunActiveException() {
        super("A run is already active for this handle.");
    }
}
