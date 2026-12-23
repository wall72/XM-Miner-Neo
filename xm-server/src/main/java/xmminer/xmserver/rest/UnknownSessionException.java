package xmminer.xmserver.rest;

// 알 수 없거나 닫힌 세션·핸들 ID(SPEC-20261223-rest-foundation REQ-8). 응답은 404 NOT_FOUND입니다.
public final class UnknownSessionException extends RuntimeException {

    public UnknownSessionException() {
        super("Unknown session or handle");
    }
}
