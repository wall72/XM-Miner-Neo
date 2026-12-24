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
    RUN_ACTIVE(409, ErrorCodes.RUN_ACTIVE, "A run is already active for this handle."),
    // SPEC-20261223-rest-table-vnode REQ-6, D-12. RUN_ACTIVE 뒤에 두어 forStatus(409)는 그대로 RUN_ACTIVE입니다.
    BUSY(409, ErrorCodes.BUSY, "Server is busy."),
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
