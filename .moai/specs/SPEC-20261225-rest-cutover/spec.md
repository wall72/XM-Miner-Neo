---
id: SPEC-20261225-rest-cutover
title: "C12a: 클라이언트의 서버 모듈 컴파일 의존 제거"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:6713bcce0a731c6ed6fdba11fca0c79389d644eac920626fbcca2e43e4d02f83"}
parent: SPEC-20261222-java21-gradle-migration
---

# C12a: 클라이언트의 서버 모듈 컴파일 의존 제거

## Intent

상위 Plan 10(C12)의 첫 단계입니다. 클라이언트 코드는 서버 모듈 없이 컴파일하고, 서버 기능은 HTTP로만 씁니다. 앱 하나로 배포·실행하는 방식은 그대로입니다.

- 클라이언트 main이 아직 서버 클래스 10개를 씁니다(내장 서버 시작, 파일 X노드 타입, 빈 스텁 `XMBGraphElement`).
- 프로젝트 열기가 실패해도 `m_graph.m_file`이 그 파일로 바뀌어, Save가 열지 못한 파일을 이전 그래프로 덮어씁니다(`XMMinerFrame.java:1267`).

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일은 상위 Plan 18에 적습니다.

## Non-goals

- 별도 서버 프로세스, `bootJar`·`bootRun`, 배포 분리: 상위 문서와 C7이 C12로 적은 항목이며 사용자 답으로 하지 않습니다.
- 역직렬화 허용 목록과 임시 파일·서버 역직렬화 지점(C12b)
- 패키지·CORBA 이름 정리, 핸들 정리, `XMBGraphElement` 밖의 죽은 코드 삭제, DB 암호화(C13)

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: `xm-client`의 `compileClasspath`는 `xm-server`를 담지 않아야 한다(shall).
- REQ-2: 클라이언트와 서버가 함께 쓰는 타입(파일 X노드 타입 6개, `SourceCharset`, `FileNodeDtos`)은 `xm-core`에 있어야 한다(shall).
- REQ-3: When 앱이 시작하면, 클라이언트는 `ServiceLoader`로 찾은 로컬 서버를 같은 JVM에서 띄운 뒤에 프레임을 만들어야 한다(shall).
- REQ-4 (REQ-3): IF 로컬 서버 구현을 찾지 못하거나, 로드하지 못하거나, 시작하지 못하면, THEN 클라이언트는 토큰과 원인 없이 `XM-Miner could not start its local server.`를 알리고 프레임 없이 종료 코드 1로 끝나야 한다(shall).
- REQ-5: When `:xm-client:installDist`를 실행하면, 배포본은 `bin/xm-client` 하나로 서버까지 뜨는 앱을 담아야 한다(shall). · failure: none — 빌드 실패는 Gradle이 알리고 서버 누락은 REQ-4
- REQ-6: `XMGraphElement`는 서버 객체 없이 동작해야 한다(shall).
- REQ-7: When 변경 전 판이 저장한 프로젝트를 열면, 클라이언트는 같은 노드와 연결을 복원해야 한다(shall).
- REQ-8 (REQ-7): IF 프로젝트 파일 읽기가 실패하면, THEN 클라이언트는 안내를 띄우고 현재 그래프와 그 저장 경로를 바꾸지 않아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `112c609`입니다. 테스트는 실제 앱 홈을 쓰지 않습니다. 새 테스트는 수정 전 결과를 기록합니다.

