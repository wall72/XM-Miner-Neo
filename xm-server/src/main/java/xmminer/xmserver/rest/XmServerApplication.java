package xmminer.xmserver.rest;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration;

// 내장 REST 서버의 Spring Boot 설정 루트(SPEC-20261223-rest-foundation REQ-2, D-1).
// 이 패키지(xmminer.xmserver.rest)만 컴포넌트 스캔합니다. 시작은 XmServer.start로만 합니다.
// Boot 기본 /error 컨트롤러는 요청 경로를 싣고 직접 부르면 999를 돌려주므로 뺍니다. Tomcat 수준 오류는
// TomcatHardening의 JSON 오류 밸브가, 없는 /error는 ApiErrorHandler가 ErrorResponse로 씁니다(개정 3판, REQ-10).
@SpringBootApplication(proxyBeanMethods = false, exclude = ErrorMvcAutoConfiguration.class)
public class XmServerApplication {
}
