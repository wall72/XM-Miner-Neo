package xmminer.xmserver.rest;

// 허용하지 않는 프로젝트·표 이름(SPEC-20261223-rest-table-vnode REQ-4, D-10). 응답은 400 INVALID_PATH입니다.
// 이름 값은 메시지에 싣지 않습니다.
public final class InvalidNameException extends RuntimeException {

    public InvalidNameException() {
        super("Project or table name is not allowed.");
    }
}
