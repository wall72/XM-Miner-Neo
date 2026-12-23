---
id: SPEC-20261223-rest-foundation
title: "REST 기반: xm-api 계약 모듈, Spring Boot 4.2.1 내장 서버 골격, 세션 레지스트리, java.net.http 클라이언트"
status: completed
revision: 4
created: 2026-12-23
approval: {by: user, at: 2026-12-23, basis: "개정 4판: 지금 고침 (Recommended)", digest: "sha256:894367238476778459156b573ef5f44eceb51ad442c2627cba4a543aa540cefa"}
parent: SPEC-20261222-java21-gradle-migration
---

# REST 기반: xm-api 계약 모듈, Spring Boot 4.2.1 내장 서버 골격, 세션 레지스트리, java.net.http 클라이언트

## Intent

상위 SPEC Plan 8(C7)입니다. VisiBroker(CORBA)는 이름과 주석에만 남아 있습니다(`XMCORBATable`, `corbautil/CorbaAgent`, 주석 처리된 `...Helper.bind(XMMiner.m_orb, ...)`; `org.omg`·`visibroker`가 주석이 아닌 줄에 나오는 곳 0개). 실제 호출은 클라이언트 42개 파일에서 서버 객체를 같은 프로세스 안에서 직접 만들고 부르는 약 490곳입니다(예: `XMGraphElement.java:291-292`, `XMXNodeFile.java:96-97`, `XMMNodeC45.java:203-204`). 상위 D-2가 말한 순환(상수 3개, 인터페이스 1개)은 C2에서 이미 풀렸습니다(`XMGEStatus.java:9-11`, `XMProgress.java:11`).

C8~C11이 노드를 하나씩 HTTP로 옮길 수 있도록 노드는 하나도 바꾸지 않고 기반만 만듭니다.

- 의존성 없는 계약 모듈 `xm-api`(record와 상수)
- `xm-server` 안의 Spring Boot 4.2.1 서버 골격: health, 세션·핸들 레지스트리, 오류 매핑, 루프백 바인딩, 실행 토큰·Host·크기·Content-Type 검사
- 클라이언트가 같은 JVM 안에서 띄우는 내장 서버 런처(`XmServer`)
- `java.net.http.HttpClient` 기반 클라이언트(`XmApiClient`)

레거시 서버 객체는 스레드 안전하지 않고 정적 상태를 공유합니다(`CXMDataDBModule.java:25` `_VEC`, `XMBMNodeNeuralNetwork.java:81` `pbValue`, `CXMMetaDataManager.java:15`). 실행은 두 스레드로 돕니다. 한 스레드가 `Run()`을 블로킹 호출하는 동안 다른 스레드가 진행 값을 폴링하고 중지를 부릅니다(`XMGraphElement.java:330-385`). 그래서 레지스트리는 일반 호출을 서버 전체에서 하나씩 실행하되, 진행 조회·중지 경로는 그 잠금을 기다리지 않게 합니다.

## Docs

- `NOTICE`에 Spring Boot·Spring Framework·Tomcat·Jackson 3(Apache-2.0) 고지 절을 넣고, `licenses/APACHE-2.0.txt`(Apache License 2.0 전문)와 `licenses/tomcat-NOTICE.txt`(Tomcat jar 안의 `META-INF/NOTICE`를 바꾸지 않은 사본)를 둡니다(Interview Q3).
- 같은 배포본에 들어오는 Apache-2.0이 아닌 라이브러리도 고지합니다(Interview Q4, D-13): logback 1.6.8(EPL-2.0 / LGPL-2.1-only 이중 라이선스; 개정 2판 질문 때 EPL-1.0으로 잘못 적었고, POM `<licenses>`·MANIFEST `Bundle-License`·태그 `v_1.6.8`의 LICENSE.txt로 바로잡음), slf4j 2.0.20(MIT), jakarta.annotation-api 3.0.0(EPL-2.0 / GPL-2.0 + Classpath Exception). 라이선스 원문은 jar 안의 파일을 바꾸지 않고 꺼내고, jar에 없으면 그 프로젝트의 공식 저장소나 라이선스 공식 원문을 받아 출처를 NOTICE에 적습니다.
- README는 바꾸지 않습니다. 앱을 실행하는 방법이 바뀌지 않습니다(D-7).

## Non-goals

- 노드를 REST로 바꾸는 일(C8~C11)과 비동기 실행(작업 ID·폴링) 형식(C8)
- 클라이언트가 서버 모듈 없이 HTTP로만 통신하는 전환(C12)과 별도 서버 실행 파일, Boot Gradle 플러그인, `bootJar`·`bootRun`(C12)
- `XMMiner.main`에서 서버를 띄우는 연결(C8, D-7)
- 프로젝트 경로·이름 검증(C8·C11), DB 비밀번호 암호화(C13), 역직렬화 허용 목록(C12)
- TLS, 원격 접속, 여러 사용자, Actuator
- 서버를 별도 프로세스로 띄우는 방식(Interview Q1)

## Requirements

