package xmminer.xmserver.rest;

// 세션·핸들 한도 초과(SPEC-20261223-rest-foundation REQ-8, D-5). 응답은 429 LIMIT_EXCEEDED입니다.
public final class LimitExceededException extends RuntimeException {

    public LimitExceededException() {
        super("Session or handle limit reached");
    }
}