- AC-1 (REQ-1): 컴파일 의존 · verify: `$G :xm-client:dependencies --configuration compileClasspath | grep -cE 'project :?xm-server'` → `0`, `runtimeClasspath`는 1 이상
- AC-2 (REQ-2): 타입 위치 · verify: `ls xm-core/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile` 에 6개 타입과 `FileNodeDtos.java`, `xmfileio/SourceCharset.java`; `$G :xm-core:build :xm-server:test` → exit 0
- AC-3 (REQ-3): 시작·종료·REST 동등성 · verify: `$G :xm-client:test --tests '*XmRemoteStartupTest' --tests '*XmApiClientTest' --tests '*EquivalenceTest'` → exit 0
- AC-4 (REQ-4): 서버 구현 없음·로드 실패 · verify: `$G :xm-client:test --tests '*XmRemoteStartupTest'` → exit 0(레드 기록)
- AC-5 (REQ-5): 배포본 · verify: `$G :xm-client:installDist` 뒤 `ls xm-client/build/install/xm-client/lib | grep -c '^xm-server.jar$'` → `1`; 저장소 밖 `<S>`에서 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`
- AC-6 (REQ-6): 스텁 제거 · verify: `git grep -n -a XMBGraphElement -- '*.java'; test $? -eq 1` → exit 0
- AC-7 (REQ-7, REQ-8): 저장본 열기 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest' --tests '*OpenProjectFailureTest'` → exit 0(base 판 저장본이 같은 노드·연결로 열림; 깨진 파일 뒤 그래프와 저장 경로 불변, 파일 바이트 불변)
- AC-8 (REQ-1, REQ-2): 전체 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles gradle | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-9 (REQ-3, REQ-7, REQ-8): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<scratch>` 에서 앱 시작, 저장해 둔 프로젝트 열기, 깨진 파일 열기 뒤 Save, 파일 X노드 Edit·미리보기, 노드 Run

## Scope

- write: 이 SPEC, 상위 SPEC Plan 10·18 줄, `xm-client/build.gradle.kts`, `xm-core/build.gradle.kts`, `xm-api/build.gradle.kts`, `xm-api/src/main/java/xmminer/xmapi/LocalServer.java`, `xm-core/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile/**`(옮기는 파일), `xm-server/src/main/java/xmminer/xmserver/{rest/{XmLocalServer,FileNodeController,FileNodeDtos}.java,xmgraph/XMBGraphElement.java,xmgraph/xmxnode/xmxnodefile/**}`(옮기거나 지우는 파일), `xm-server/src/main/resources/META-INF/services/xmminer.xmapi.LocalServer`, `xm-client/src/main/java/xmminer/xmclient/{XMMinerFrame.java,rest/{XmRemote,RemoteXNodeFile}.java,xmgraph/XMGraphElement.java}`, `xm-client/src/test/**`, `xm-server/src/test/java/xmminer/xmserver/rest/{FileNodeEndpointTest,FileNodeRunEndpointTest}.java`
- read-only: `xm-server/src/test/resources/golden/**`, `xmfiles/**`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 10 보정을 문서 커밋으로 넣습니다.
2. 저장 호환 고정: base 판이 저장한 `.xmg` 픽스처와 여는 테스트를 먼저 커밋한 뒤, `XMGraphElement`에 지금 계산값의 `serialVersionUID`를 명시합니다(클라이언트에 선언이 없어, 필드나 메서드를 지우면 값이 바뀝니다).
3. 열기 실패 보존(REQ-8): 실패하는 테스트, 그다음 수정.
4. 시작 실패 테스트(REQ-4).
5. 타입 7개와 `FileNodeDtos`를 `xm-core`로 옮깁니다(패키지 이름 유지, `xm-core`는 `xm-api`에 의존).
6. `xm-api`의 `LocalServer` 인터페이스와 `xm-server`의 `ServiceLoader` 제공자(REQ-3).
7. `XMBGraphElement`와 스텁 호출 제거(REQ-6).
8. 의존 전환: `runtimeOnly`와 `testImplementation`(REQ-1).
9. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- `serialVersionUID`를 틀리면 지금 저장본이 열리지 않습니다.
- `xm-core`와 `xm-server`가 같은 패키지를 나눠 갖습니다(JPMS를 도입하면 걸림).
- `runtimeOnly` 뒤의 누락은 컴파일이 아니라 실행 때 드러납니다.
- 테스트 classpath에는 서버가 있어, 경계는 main 컴파일만 강제합니다.
- 배포본 크기는 줄지 않습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 코드 의존만 끊고 배포·실행 방식은 유지한다. 배포 분리와 `bootJar`는 하지 않는다 | 사용자 답(Interview Q1) | 실행 모듈 분리 |
| D-2 | 지금 판 저장본은 계속 열린다 | 사용자 답(Interview Q2) | 형식 교체 |
| D-3 | 열기 실패 때의 덮어쓰기를 여기서 먼저 고친다 | 사용자 답(Interview Q3) | C12b로 옮김 |
| D-4 | 인터페이스는 `xm-api`, `FileNodeDtos`는 `xm-core`, 옮기는 타입의 패키지 유지, 지우는 죽은 코드는 `XMBGraphElement`뿐 | 리더 결정 | 항목별로 바꿈 |
| D-5 | 핸들 정리와 계산 노드 `Edit` 결함은 C12에 넣지 않고 상위 Plan 18의 후속으로 둔다 | 리더 결정 | C12b에 포함 |

## Interview

- Q1: "서버 모듈 없이"를 어디까지 할까? → A: 코드 의존만 끊기 (Recommended)
- Q2: 지금 판 저장본이 계속 열려야 할까? → A: 계속 열림 (Recommended)
- Q3: 열기 실패 뒤 덮어쓰기는 언제 고칠까? → A: C12a에서 먼저 (Recommended)

## Result

- 구현 head `50d93da`(base `112c609`). 커밋: 호환 픽스처 9be958c, `serialVersionUID` d860cd0, 열기 실패 레드 0454efd·수정 a7f9e52, 시작 실패 레드 4a61f06, 타입 이동 12331e0, ServiceLoader 4ca9097, 스텁 제거 9a5bbe8, 의존 전환 4b585d5, `XMMinerFrame` 버전 고정 50d93da.
- 레드 증거: 0454efd 6개 중 4개, 4a61f06 10개 중 4개 실패(감사 재현). 변이 4개 모두 검사가 잡음.
- 검사: 50d93da에서 감사의 `build --rerun-tasks` exit 0(테스트 800개, 실패·건너뜀 0), golden·xmfiles·gradle diff 0, `moai trailer-check` ok, 배포본 `timeout 15` → 124. 직렬화 가능 클래스 137개의 UID·필드가 변경 전과 같음.
- AC-1의 verify 명령은 Gradle 9.9.4의 따옴표 출력(`project ':xm-server'`)을 못 잡아 항상 0입니다. `project '?:?xm-server'?` 패턴으로 compileClasspath 0, runtimeClasspath 1을 확인했습니다.
- SPEC과 다른 점: `FileNodeDtos`는 AC-2의 위치를 따라 패키지가 `xmxnodefile`로 바뀜(직렬화 대상 아님). `XMMinerFrame`에도 `serialVersionUID`를 명시. 저장 확장자는 `.xmg`가 아니라 `.xmf`. 기본 `XMGraphElement.Run`은 0을 돌려줌(노드는 `XMNode.Run`을 씀).
- 감사: 89e2261..50d93da 차단 없음, 비차단 N1~N5(상위 Plan 18).
- AC-9 화면 확인: 안내한 1~7에 대한 사용자 답 "1~7번까지 all pass".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