- REQ-1: `settings.gradle.kts`는 `xm-api` 모듈을 포함해야 하며, `xm-api`의 런타임 클래스패스는 외부 라이브러리와 다른 모듈을 담지 않아야 한다(shall).
- REQ-2: When 클라이언트가 `XmServer.start(token)`을 부르면, 서버는 같은 JVM 안에서 `127.0.0.1`의 빈 포트에만 바인딩하고, 작업 폴더·`config/`의 설정 파일, 환경 변수, 시스템 속성 같은 외부 설정을 읽지 않으며, JVM의 `java.awt.headless` 값을 바꾸지 않고 `http://127.0.0.1:<port>` 기본 URL을 돌려줘야 한다(shall).
- REQ-3 (REQ-2): IF 서버를 시작하지 못하면, THEN `XmServer.start`는 토큰과 예외 원문 없이 영문 메시지 예외를 던져야 한다(shall).
- REQ-4: When 올바른 실행 토큰으로 `GET /api/v1/health`를 받으면, 서버는 200과 `{"status":"UP","apiVersion":"1"}` JSON을 돌려줘야 한다(shall).
- REQ-5 (REQ-4): IF 어떤 경로·메서드(`/error`, 없는 경로, `TRACE`, `OPTIONS` 포함)의 요청이든 `X-XM-Token`이 없거나 실행 토큰과 다르거나, Host가 없거나 루프백 주소와 서버 포트가 아니거나, 본문이 한도(기본 8 MiB)를 넘거나, 본문 있는 요청의 Content-Type이 `application/json`이 아니면, THEN 서버는 컨트롤러를 실행하거나 본문을 역직렬화하지 않고 401·403·405·413·415 중 해당 상태와 `ErrorResponse`를 돌려줘야 한다(shall).
- REQ-6: 서버는 실행 토큰을 SecureRandom 32바이트 이상으로 받고 상수 시간 비교로 대조해야 하며, 토큰을 파일·명령줄 인자·표준 출력·표준 오류에 쓰지 않아야 한다(shall).
- REQ-7: When `POST /api/v1/sessions`를 받으면, 서버는 SecureRandom 128비트 이상의 세션 ID를 만들어 돌려줘야 한다(shall).
- REQ-8 (REQ-7): IF 알 수 없거나 닫힌 세션 ID로 요청이 오거나 세션(기본 16개)·세션당 핸들(기본 1024개) 한도를 넘으면, THEN 서버는 레거시 객체를 만들거나 부르지 않고 404 또는 429 `ErrorResponse`를 돌려줘야 한다(shall).
- REQ-9: `SessionRegistry`는 `exclusive` 호출을 서버 전체에서 한 번에 하나만 실행하고, `concurrent` 호출은 그 잠금을 기다리지 않고 실행해야 한다(shall).
- REQ-10: When 요청 처리 중 예외가 나면, 서버는 고정된 영문 code와 message만 담은 `ErrorResponse`를 돌려주고 예외 메시지, 스택 트레이스, 요청 값(요청 줄·헤더 포함, Tomcat 수준의 파싱 오류 포함)을 응답과 표준 출력·표준 오류에 쓰지 않아야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-11: When `XmApiClient`가 호출하고 2xx 응답을 받으면, 클라이언트는 설정한 연결·요청 타임아웃 안에서 JSON 본문을 `xm-api` 타입으로 돌려줘야 한다(shall).
- REQ-12 (REQ-11): IF 응답이 2xx가 아니거나 연결 실패·타임아웃·인터럽트가 나면, THEN 클라이언트는 상태 코드와 `ErrorResponse`의 code(연결 문제는 `UNAVAILABLE`)를 담은 `XmApiException`을 던지고 인터럽트 상태를 복원해야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `24546399d7bd86bdb4bae3b60218f9de27e52292`, `<S>`는 저장소 밖 스크래치 폴더(먼저 만들어 둠)입니다. 테스트는 루프백 외의 네트워크를 쓰지 않고, 실제 앱 홈을 쓰지 않습니다. 토큰과 예외 메시지 대신 테스트 전용 센티널 문자열을 씁니다.

