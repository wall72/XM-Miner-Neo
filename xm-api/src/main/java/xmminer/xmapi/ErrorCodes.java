package xmminer.xmapi;

// ErrorResponse의 고정 영문 code(SPEC-20261223-rest-foundation REQ-5, REQ-8, REQ-10, REQ-12).
public final class ErrorCodes {

    public static final String BAD_REQUEST = "BAD_REQUEST";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String FORBIDDEN_HOST = "FORBIDDEN_HOST";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED";
    public static final String NOT_ACCEPTABLE = "NOT_ACCEPTABLE";
    public static final String PAYLOAD_TOO_LARGE = "PAYLOAD_TOO_LARGE";
    public static final String UNSUPPORTED_MEDIA_TYPE = "UNSUPPORTED_MEDIA_TYPE";
    public static final String LIMIT_EXCEEDED = "LIMIT_EXCEEDED";
    // 프로젝트·표 이름 거절(SPEC-20261223-rest-table-vnode REQ-4)과 실행 중복(REQ-8).
    public static final String INVALID_PATH = "INVALID_PATH";
    public static final String RUN_ACTIVE = "RUN_ACTIVE";
    // exclusive 잠금을 제한 시간 안에 잡지 못함(SPEC-20261223-rest-table-vnode REQ-6, D-12).
    public static final String BUSY = "BUSY";
    public static final String INTERNAL = "INTERNAL";
    // 클라이언트 전용: 연결 실패·타임아웃·인터럽트, 해석할 수 없는 응답.
    public static final String UNAVAILABLE = "UNAVAILABLE";
    public static final String UNEXPECTED_RESPONSE = "UNEXPECTED_RESPONSE";

    private ErrorCodes() {
    }
}
