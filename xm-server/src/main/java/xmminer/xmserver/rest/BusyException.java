package xmminer.xmserver.rest;

// 요청 스레드가 exclusive 잠금을 SessionRegistry.LOCK_WAIT 안에 잡지 못했습니다(SPEC-20261223-rest-table-vnode
// REQ-6, D-12). 응답은 409 BUSY이고, 그 요청의 레거시 메서드는 나중에도 부르지 않습니다.
public final class BusyException extends RuntimeException {

    public BusyException() {
        super("Server is busy.");
    }
}