- AC-1 (REQ-1): `xm-api`가 독립 모듈이다 · verify: `grep -c 'xm-api' settings.gradle.kts` → `1`; `$G :xm-api:dependencies --configuration runtimeClasspath | grep -cE '^[+\\]---'` → `0`; `$G :xm-api:build` → exit 0
- AC-2 (REQ-2, REQ-3, REQ-6): 내장 서버가 루프백에만 뜬다 · verify: `$G :xm-server:test --tests '*XmServerLaunchTest'` → exit 0(바인딩 주소 `127.0.0.1`, 포트가 0이 아님, 기본 URL 형식, 시작 실패 경로의 영문 예외와 캡처한 stdout·stderr에 토큰 센티널 없음, 31바이트 이하 토큰 거절, 시작 뒤 `java.awt.headless`가 시작 전 값과 같음, 시스템 속성 `server.address=0.0.0.0`·`xm.server.max-body-bytes`·`logging.level.root=TRACE`·`java.util.logging.config.file`(coyote를 ALL로 켜는 파일)·`org.springframework.boot.logging.LoggingSystem=none`와 작업 폴더 `application.properties`·`config/application.properties`(`spring.config.location`에 `file:` 위치가 없음을 고정)를 줘도 바인딩·한도·로그 수준이 바뀌지 않고 토큰 센티널이 출력되지 않음; 수정 전 레드 기록)
- AC-3 (REQ-4, REQ-5, REQ-6): health와 접근 검사 · verify: `$G :xm-server:test --tests '*HealthEndpointTest' --tests '*LocalAccessFilterTest'` → exit 0(200과 JSON, 토큰 없음·틀린 토큰 401, `Host: evil.example`·Host 없음 403, 토큰 없는 `TRACE`·`OPTIONS`·`GET /error`·없는 경로는 401과 `ErrorResponse`, 토큰 있는 `TRACE`는 405 `ErrorResponse`, 거절할 때 컨트롤러 호출 0회, 캡처한 stdout·stderr에 토큰 센티널 없음; 수정 전 레드 기록)
- AC-4 (REQ-5): 크기와 형식 제한 · verify: `$G :xm-server:test --tests '*RequestLimitTest'` → exit 0(8 MiB+1 본문 413, Content-Length 없는 chunked 초과 본문 413, `text/plain`·`application/x-java-serialized-object`·`application/jsonx` 415(아무 형식이나 받는 테스트 전용 엔드포인트로 필터가 거절함을 확인), 거절할 때 역직렬화 0회); `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`
- AC-5 (REQ-7, REQ-8): 세션 · verify: `$G :xm-server:test --tests '*SessionEndpointTest'` → exit 0(ID 22자 이상, ID 1만 개 중복 없음, 알 수 없음·닫힘 404, 한도 초과 429, 거절할 때 공급자 호출 0회; 수정 전 레드 기록)
- AC-6 (REQ-9): 레지스트리 동시성 · verify: `$G :xm-server:test --tests '*SessionRegistryTest'` → exit 0(스레드 8개 × 200회 `exclusive`의 최대 동시 진입 1, `exclusive`가 막혀 있는 동안 `concurrent`가 1초 안에 끝남; 잠금을 없앤 변이가 잡히는지 기록)
- AC-7 (REQ-10): 오류 매핑 · verify: `$G :xm-server:test --tests '*ApiErrorHandlerTest'` → exit 0(센티널 메시지 예외의 응답이 `{"code":"INTERNAL","message":"Internal server error"}`, 응답 본문과 캡처한 stdout·stderr에 센티널과 `at xmminer.` 없음, 원시 소켓으로 보낸 잘못된 요청 줄·제어 문자가 든 토큰 헤더의 센티널이 stdout·stderr에 없음, 필터 밖으로 빠진 예외(테스트 전용 필터)의 센티널 메시지와 `at xmminer.`이 stdout·stderr에 없음, 토큰 있는 `GET /api/v1/../../<센티널>`의 센티널이 stdout·stderr에 없음, Tomcat 수준 400·414·417·501·505가 모두 고정 JSON(`Tomcat`·HTML 없음), `ApiError.forStatus`의 대응 없는 4xx는 `BAD_REQUEST`; 수정 전 레드 기록)
- AC-8 (REQ-11, REQ-12): 클라이언트 · verify: `$G :xm-client:test --tests '*XmApiClientTest'` → exit 0(내장 서버 health 성공, 401은 `XmApiException(401, "UNAUTHORIZED")`, 응답하지 않는 소켓은 요청 타임아웃 2초 설정에서 10초 안에 `UNAVAILABLE`, 닫힌 포트 `UNAVAILABLE`, 인터럽트 뒤 인터럽트 상태 유지; 수정 전 레드 기록)
- AC-9 (REQ-2): 의존성 · verify: `$G :xm-server:dependencies --configuration runtimeClasspath | grep -c 'org.springframework.boot:spring-boot-starter-webmvc'` → `1` 이상, 같은 출력의 `grep -c actuator` → `0`, `grep -c '^junit = "6.1.3"' gradle/libs.versions.toml` → `1`, 같은 출력에 `org.junit` 버전 충돌 표시(`->`로 6.1.3이 아닌 값) 없음
- AC-10 (REQ-1, REQ-2): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core | wc -l` → `0`; `$G :xm-client:installDist` 뒤 `xm-client/build/install/xm-client/lib/xm-server.jar`가 있음(C5 AC-7 유지); `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `grep -cF 'Apache License' NOTICE` → `1` 이상, `licenses/APACHE-2.0.txt` 있음, `licenses/tomcat-NOTICE.txt`가 Tomcat jar 안의 `META-INF/NOTICE`와 `cmp` 0; `grep -ciE 'logback' NOTICE`·`grep -ciE 'slf4j' NOTICE`·`grep -ciE 'jakarta.annotation' NOTICE` → 각각 `1` 이상이고, `installDist`의 `lib/`에 있는 외부 jar마다 NOTICE에 이름이 있음(Apache-2.0이 아닌 jar는 `licenses/`의 원문 파일을 가리킴); `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`; 상위 AC-4 grep → exit 1; `git check-attr text whitespace -- licenses/APACHE-2.0.txt licenses/jakarta.annotation-NOTICE.md`의 값이 모두 `unset`이고, `licenses/`의 모든 파일이 HEAD blob과 작업 파일에서 같은 바이트(`git ls-files licenses | while read f; do git cat-file -p HEAD:$f | cmp -s - $f || echo $f; done | wc -l` → `0`)

