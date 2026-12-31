package xmminer.xmclient.rest;

// REST 호출 실패: HTTP 상태(연결 문제는 0)와 ErrorResponse의 고정 code(SPEC-20261223-rest-foundation REQ-12).
// @cc:careful getMessage와 toString은 콘솔용, getLocalizedMessage는 창에 보이는 문구입니다. 창에는
// getLocalizedMessage를 쓰세요(SPEC-20261231-ui-language-server REQ-6, REQ-7).
public final class XmApiException extends RuntimeException {

    private final int status;
    private final String code;
    private final String screenMessage;

    public XmApiException(int status, String code, String message) {
        this(status, code, message, message);
    }

    XmApiException(int status, String code, String message, String screenMessage) {
        super(message);
        this.status = status;
        this.code = code;
        this.screenMessage = screenMessage;
    }

    @Override
    public String getLocalizedMessage() {
        return screenMessage;
    }

    // Throwable.toString은 getLocalizedMessage를 쓰므로 printStackTrace가 콘솔에 화면 문구를 찍지 않게 합니다.
    @Override
    public String toString() {
        return getClass().getName() + (getMessage() == null ? "" : ": " + getMessage());
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }
}
