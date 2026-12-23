package xmminer.xmclient.rest;

// REST 호출 실패: HTTP 상태(연결 문제는 0)와 ErrorResponse의 고정 code(SPEC-20261223-rest-foundation REQ-12).
public final class XmApiException extends RuntimeException {

    private final int status;
    private final String code;

    public XmApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }
}