C7에는 화면이 바뀌는 곳이 없어서 사용자 화면 확인 AC를 두지 않습니다(D-10).

## Scope

- write: 이 SPEC, 상위 SPEC의 Plan 8·18 줄, `settings.gradle.kts`, `gradle/libs.versions.toml`(spring-boot 버전, BOM, `spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`, `tools.jackson.core:jackson-databind`), `xm-api/build.gradle.kts`(새 파일), `xm-api/src/**`, `xm-server/build.gradle.kts`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/main/resources/application.properties`(새 파일), `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/build.gradle.kts`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/rest/**`, `NOTICE`, `licenses/APACHE-2.0.txt`(새 파일), `licenses/tomcat-NOTICE.txt`(새 파일), Apache-2.0이 아닌 라이브러리의 라이선스 원문 `licenses/*.txt`·`licenses/*.md`(새 파일), `.gitattributes`(`licenses/*` 한 줄, 개정 3판)
- read-only: 루트 `build.gradle.kts`, `xm-core/**`, `rest` 패키지 밖의 `xm-server/src/**`와 `xm-client/src/**`, 골든 파일, `xmfiles/**`, `README.md`
- forbidden: `gradle/wrapper/**`, `.moai/project.yaml`, `.claude/**`
- 테스트와 AC는 실제 앱 홈을 쓰지 않습니다. 보고서·로그·SPEC에 실제 토큰 값을 적지 않습니다.

## Plan

1. 이 SPEC과 상위 Plan 8 보정을 문서 커밋으로 넣습니다.
2. 빌드: 카탈로그에 Boot 4.2.1 BOM과 라이브러리 줄, `settings.gradle.kts`에 `xm-api`, `xm-api/build.gradle.kts`(`java-library`), `xm-server`·`xm-client`의 의존성(`platform(BOM)`, starter, test starter, `xm-api`, 클라이언트 `jackson-databind`)과 `-parameters` 컴파일 인자. 컴파일만 되는 빈 골격을 함께 넣습니다. Maven Central에서 받아야 합니다.
3. AC-2~AC-8의 실패하는 테스트를 커밋하고 레드를 기록합니다(컴파일 오류가 아닌 어서션 실패).
4. `xm-api`: `ApiPaths`, `ApiHeaders`(`X-XM-Token`), `HealthResponse`, `SessionResponse`, `ErrorResponse` record와 상수.
5. `XmServerApplication`, `application.properties`(`server.address=127.0.0.1`, `server.port=0`, `spring.web.error.include-stacktrace=never`, `include-message=never`, 배너 끔), `XmServer.start(token)`·`stop()`.
6. `LocalAccessFilter`: 토큰(상수 시간 비교), Host, 크기, Content-Type 검사.
7. `HealthController`.
8. `SessionRegistry`(공정 `ReentrantLock` 하나, `exclusive`·`concurrent`·`open`·`close`, 한도)와 `SessionController`.
9. `ApiErrorHandler`(`@RestControllerAdvice`)와 기본 오류 응답 정리.
10. `XmApiClient`, `XmApiException`(Jackson 3 `JsonMapper`, 기본 타임아웃 연결 2초·요청 30초).
11. `NOTICE`와 `licenses/`(Tomcat jar의 `META-INF/NOTICE`는 바꾸지 않고 꺼냄).
12. AC-1~AC-10을 실행하고 Result를 적습니다. 남은 일은 상위 Plan 18에 적습니다.
13. (개정 2판) logback·slf4j·jakarta.annotation-api의 고지 절과 라이선스 원문을 넣고, `lib/`의 외부 jar 전부가 NOTICE에 나오는지 확인합니다.
14. (개정 3판, 전체 감사 `35e4542` PASS 뒤 비차단 지적) 실패하는 테스트를 먼저 커밋합니다(AC-2·AC-3·AC-4·AC-7의 새 항목). `XmServer`는 `headless(false)`가 아니라 시작 전 값을 그대로 두고, 외부 설정 출처를 읽지 않으며, Tomcat `coyote` 요청·파싱 로그를 끕니다. `TRACE`·`OPTIONS`·`/error`·없는 경로를 필터와 `ErrorResponse` 형식으로 묶습니다. `.gitattributes`에 `licenses/* -text -whitespace`를 넣습니다.
15. (개정 4판, 증분 감사 `554f0d5` PASS 뒤 비차단 지적) 실패하는 테스트를 먼저 커밋합니다. JUL 로거 `org.apache.coyote`(와 하위)에 레벨 OFF를 직접 주고 핸들러를 정리해 Boot LoggingSystem이 없거나 JVM 로깅 옵션을 줘도 요청 줄·헤더가 나가지 않게 합니다. 필터 밖으로 빠진 예외의 Tomcat `StandardWrapperValve` ERROR 로그(메시지·스택)와 Spring 정적 리소스 처리의 요청 경로 WARN 로그를 끕니다. 501·505·414·417 JSON 밸브, `ApiError.forStatus`의 4xx 대체값, 작업 폴더 `file:` 설정 위치를 고정하는 테스트를 더합니다.

