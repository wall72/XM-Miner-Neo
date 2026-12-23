package xmminer.xmserver.rest;

import org.springframework.boot.autoconfigure.SpringBootApplication;

// 내장 REST 서버의 Spring Boot 설정 루트(SPEC-20261223-rest-foundation REQ-2, D-1).
// 이 패키지(xmminer.xmserver.rest)만 컴포넌트 스캔합니다. 시작은 XmServer.start로만 합니다.
@SpringBootApplication(proxyBeanMethods = false)
public class XmServerApplication {
}
