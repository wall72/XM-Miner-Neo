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
    // 파일 X노드의 FilePath·업로드 이름 거절(SPEC-20261224-rest-file-xnode REQ-4, REQ-10).
    public static final String INVALID_FILE_PATH = "INVALID_FILE_PATH";
    public static final String RUN_ACTIVE = "RUN_ACTIVE";
    // exclusive 잠금을 제한 시간 안에 잡지 못함(SPEC-20261223-rest-table-vnode REQ-6, D-12).
    public static final String BUSY = "BUSY";
    // 레거시 FaultDataException(SPEC-20261224-rest-file-xnode REQ-5, D-5): 열 수가 정해지기 전 getRows,
    // 미리보기(getLines) 전 다음·이전 줄.
    public static final String COLUMNS_NOT_SET = "COLUMNS_NOT_SET";
    public static final String PREVIEW_NOT_STARTED = "PREVIEW_NOT_STARTED";
    // DB X노드의 접속·조회·저장 실패(SPEC-20261225-rest-db-node REQ-3, D-5). 이 code만 message가 서버가 만든 문구로
    // 바뀝니다.
    public static final String DB_FAILED = "DB_FAILED";
    public static final String INTERNAL = "INTERNAL";
    // 클라이언트 전용: 연결 실패·타임아웃·인터럽트, 해석할 수 없는 응답.
    public static final String UNAVAILABLE = "UNAVAILABLE";
    public static final String UNEXPECTED_RESPONSE = "UNEXPECTED_RESPONSE";

    private ErrorCodes() {
    }
}