## Risks

- Spring·Tomcat·Jackson이 클라이언트 런타임 클래스패스와 `installDist`에 들어가서 배포본이 커집니다(`xm-client`가 `xm-server`에 의존). C12에서 다시 나눕니다.
- 서버 정적 상태 때문에 잠금을 서버 전체에 하나 둡니다. 여러 세션을 동시에 처리하지 못하지만 같은 PC 단일 사용자 전제(상위 Q11)에서는 받아들일 수 있습니다.
- `concurrent` 경로는 레거시처럼 동기화 없이 진행 값을 읽어 오래된 값을 볼 수 있습니다. 지금 동작과 같습니다.
- Boot Gradle 플러그인을 쓰지 않으므로 `-parameters`를 빠뜨리면 경로 변수 이름 해석이 런타임에 실패합니다. AC-5가 잡습니다.
- 첫 빌드에는 네트워크가 필요합니다. Boot를 올리면 JUnit 버전 정렬(지금 6.1.3 = 6.1.3)이 깨질 수 있어 AC-9가 고정합니다.
- Logback이 클라이언트 클래스패스에 들어옵니다. 기존 `System.out` 출력에는 영향이 없지만 로그 형식이 섞일 수 있습니다.
- 토큰이 있어도 같은 사용자 권한의 로컬 프로세스는 JVM 메모리에서 토큰을 읽을 수 있습니다(상위 D-5와 같은 한계).
- 응답하지 않는 소켓 타임아웃 테스트는 WSL에서 시간이 흔들릴 수 있어 여유(10초)를 둡니다.
- Boot 4.2.1에서 `@LocalServerPort` 등 테스트 API의 패키지는 구현 때 컴파일로 확인합니다(Context7 문서는 4.2 색인이 없어 최신 문서를 봄).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 서버 골격은 새 모듈이 아니라 `xm-server`의 `rest` 패키지에 둔다 | 상위 D-2 | `xm-server-app` 모듈로 옮긴다 |
| D-2 | Boot Gradle 플러그인 없이 `platform(org.springframework.boot:spring-boot-dependencies:4.2.1)`을 쓰고 `-parameters`를 직접 넣는다 | 플러그인은 `jar` 분류자를 `plain`으로 바꿔 `lib/xm-server.jar`(C5 AC-7)가 깨짐; 공식 문서의 Gradle 네이티브 BOM 방식(2026-12-23 확인, Maven Central `<release>4.2.1`) | 플러그인을 넣고 `jar` 분류자를 `""`로 둔다 |
| D-3 | `xm-api`는 의존성 없는 record와 상수만 담는다 | Jackson 3가 record를 애너테이션 없이 다룸, 계약을 Spring과 분리 | Jackson 애너테이션을 넣는다 |
| D-4 | 레지스트리는 서버 전체 잠금 하나(`exclusive`)와 잠금 없는 `concurrent`를 둔다 | 정적 공유 상태와 두 스레드 실행 프로토콜(Intent) | 세션 단위 잠금으로 바꾼다 |
| D-5 | 세션 16개, 세션당 핸들 1024개, 본문 8 MiB로 제한한다 | 자원 고갈 방지 | 설정값을 바꾼다 |
| D-6 | Actuator를 넣지 않고 자체 health만 둔다 | 노출 면 최소화 | 의존성을 넣고 health만 노출한다 |
| D-7 | C7은 `XMMiner.main`에 서버 시작을 연결하지 않는다 | 바꾼 노드가 없어 시작 비용만 생김 | C7에서 시작 시 띄운다 |
| D-8 | 서버는 같은 JVM 안에서 `127.0.0.1`의 빈 포트에 띄운다 | 사용자 답(Interview Q1): 바꾸지 않은 노드와 정적 상태·`minerdir`를 한 벌로 공유 | 자식 프로세스 방식 SPEC을 쓴다 |
| D-9 | 실행마다 무작위 토큰을 만들어 메모리로만 넘기고 `X-XM-Token`으로 받으며, Host와 Content-Type도 검사한다. 상위 D-4(인증 없음)를 이 범위에서 보정한다(루프백 바인딩은 그대로) | 사용자 답(Interview Q2): 같은 PC의 다른 프로그램과 웹 페이지(DNS 리바인딩·단순 요청 CSRF)를 막음 | 토큰 검사를 끈다 |
| D-10 | 화면이 바뀌지 않으므로 사용자 화면 확인 AC를 두지 않는다 | 리더 결정 | 화면 확인 AC를 추가한다 |
| D-11 | Apache-2.0 고지를 이번에 `NOTICE`와 `licenses/`에 넣는다 | 사용자 답(Interview Q3) | C12로 미룬다 |
| D-13 | Apache-2.0이 아닌 배포 라이브러리(logback, slf4j, jakarta.annotation-api)도 C7에서 고지한다 | 사용자 답(Interview Q4) | C12로 미룬다 |
| D-14 | 전체 감사의 비차단 지적(headless, 외부 설정, Tomcat 로그, 필터 밖 경로, 테스트 공백 3개, 라이선스 줄 끝)을 C7에서 고친다 | 사용자 답(Interview Q5) | 후속 작업으로 미룬다 |
| D-15 | 증분 감사의 비차단 지적(JVM 로깅 옵션의 coyote 로그, 필터 밖 예외 로그, 정적 리소스 경로 WARN, 테스트 공백 3개, Plan 번호)을 C7에서 고친다 | 사용자 답(Interview Q6) | 후속 작업으로 미룬다 |
| D-12 | 클라이언트 기본 타임아웃은 연결 2초, 요청 30초로 둔다 | 루프백 전제, 긴 실행은 C8 폴링 | 값을 바꾼다 |

