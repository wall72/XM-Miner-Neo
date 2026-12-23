package xmminer.xmserver.rest;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

// 테스트 전용 필터(SPEC-20261223-rest-foundation 개정 4판, AC-7). 테스트 클래스패스에서만 컴포넌트 스캔에 잡힙니다.
// LocalAccessFilter 뒤에서 FAIL_PATH 요청에만 예외를 던져, @RestControllerAdvice가 닿지 않는 필터 밖 예외를 만듭니다.
@Component
public class TestFailingFilter extends OncePerRequestFilter implements Ordered {

    static final String FAIL_PATH = "/api/v1/test/filter-fail";

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    static final String SENTINEL_MESSAGE = "XM_SENTINEL_FILTER_EXCEPTION_45";

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (FAIL_PATH.equals(request.getRequestURI())) {
            throw new IllegalStateException(SENTINEL_MESSAGE);
        }
        chain.doFilter(request, response);
    }
}
