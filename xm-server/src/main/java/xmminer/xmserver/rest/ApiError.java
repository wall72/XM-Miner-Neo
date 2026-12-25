package xmminer.xmserver.rest;

import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.ErrorResponse;

// HTTP 상태와 고정 영문 code·message(SPEC-20261223-rest-foundation REQ-5, REQ-8, REQ-10).
// 예외 메시지나 요청 값은 여기에 넣지 않습니다.
enum ApiError {
    BAD_REQUEST(400, ErrorCodes.BAD_REQUEST, "Bad request"),
    UNAUTHORIZED(401, ErrorCodes.UNAUTHORIZED, "Missing or invalid token"),
    FORBIDDEN_HOST(403, ErrorCodes.FORBIDDEN_HOST, "Host not allowed"),
    NOT_FOUND(404, ErrorCodes.NOT_FOUND, "Not found"),
    METHOD_NOT_ALLOWED(405, ErrorCodes.METHOD_NOT_ALLOWED, "Method not allowed"),
    NOT_ACCEPTABLE(406, ErrorCodes.NOT_ACCEPTABLE, "Response must be accepted as application/json"),
    PAYLOAD_TOO_LARGE(413, ErrorCodes.PAYLOAD_TOO_LARGE, "Request body too large"),
    UNSUPPORTED_MEDIA_TYPE(415, ErrorCodes.UNSUPPORTED_MEDIA_TYPE, "Content-Type must be application/json"),
    LIMIT_EXCEEDED(429, ErrorCodes.LIMIT_EXCEEDED, "Session or handle limit reached"),
    // SPEC-20261223-rest-table-vnode REQ-4, REQ-8. forStatus는 앞의 항목을 먼저 고르므로 400은 BAD_REQUEST입니다.
    INVALID_PATH(400, ErrorCodes.INVALID_PATH, "Project or table name is not allowed."),
    // SPEC-20261224-rest-file-xnode REQ-4, REQ-10. BAD_REQUEST 뒤라 forStatus(400)는 그대로 BAD_REQUEST입니다.
    INVALID_FILE_PATH(400, ErrorCodes.INVALID_FILE_PATH, "File path is not allowed."),
    RUN_ACTIVE(409, ErrorCodes.RUN_ACTIVE, "A run is already active for this handle."),
    // SPEC-20261223-rest-table-vnode REQ-6, D-12. RUN_ACTIVE 뒤에 두어 forStatus(409)는 그대로 RUN_ACTIVE입니다.
    BUSY(409, ErrorCodes.BUSY, "Server is busy."),
    // SPEC-20261224-rest-file-xnode REQ-5, D-5: 레거시 FaultDataException. 예외 메시지 대신 고정 영문 문구이고,
    // 레거시 생성자 모양은 클라이언트 프록시가 되살립니다. 422는 forStatus가 BAD_REQUEST로 고정하므로 409를 씁니다.
    COLUMNS_NOT_SET(409, ErrorCodes.COLUMNS_NOT_SET, "Columns are not set."),
    PREVIEW_NOT_STARTED(409, ErrorCodes.PREVIEW_NOT_STARTED, "Preview has not started."),
    // SPEC-20261225-rest-db-node D-5. message는 DbFailedException의 서버 문구로 바꿉니다. 409의 뒤 항목이라
    // forStatus(409)는 그대로 RUN_ACTIVE입니다.
    DB_FAILED(409, ErrorCodes.DB_FAILED, "Database request failed."),
    INTERNAL(500, ErrorCodes.INTERNAL, "Internal server error");

    final int status;
    final ErrorResponse body;

    ApiError(int status, String code, String message) {
        this.status = status;
        this.body = new ErrorResponse(code, message);
    }

    // 상태가 같은 항목, 없으면 4xx는 BAD_REQUEST, 그 밖은 INTERNAL입니다.
    static ApiError forStatus(int status) {
        for (ApiError candidate : values()) {
            if (candidate.status == status) {
                return candidate;
            }
        }
        return status >= 400 && status < 500 ? BAD_REQUEST : INTERNAL;
    }
}