## Interview

- Q1: C7~C11 동안 REST 서버를 어떻게 띄울까? → A: 앱 안에서 함께 (Recommended)
- Q2: 같은 PC의 다른 프로그램이나 웹 페이지가 로컬 서버를 부르지 못하게 할까? → A: 실행마다 무작위 토큰 (Recommended)
- Q3: Spring·Tomcat·Jackson(Apache-2.0) 고지는? → A: 이번에 넣기 (Recommended)
- Q4: 배포본의 logback(EPL-1.0/LGPL-2.1)·slf4j(MIT)·jakarta.annotation-api(EPL-2.0/GPL-2.0+CPE) 고지는? → A: C7에서 함께 고지 (Recommended)
- Q5: 전체 감사의 비차단 지적(headless, 외부 설정, Tomcat 로그, 필터 밖 경로, 테스트 3개, `.gitattributes`)을 머지 전에 고칠까? → A: 모두 지금 (Recommended)
- Q6: 증분 감사의 비차단 지적 7개(JVM 로깅 옵션의 토큰 로그, 필터 밖 예외 로그, 비정상 경로 WARN, 테스트 3개, Plan 번호)를 머지 전에 고칠까? → A: 지금 고침 (Recommended)

## Result

개정 2판까지의 검증 기준(전체 감사는 이 SPEC만 더 바뀐 `35e4542`에서 PASS): 브랜치 `spec/rest-foundation-20261223`, head `21451b40276a776b9d2581b1a37edd2edd985e34`, 기준선 `24546399d7bd86bdb4bae3b60218f9de27e52292`, 2026-12-23 구현 에이전트가 AC-1~AC-10을 SPEC 문구대로 실행했습니다. 커밋: `3d29d9e` 빌드 골격(xm-api 계약 record를 함께 넣음: 테스트가 컴파일되려면 필요), `08edde0` 실패하는 테스트, `4207bb2` XmServer·토큰, `7ee0e83` LocalAccessFilter, `5c2afb9` health, `b654f93` SessionRegistry·세션 엔드포인트, `a0a4332` ApiErrorHandler, `3e6e56e` XmApiClient, `1c5f0ed` Apache-2.0 고지, `27dc763` 415가 필터에서 나오는지 고정(변이 11이 처음에 살아남아 추가), `21451b4` 개정 2판 고지.

