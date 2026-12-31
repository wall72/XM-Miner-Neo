package xmminer.xmserver.rest;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// 처리 중 예외를 고정 영문 ErrorResponse로 바꿉니다(SPEC-20261223-rest-foundation REQ-8, REQ-10). DB_FAILED의
// message만은 DbFailedException의 문구(요청의 언어)입니다(SPEC-20261231-ui-language-server REQ-2).
// 예외 메시지·스택 트레이스·요청 값은 응답에도 로그에도 쓰지 않습니다. 모든 예외를 여기서 처리하므로
// Spring 기본 해석기와 Tomcat 오류 페이지·로그까지 가지 않습니다.
@RestControllerAdvice
public class ApiErrorHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<xmminer.xmapi.ErrorResponse> handle(Exception e) {
        ApiError error = classify(e);
        xmminer.xmapi.ErrorResponse body = e instanceof DbFailedException
                ? new xmminer.xmapi.ErrorResponse(error.body.code(), e.getMessage()) : error.body;
        return ResponseEntity.status(error.status).contentType(MediaType.APPLICATION_JSON).body(body);
    }

    private static ApiError classify(Exception e) {
        if (e instanceof UnknownSessionException) {
            return ApiError.NOT_FOUND;
        }
        if (e instanceof LimitExceededException) {
            return ApiError.LIMIT_EXCEEDED;
        }
        if (e instanceof InvalidNameException) {
            return ApiError.INVALID_PATH;
        }
        // SPEC-20261224-rest-file-xnode REQ-4, REQ-5, REQ-10.
        if (e instanceof InvalidFilePathException) {
            return ApiError.INVALID_FILE_PATH;
        }
        if (e instanceof FileNodeFaultException f) {
            return f.error;
        }
        if (e instanceof RunActiveException) {
            return ApiError.RUN_ACTIVE;
        }
        if (e instanceof BusyException) {
            return ApiError.BUSY;
        }
        // SPEC-20261225-rest-db-node REQ-3.
        if (e instanceof DbFailedException) {
            return ApiError.DB_FAILED;
        }
        // Tomcat 11은 잘못 인코딩된 쿼리·폼 파라미터를 InvalidParameterException으로 던집니다(개정 3판).
        if (e instanceof HttpMessageNotReadableException || e instanceof TypeMismatchException
                || e instanceof InvalidParameterException) {
            return ApiError.BAD_REQUEST;
        }
        if (e instanceof ErrorResponse spring) {
            // Spring MVC 표준 예외(경로 없음, 메서드 불일치 등)는 상태만 따릅니다.
            return ApiError.forStatus(spring.getStatusCode().value());
        }
        return ApiError.INTERNAL;
    }
}
