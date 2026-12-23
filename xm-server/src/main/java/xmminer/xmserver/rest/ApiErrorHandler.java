package xmminer.xmserver.rest;

import org.springframework.beans.TypeMismatchException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// 처리 중 예외를 고정 영문 ErrorResponse로 바꿉니다(SPEC-20261223-rest-foundation REQ-8, REQ-10).
// 예외 메시지·스택 트레이스·요청 값은 응답에도 로그에도 쓰지 않습니다. 모든 예외를 여기서 처리하므로
// Spring 기본 해석기와 Tomcat 오류 페이지·로그까지 가지 않습니다.
@RestControllerAdvice
public class ApiErrorHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<xmminer.xmapi.ErrorResponse> handle(Exception e) {
        ApiError error = classify(e);
        return ResponseEntity.status(error.status).contentType(MediaType.APPLICATION_JSON).body(error.body);
    }

    private static ApiError classify(Exception e) {
        if (e instanceof UnknownSessionException) {
            return ApiError.NOT_FOUND;
        }
        if (e instanceof LimitExceededException) {
            return ApiError.LIMIT_EXCEEDED;
        }
        if (e instanceof HttpMessageNotReadableException || e instanceof TypeMismatchException) {
            return ApiError.BAD_REQUEST;
        }
        if (e instanceof ErrorResponse spring) {
            // Spring MVC 표준 예외(경로 없음, 메서드 불일치 등)는 상태만 따릅니다.
            int status = spring.getStatusCode().value();
            for (ApiError candidate : ApiError.values()) {
                if (candidate.status == status) {
                    return candidate;
                }
            }
            if (status >= 400 && status < 500) {
                return ApiError.BAD_REQUEST;
            }
        }
        return ApiError.INTERNAL;
    }
}