- AC-1: met — `settings.gradle.kts`의 `xm-api` 1, `:xm-api` runtimeClasspath 의존성 0줄("No dependencies"), `:xm-api:build` exit 0.
- AC-2: met — `XmServerLaunchTest` 5개 통과(수정 전 레드 3개: 31바이트 토큰 허용, 시작 실패가 `BeanCreationException` 원문, `newToken` 길이).
- AC-3: met — `HealthEndpointTest` 1개·`LocalAccessFilterTest` 4개 통과(수정 전 레드 4개: health 404, 토큰 없음·틀림·Host 불일치가 200).
- AC-4: met — `RequestLimitTest` 8개 통과(수정 전 레드 3개: Content-Length 초과에 응답 없음, chunked 초과 200, 415 code null), 역직렬화 grep rc 1.
- AC-5: met — `SessionEndpointTest` 7개 통과(수정 전 7/7 레드).
- AC-6: met — `SessionRegistryTest` 3개 통과(수정 전 레드: 최대 동시 진입 8), 잠금 제거 변이 잡힘.
- AC-7: met — `ApiErrorHandlerTest` 4개 통과(수정 전 4/4 레드: Boot 기본 `{"timestamp":…}` 본문). `org.springframework.boot.SpringApplication=OFF`, `…diagnostics=OFF`, `…web.server.servlet.context=ERROR` 로그 설정으로 시작 실패 로그의 예외 원문을 막음.
- AC-8: met — `XmApiClientTest` 6개 통과(수정 전 6/6 레드), 응답하지 않는 소켓 2.011초.
- AC-9: met — `spring-boot-starter-webmvc` 2줄, actuator 0, `junit = "6.1.3"` 1, runtimeClasspath에 `org.junit` 0줄, testRuntimeClasspath의 `->`는 모두 6.1.3으로 정렬.
- AC-10: met — `build --rerun-tasks` exit 0(core 1, api 0, server 136, client 118, 실패 0), 골든 diff 0, `lib/xm-server.jar` 있음, 실행 확인 124, `Apache License` 2, `tomcat-NOTICE.txt` `cmp` 0, NOTICE의 logback 9·slf4j 8·jakarta.annotation 5줄, `lib/` 외부 jar 41개 모두 NOTICE에 이름이 있고 가리키는 `licenses/` 파일이 모두 있음(missing 0), 작업 트리 깨끗함, 상위 AC-4 grep rc 1.
- 변이 13개 모두 잡힘(잠금 제거, 토큰·Host 검사 건너뜀, 예외 메시지를 응답에, `0.0.0.0` 바인딩, 시작 실패 원인 유지, 로그 OFF 줄 제거, 31바이트 토큰, Content-Length·chunked 한도 제거, Content-Type 검사 제거, 한도 전에 공급자 호출, 인터럽트 복원 제거).
- 배포본 `lib/`는 jar 5개에서 45개(외부 39개 + `xm-api.jar`)로 늘었습니다. 라이선스 원문: `APACHE-2.0.txt`는 `jackson-databind-3.1.9.jar`의 `META-INF/LICENSE`, `tomcat-NOTICE.txt`는 `tomcat-embed-core-11.0.30.jar`의 `META-INF/NOTICE`, `MIT-slf4j-api.txt`·`MIT-jul-to-slf4j.txt`·`jakarta.annotation-*`는 각 jar 안 파일, `logback-LICENSE.txt`·`EPL-2.0.txt`·`LGPL-2.1.txt`는 공식 원문을 받음(출처 URL은 NOTICE). jakarta의 `LICENSE.md`는 줄 끝 공백 때문에 내용을 바꾸지 않고 `.txt` 이름으로 넣었습니다. slf4j 원문 두 개는 CRLF이고 `core.autocrlf=false`로 바이트 그대로 저장했습니다.
- 참고(AC 아님): 서버를 띄우면 Tomcat 시작 INFO 로그가 stdout에 나옵니다(토큰 없음). 테스트는 `@LocalServerPort`·MockMvc 대신 `XmServer.start`와 원시 소켓으로 실제 서버를 부릅니다. 오류 code에 `LIMIT_EXCEEDED`(429), `BAD_REQUEST`(400), `METHOD_NOT_ALLOWED`(405), 클라이언트 `UNEXPECTED_RESPONSE`를 더했고 세션 생성 201, 삭제 204입니다. 후속 작업 후보: `.gitattributes`에 `licenses/* -text -whitespace`(CRLF·`.md` 원문 보호), Tomcat INFO 로그 정리.

개정 3판(전체 감사 `35e4542` PASS 뒤 비차단 지적, D-14): head `01115bf6c255ce85c275a5c81bc7adde7aeb18d8`. 커밋: `bf970d3` 실패하는 테스트(`xm-api` `ErrorCodes.NOT_ACCEPTABLE` 상수 포함; 5개 클래스 35개 중 12개 어서션 실패), `156f075` XmServer 격리(시스템 속성·환경 변수 출처가 없는 `IsolatedEnvironment`, `spring.config.location=classpath:/application.properties`, headless와 시스템 속성 7개 복원, stop 뒤 JUL 루트 핸들러 복원), `bd493b8` `logging.level.org.apache.coyote=OFF`, `bc1d369` `TomcatHardening`(TRACE를 필터까지 보내 토큰 검사 뒤 405, 요청 대상 `*`는 Host·토큰 검사 뒤 400, HTML 오류 페이지 대신 고정 JSON 밸브)과 `ErrorMvcAutoConfiguration` 제외, `103273a` 406 `NOT_ACCEPTABLE`·Tomcat `InvalidParameterException` 400, `429415b` `.gitattributes`, `4094b8e`·`419e62a` 변이가 살아남은 곳의 테스트 보강, `01115bf` 주석.

- AC-2: met — `XmServerLaunchTest` 11개 통과(수정 전 레드 5개: headless가 `true`가 됨, catalina.*·PID·*_LOG_CHARSET 추가, JUL 핸들러 `[]`, 시스템 속성으로 본문 한도가 바뀜, `systemProperties` 출처 있음). 작업 폴더의 설정 파일과 환경 변수는 프로세스 작업 폴더를 바꿀 수 없어 Environment 출처 이름(`file:`·`systemProperties`·`systemEnvironment` 없음)과 `classpath:/config/` 무시로 확인했습니다.
- AC-3: met — `HealthEndpointTest` 1개·`LocalAccessFilterTest` 8개 통과(수정 전 레드: 토큰 없는 TRACE가 405, TRACE 응답이 Boot JSON, `/error`가 500). Host 없음 403은 수정 전에도 맞았고 변이로 고정했습니다.
- AC-4: met — `RequestLimitTest` 8개 통과(`application/jsonx` 415 추가, 접두어 비교 변이 잡힘), 역직렬화 grep rc 1.
- AC-7: met — `ApiErrorHandlerTest` 8개 통과(수정 전 레드: 토큰 헤더 줄 전체가 Tomcat INFO 로그에, Tomcat 거절이 `text/html`, 406이 400, 잘못된 쿼리 파라미터가 500).
- AC-10: met — `build --rerun-tasks` exit 0(core 1, api 0, server 150, client 118, 실패 0), 골든 diff 0, `lib/xm-server.jar`, 실행 확인 124, NOTICE 검사·외부 jar 41개 missing 0·`tomcat-NOTICE.txt` `cmp` 0, `check-attr` 모두 `unset`, `licenses/` 바이트 비교 0(CRLF 2개 유지), 작업 트리 깨끗함, 상위 AC-4 grep rc 1, `moai trailer-check` ok. verify 명령에 `--offline`을 붙여 실행했습니다(의존성은 캐시에 있음).
- 변이 15개 모두 잡힘(M15 PID 복원 제거는 처음에 살아남아 `419e62a`로 테스트를 고친 뒤 잡힘).
- 남은 전역 부작용: 서버가 떠 있는 동안 JUL 루트에 SLF4J 브리지가 붙음(stop 뒤 복원), 시작하는 동안에만 catalina.*·PID 등이 잠깐 들어갔다가 복원됨. 측정하지 않은 가설: logback `LoggerContext` 설정이 stop 뒤 남는지, JVM 셧다운 훅, `/tmp/tomcat.0.*` 임시 폴더, Environment를 거치지 않는 System 속성 읽기. 토큰 없이 보낸 잘못된 요청(`%2F`, Host 중복 등)은 필터보다 먼저 Tomcat이 400 `ErrorResponse`로 끝냅니다(요청 값·서버 정보 없음).

개정 4판(증분 감사 `554f0d5` PASS 뒤 비차단 지적, D-15): head `2cf408fd50a1456f117ee16b32dfcbb7f3d8544f`. 커밋: `8ab8929` 실패하는 테스트(테스트 전용 `TestFailingFilter`; 26개 중 4개 어서션 실패), `8b91fb2` `spring.web.resources.add-mappings=false`·`PageNotFound=OFF`, `7206c75` JUL 로거 `org.apache.coyote`·`org.apache.tomcat.util.http`·`org.apache.catalina.core.ContainerBase`와 그 하위를 Boot LoggingSystem과 상관없이 OFF·핸들러 분리·`useParentHandlers=false`(stop 때 복원), `d82a1c1` 시작하는 동안 `org.springframework.boot.logging.LoggingSystem` 시스템 속성을 지우고 되돌림, `7b69ccb`·`2cf408f` 변이가 살아남은 곳과 복원의 테스트.

- AC-2: met — `XmServerLaunchTest` 15개 통과(수정 전 레드: JUL 설정으로 Tomcat 로그를 켜면 토큰 출력, `LoggingSystem=none`에서 coyote 로그 수준이 바뀜). `file:` 설정 위치가 없음은 수정 전에도 맞았고 변이로 고정했습니다.
- AC-7: met — `ApiErrorHandlerTest` 12개 통과(수정 전 레드: `../../` 경로가 `ResourceHandlerUtils` WARN에, 필터 밖 예외의 메시지·스택이 `StandardWrapperValve` ERROR에). 400·414·417·501·505 고정 JSON과 4xx 대체값 `BAD_REQUEST`는 수정 전에도 맞았고 변이로 고정했습니다.
- AC-10: met — `build --rerun-tasks` exit 0(core 1, api 0, server 158, client 118, 실패 0), 골든 diff 0, `lib/xm-server.jar`, 실행 확인 124, NOTICE·`cmp`·`check-attr`·`licenses/` 바이트 검사 통과, 작업 트리 깨끗함, 상위 AC-4 grep rc 1, `moai trailer-check` ok.
- 변이 14개 모두 잡힘(M2 핸들러 유지는 처음에 살아남아 `7b69ccb`로 보강).
- JVM 밖 확인(배포본 클래스패스, 센티널 토큰, 루프백): 루트 ConsoleHandler + http11 ALL, http11 로거에 핸들러 직접 부착, 루트 Console+File 핸들러, `-Dorg.springframework.boot.logging.LoggingSystem=none` 네 경우 모두 수정 뒤 토큰·요청 값 0(수정 전 토큰 0·5·5·1).
- 남은 위험: `-Djava.util.logging.config.file`이 첫 요청 때 처음 만들어지는 leaf 로거(예: `org.apache.coyote.http11.Http11InputBuffer`)에 핸들러를 직접 붙이면 토큰이 stderr에 나옵니다(실측 3줄). JVM 옵션을 줄 수 있는 사람만 만들 수 있는 경우라 받아들이고, `XmServer.silenceTomcatLoggers`에 `@cc:careful`로 적었습니다. 증분 감사(`a3c56f9`)가 같은 부류를 하나 더 찾았습니다: 루트 `.level=ALL`에 루트 핸들러가 둘 이상(Console+File)이면 `org.apache.catalina.authenticator.AuthenticatorBase`가 요청 경로를 FINER로 적습니다(요청 값 4줄, 토큰 0줄). 역시 JVM 옵션이 필요해 받아들이고 후속 작업으로 남깁니다. 그 밖에 `ContainerBase` 전체를 꺼서 컨테이너 수준 진단 로그도 나오지 않고, 시작하는 동안 사용자가 고른 `LoggingSystem` 속성을 무시합니다.
