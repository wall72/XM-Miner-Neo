---
id: SPEC-20261223-rest-table-vnode
title: "REST 전환 1: 내장 서버 시작 연결, 핸들·비동기 실행 프로토콜, 표·F표·V노드"
status: completed
revision: 3
created: 2026-12-23
approval: {by: user, at: 2026-12-24, basis: "Interview Q6: 승인 (Recommended)", digest: "sha256:6176b4eff64ae279ea1a2f2f3b061f1d040ee38cdcca5b1f8d88b9c531172df1"}
parent: SPEC-20261222-java21-gradle-migration
---

# REST 전환 1: 내장 서버 시작 연결, 핸들·비동기 실행 프로토콜, 표·F표·V노드

## Intent

상위 SPEC Plan 9(C8~C11 REST 전환)의 첫 단계 C8a입니다. C8은 둘로 나눕니다(Interview Q1). 이 SPEC은 C8a이고, 파일 X노드(`XMBXNodeFile`)는 C8b에서 합니다.

- 앱이 시작할 때 C7 내장 서버를 띄웁니다(C7 D-7의 후속). 지금은 `XmServer.start`를 부르는 곳이 없습니다.
- 핸들 닫기와 비동기 실행 프로토콜을 만들어 C9~C11이 다시 쓰게 합니다. 레거시 실행은 두 스레드로 돕니다. 한 스레드가 `Run()`을 블로킹 호출하는 동안 다른 스레드가 `GetPBValue`·`IsRunning`을 폴링하고 `StopRunning`을 부릅니다(`XMDialogVNode.java:669-765`, `XMCORBAFTable.java:54-105`). C7 클라이언트의 기본 요청 타임아웃은 30초입니다(`XmApiClient.java:26`). 그래서 실행 시작은 202로 바로 답하고 클라이언트가 상태를 폴링합니다(Interview Q2).
- 표(`XMBCORBATable`, 12곳, 메서드 10개), F표(`XMBCORBAFTable`, 12곳, 12개), V노드(`XMBDialogVNode`, 11곳, 11개)의 직접 호출 35곳을 클라이언트 래퍼 3개(`XMCORBATable`, `XMCORBAFTable`, `XMDialogVNode`) 안에서 같은 시그니처의 REST 프록시로 바꿉니다. 이 래퍼를 쓰는 13곳(V노드, 회귀·연관·순차·C4.5 결과 표)이 함께 REST로 넘어갑니다.
- `SaveAllRows`는 지금 클라이언트가 보낸 `projectPath` 아래 `out/`에 씁니다(`XMBCORBATable.java:116-118`). 서버는 그 값을 쓰지 않고 앱 홈의 프로젝트 폴더 `<minerdir>/xmminer/user/<project>/out`에 씁니다(Interview Q3).
- 결과와 쓴 파일은 같은 프로세스 안 경로와 같아야 합니다.

`XMBGraphElement`(호출 10곳)는 서버 쪽의 모든 메서드가 0이나 false를 돌려주는 빈 스텁입니다(`XMBGraphElement.java:5-52`). 실행 진입점은 모두 노드를 부르므로(`XMNode.java:397,998-1002`, `XMMinerFrame.java:1572`) 닿지 않는다고 봅니다(가설). 그래서 옮기지 않고 C12에서 지울 후보로 둡니다(D-3).

## Docs

- README와 NOTICE는 바꾸지 않습니다. 실행 방법과 배포 jar가 바뀌지 않습니다.

## Non-goals

- 파일 X노드(C8b): `FilePath`·DIR0/DIR1 검증, 업로드, `FaultDataException` 대응
- `XMBGraphElement`(D-3), 데이터·모델·DB 노드(C9~C11)
- 서버 모듈 분리와 역직렬화 허용 목록(C12)
- 서버를 띄우지 못했을 때의 같은 프로세스 안 폴백(Interview Q4)
- C7 남은 일(JVM 로깅 옵션의 잔여 출력, 테스트 공백 3개, 서버가 떠 있는 동안의 JUL 브리지): 상위 Plan 18에 그대로 둡니다.
- 프로젝트를 닫을 때 핸들 정리, 프로젝트 파일(.xmg) 위치 정책

## Requirements

- REQ-1: When `XMMiner.main`이 앱 홈 준비를 마치면, 클라이언트는 프레임을 만들기 전에 실행 토큰을 만들어 `XmServer.start`로 내장 서버를 띄우고 세션 하나를 열며, JVM이 끝날 때 서버를 멈춰야 한다(shall).
- REQ-2 (REQ-1): IF 서버를 띄우거나 세션을 열지 못하거나 서버를 띄운 뒤 프레임을 만들기 전에 예외가 나면, THEN 클라이언트는 프레임을 만들지 않고 서버를 멈추며 토큰과 예외 원문 없이 `XM-Miner could not start its local server.`를 표준 오류와(headless가 아니면) 대화상자에 보인 뒤 종료 코드 1로 끝나야 한다(shall).
- REQ-3: When 표·F표·V노드 열기 요청을 받으면, 서버는 프로젝트 이름과 메타 이름을 검증한 뒤 레거시 객체를 만들고 `Initialize`를 exclusive로 불러 핸들 ID와 반환 값을 돌려줘야 한다(shall).
- REQ-4 (REQ-3): IF 이름이 한 경로 조각이 아니거나(빈 값, `.`, `..`, `/`, `\`, `:`, 제어 문자) 실제 경로가 `<minerdir>/xmminer/user` 밖이면, THEN 서버는 레거시 객체를 만들거나 파일을 만들지 않고 400 `INVALID_PATH` `ErrorResponse`를 돌려줘야 한다(shall).
- REQ-5: When 열린 핸들에 대한 메서드 요청을 받으면, 서버는 그 레거시 메서드를 exclusive로 불러 결과를 JSON으로 돌려주고, 핸들 닫기 요청이면 `Finalize`를 부른 뒤 핸들을 지워야 한다(shall).
- REQ-6 (REQ-5): IF 핸들이 없거나 닫혔거나 다른 종류이거나 exclusive 잠금을 D-12의 시간 안에 잡지 못하면, THEN 서버는 그 요청으로 레거시 메서드를 부르지 않고(나중에도) 404 또는 409 `BUSY` `ErrorResponse`를 돌려줘야 한다(shall).
- REQ-7: When 실행 시작 요청을 받으면, 서버는 레거시 `Run`이 끝나기를 기다리지 않고 202를 돌려주고, 서버 작업 스레드가 exclusive 잠금을 잡은 채 `Run`을 실행하며, 실행 상태·진행 값·중지 요청은 `concurrent`로 처리해야 한다(shall).
- REQ-8 (REQ-7): IF 그 핸들에서 실행이 이미 진행 중이거나 레거시 `Run`이 예외를 던지면, THEN 서버는 409 `RUN_ACTIVE`를 돌려주거나 상태를 `FAILED`·결과 -1로 두고, 응답과 표준 출력·표준 오류에 예외 메시지를 쓰지 않아야 한다(shall).
- REQ-9: `XMCORBATable`, `XMCORBAFTable`, `XMDialogVNode`는 `xmminer.xmserver` 클래스를 참조하지 않고 같은 시그니처의 REST 프록시만 불러야 하며, 다른 클라이언트 클래스의 같은 프로세스 안 호출은 바뀌지 않아야 한다(shall).
- REQ-10: While 프록시의 `Run`이 아직 돌아오지 않았으면, 프록시의 `IsRunning`은 true를 돌려줘야 한다(shall).
- REQ-11: 표·F표·V노드의 C3 특성화 시나리오에서 REST 경로의 반환 값과 쓴 파일(`out/server_table<id>.csv`, 고윳값 표)은 같은 프로세스 안 경로와 같아야 한다(shall).
- REQ-12: 서버는 `SaveAllRows`의 출력 폴더를 클라이언트가 보낸 경로가 아니라 `<minerdir>/xmminer/user/<project>/out`으로 정해야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `1b996dfe9ebe9bf38b8c967c3134c8332e536d56`, `<S>`는 저장소 밖 스크래치 폴더(먼저 만들어 둠)입니다. 테스트는 루프백 외의 네트워크를 쓰지 않고 실제 앱 홈을 쓰지 않습니다. 토큰과 예외 메시지 대신 테스트 전용 센티널을 씁니다.

- AC-1 (REQ-1, REQ-2): 앱 시작이 서버를 띄운다 · verify: `$G :xm-client:test --tests '*XmRemoteStartupTest'` → exit 0(시작 뒤 health `UP`과 세션 ID, 시작 실패 주입 때 영문 메시지·종료 코드 1(종료 함수 주입)·프레임 팩토리 호출 0회·stdout·stderr에 토큰 센티널과 원인 센티널 없음, stop 뒤 포트가 닫힘; 수정 전 레드 기록)
- AC-2 (REQ-3, REQ-4, REQ-12): 이름 검증과 저장 위치 · verify: `$G :xm-server:test --tests '*ProjectNamePolicyTest' --tests '*TableEndpointTest'` → exit 0(`..`, `a/b`, `a\b`, 빈 값, NUL, `C:x`, 밖을 가리키는 심볼릭 링크는 400 `INVALID_PATH`·공급자 호출 0회·임시 루트에 새 파일 0개, 클라이언트가 다른 경로를 보내도 `server_table7.csv`가 `<minerdir>/xmminer/user/<prj>/out`에 생김; 수정 전 레드 기록)
- AC-3 (REQ-5, REQ-6): 핸들 · verify: `$G :xm-server:test --tests '*SessionRegistryTest' --tests '*HandleEndpointTest'` → exit 0(닫은 뒤 404, 다른 종류 핸들 404, 거절할 때 레거시 호출 0회, 닫을 때 `Finalize` 1회; 수정 전 레드 기록)
- AC-4 (REQ-7, REQ-8): 비동기 실행 · verify: `$G :xm-server:test --tests '*RunEndpointTest'` → exit 0(테스트 전용으로 막히는 핸들에서 실행 시작이 1초 안에 202, 실행 중 진행·중지·상태가 1초 안에 응답, 두 번째 실행 시작 409 `RUN_ACTIVE`, 예외 센티널이 응답·stdout·stderr에 없고 상태 `FAILED`·결과 -1; exclusive를 concurrent로 바꾼 변이가 잡히는지 기록; 수정 전 레드 기록)
- AC-5 (REQ-9, REQ-10, REQ-11): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteTableEquivalenceTest' --tests '*RemoteRunTest'` → exit 0(C3 시나리오의 반환 값 덤프가 같은 프로세스 안 경로와 같음, `server_table7.csv` `cmp` 0, F표의 정렬한 고윳값과 표 파일 크기가 같음, V노드 `GetResult`가 같음, 원격 상태가 끝난 뒤에도 프록시 `Run`이 돌아오기 전에는 `IsRunning`이 true; 수정 전 레드 기록)
- AC-6 (REQ-9): 래퍼만 바뀐다 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmlib/XMCORBATable.java xm-client/src/main/java/xmminer/xmclient/xmlib/XMCORBAFTable.java xm-client/src/main/java/xmminer/xmclient/xmgraph/XMDialogVNode.java; test $? -eq 1`; `git diff --name-only <base>..HEAD -- xm-client/src/main/java | grep -v -E '/(rest/|XMMiner\.java|xmlib/XMCORBA(F)?Table\.java|xmgraph/XMDialogVNode\.java)' | wc -l` → `0`
- AC-7 (REQ-1, REQ-9, REQ-11): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core xm-server/src/main/java/xmminer/xmserver/xmlib xm-server/src/main/java/xmminer/xmserver/xmgraph | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`(DISPLAY가 있는 환경; 실제 출력을 기록); 상위 AC-4 grep → exit 1; `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-9 (REQ-2, REQ-6, REQ-10): 감사 후속(rev 2) · verify: `$G :xm-client:test --tests '*XmRemoteStartupTest' --tests '*RemoteRunTest'` → exit 0와 `$G :xm-server:test --tests '*RunEndpointTest' --tests '*HandleEndpointTest'` → exit 0(프레임 단계 예외 주입 때 서버 정지·종료 코드 1·포트 닫힘; 실행이 잠금을 잡은 동안 다른 핸들 호출이 D-12 시간 안에 409 `BUSY`이고 실행이 끝난 뒤 그 호출이 서버에서 실행되지 않음; 셧다운이 서버를 먼저 멈춤; 폴링 간격이 백오프하고 0이 아님; F표 닫기 때 `Finalize` 1회; 실행 중 서버가 멈추면 프록시 `IsRunning`이 false가 되고 `Run`이 -1; 수정 전 레드 기록); 배포본을 headless로 잘못된 인자와 함께 띄운 `env -C <S> JAVA_OPTS='-Dminerdir=<S>/h -Djava.awt.headless=true' timeout 10 bin/xm-client notanumber; echo $?` → `1`이고 끝난 뒤 java 리스너 없음(디스플레이가 있으면 REQ-2의 대화상자가 닫힐 때까지 프로세스가 남으므로 headless로 확인)
- AC-8 (REQ-1, REQ-9, REQ-11): 사용자가 화면을 확인한다 · verify: `<S>`와 로그 폴더를 먼저 만든 뒤 `$G :xm-client:run -PminerDir=<S>/h`. 파일 X노드로 `cosmetic.csv`를 추출하고 V노드를 이어, 사용자가 다음 항목의 통과 여부를 알려 주고 그 답을 Result에 기록한다 — (1) V노드의 데이터 표와 스크롤, (2) 통계(진행 창 다음 결과), (3) 통계 계산 중 취소, (4) 빈도 차트(진행 창), (5) 표 메뉴의 서버 저장 뒤 `<S>/h/xmminer/user/<prj>/out/server_table<id>.csv`가 생김, (6) C4.5 또는 연관 규칙 결과 표 한 개, (7) 앱을 닫은 뒤 프로세스가 끝나고 `ss -ltnp`에 남은 리스너 없음.

## Scope

- write: 이 SPEC, 상위 SPEC의 Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/rest/**`, `xm-client/src/main/java/xmminer/xmclient/XMMiner.java`, `xm-client/src/main/java/xmminer/xmclient/xmlib/XMCORBATable.java`, `xm-client/src/main/java/xmminer/xmclient/xmlib/XMCORBAFTable.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/XMDialogVNode.java`, `xm-client/build.gradle.kts`(test 시스템 속성 줄)
- read-only: `xm-core/**`, `xm-server/src/main/java/xmminer/xmserver/xmlib/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/**`, 골든 파일, `xmfiles/**`, 다른 클라이언트 클래스, `xm-server/src/test/java/xmminer/xmserver/{characterization,testsupport,xmgraph}/**`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `.moai/project.yaml`, `.claude/**`, `gradle/libs.versions.toml`(새 의존성 없음)
- 테스트와 AC는 실제 앱 홈을 쓰지 않습니다. 보고서·로그·SPEC에 실제 토큰 값을 적지 않습니다.

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일만 되는 빈 골격: `xm-api` record·상수(`ApiPaths` 경로, `ErrorCodes.INVALID_PATH`·`RUN_ACTIVE`), 서버 컨트롤러와 클라이언트 프록시의 빈 메서드, `xm-client` 테스트 시스템 속성(`xm.samples.dir`, `xm.libmeta.dir`).
3. AC-1~AC-5의 실패하는 테스트를 커밋하고 레드를 기록합니다(컴파일 오류가 아닌 어서션 실패).
4. `SessionRegistry`의 핸들 닫기와 종류 검사, `ApiError`·`ApiErrorHandler`의 `INVALID_PATH` 400·`RUN_ACTIVE` 409.
5. `ProjectNamePolicy`(조각 규칙과 실제 경로 포함 검사).
6. 표 컨트롤러(메서드 10개와 닫기).
7. 실행 슬롯과 작업 스레드, F표·V노드 컨트롤러.
8. `XmApiClient`의 범용 get/post/delete와 호출별 타임아웃, `XmRemote`(토큰, 시작, 세션, 셧다운 훅).
9. 프록시 3개(로컬 Run 진행 플래그 포함)와 래퍼 3개의 필드 타입·`SetCORBA` 줄.
10. `XMMiner.main` 연결과 실패 경로.
11. AC-1~AC-7을 실행하고 변이를 기록합니다(잠금 제거, 검증 건너뛰기, IsRunning 보정 제거, 202 대신 블로킹).
12. 사용자에게 AC-8 체크리스트를 드리고 Result와 상위 Plan 18을 적습니다.

## Risks

- 앱이 떠 있는 동안 JUL 루트에 SLF4J 브리지가 붙고, Tomcat INFO 로그가 stdout에 섞입니다(C7 남은 일).
- 앱 시작이 Boot 기동 시간만큼 느려집니다. 3초 스플래시(`XMMiner.java:31-36`)와 겹칩니다.
- REST 호출만 잠금으로 묶입니다. 아직 바꾸지 않은 노드의 같은 프로세스 안 호출과는 레거시처럼 동시에 돌 수 있습니다.
- `GetAllRows`는 표 전체를 JSON으로 만들어 메모리를 두 배로 씁니다. Jackson 3의 기본 읽기 한도는 구현 때 확인합니다.
- `Finalize`가 빠진 예외 경로의 핸들은 앱 종료까지 남습니다(세션당 1024개 한도에 닿으면 429).
- 진행 폴링이 루프백 HTTP 요청이 됩니다(100 ms~5 s 간격).
- 프록시 실패는 `XmApiException`(RuntimeException)으로 나옵니다. 생성자를 감싼 `catch (Exception)`이 있는 곳(`XMDialogVNode.java:617`)은 기존 메시지를 보여 주지만, 표 스크롤 중 실패(`XMCORBATable.java:131,136`)는 EDT 예외가 됩니다.
- 레거시 `Run`이 예외로 끝나면 `m_bAlive`가 true로 남아 진행 루프가 끝나지 않는 결함이 원래 있습니다. 프록시는 `FAILED`를 보면 `IsRunning`을 false로 돌려줘 그 결함을 덮습니다(D-8, 동작 변화).
- 프로젝트를 기본 위치 밖에 저장한 경우 서버 저장 파일의 위치가 바뀝니다(D-11).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | C8을 C8a(서버 시작·실행 프로토콜·표·F표·V노드)와 C8b(파일 X노드)로 나눈다 | 사용자 답(Interview Q1): 직접 호출 68곳·메서드 60개 | 하나로 합친다 |
| D-2 | 실행 시작은 202로 바로 답하고 클라이언트 프록시가 상태를 폴링해 레거시 블로킹 `Run()`을 흉내 낸다 | 사용자 답(Interview Q2), C7 D-12 | 블로킹 요청과 긴 타임아웃 |
| D-3 | `XMBGraphElement`는 옮기지 않고 C12에서 지울 후보로 상위 Plan 18에 적는다 | 리더 결정: 서버 클래스가 빈 스텁, 닿지 않는다는 가설 | C8b에서 옮긴다 |
| D-4 | 인터페이스 없이 프록시 클래스만 둔다 | 리더 결정: 구현이 하나뿐인 추상화는 쓸 데가 없음 | 인터페이스를 뽑는다 |
| D-5 | 메서드마다 명시한 경로와 POST JSON 본문을 쓰고 리플렉션 디스패치는 쓰지 않는다 | 리더 결정: 이름에 따옴표·한글이 들어감, 노출 면 최소화 | 범용 디스패치 |
| D-6 | 긴 호출(`GetAllRows`, `SaveAllRows`, `Initialize`)의 요청 타임아웃은 10분, 나머지는 30초 | 리더 결정 | 값을 바꾼다 |
| D-7 | 앱 실행마다 세션 1개, 핸들은 `Initialize`에서 열고 `Finalize`에서 닫는다 | 리더 결정: 레거시 객체 수명과 같음 | 프로젝트 단위 세션 |
| D-8 | 프록시가 `FAILED`를 보면 `IsRunning`을 false로 돌려준다 | 리더 결정: 레거시 진행 루프가 끝나지 않는 결함을 피함 | 레거시 동작대로 둔다 |
| D-9 | 서버를 띄우지 못하면 영문 오류 창을 보이고 앱을 끝내며 같은 프로세스 안 폴백은 두지 않는다 | 사용자 답(Interview Q4) | 폴백을 둔다 |
| D-10 | 이름 검증은 실제 경로 포함 검사까지 한다(심볼릭 링크로 빠져나가면 거절) | 리더 결정 | 조각 규칙만 쓴다 |
| D-11 | 서버 저장 위치는 클라이언트 경로를 쓰지 않고 앱 홈의 `<minerdir>/xmminer/user/<project>/out`이다 | 사용자 답(Interview Q3) | 클라이언트 경로를 검증해 따른다 |
| D-12 | exclusive 잠금은 2초까지만 기다리고, 못 잡으면 409 `BUSY`(`Server is busy.`)로 답한다 | 사용자 답(Interview Q5), 감사 N2: 실행 중 진행 창을 X로 닫으면 EDT가 30초 멈춤 | 시간 제한 없이 기다린다 |
| D-13 | 셧다운은 서버를 먼저 멈추고 그다음 클라이언트를 닫는다 | 사용자 답(Interview Q5), 감사 N3 | 클라이언트를 먼저 닫는다 |
| D-14 | 실행 상태 폴링은 50 ms에서 시작해 500 ms까지 늘리고, 서버에 닿지 않으면 프록시 `Run`이 -1을 돌려주며 `IsRunning`이 false가 된다 | 사용자 답(Interview Q5), 감사 N4·N5 | 50 ms 고정 |

## Interview

- Q1: C8(표·파일·그래프, 직접 호출 68곳·메서드 60개)을 어떻게 나눌까? → A: 둘로 나눔 (Recommended)
- Q2: 오래 걸리는 계산(통계, 빈도표)은 REST에서 어떻게 돌릴까? → A: 시작만 받고 진행 폴링 (Recommended)
- Q3: "서버에 저장"한 표 파일은 어디에 둘까? → A: 앱 홈 프로젝트 폴더 (Recommended)
- Q4: 앱을 켤 때 내부 서버를 띄우지 못하면? → A: 오류 창 띄우고 종료 (Recommended)
- Q5: C8a 감사(PASS, 비차단 8건) 후속으로 무엇을 할까? → A: N1~N5 지금 고침 (Recommended) — 시작 뒤 예외 때 앱 종료, 잠금 대기 시간 제한, 셧다운 순서, 폴링 백오프와 F표 Finalize 테스트, 실행 중 서버가 멈출 때 진행 창 닫힘; N6~N8은 기록만
- Q6: AC-9 배포본 확인이 REQ-2의 대화상자와 충돌(디스플레이가 있으면 124) — 문구를 headless 실행으로 고치고 rev 3로 다시 승인할까? → A: 승인 (Recommended)

## Result

검증 기준: 브랜치 `spec/rest-table-vnode-20261223`, head `6daa8f8`, 기준선 `1b996dfe9ebe9bf38b8c967c3134c8332e536d56`, 2026-12-23 구현 에이전트가 AC-1~AC-7을 SPEC 문구대로 실행했습니다(`gradlew -p <repo> --offline`). 커밋: `b775866` 골격, `d144fe8` 실패하는 테스트, `e63c8f4` 핸들 종류 검사·닫기와 `INVALID_PATH`·`RUN_ACTIVE`, `498e536` `ProjectNamePolicy`, `c269829` 표 컨트롤러, `85a1854` 실행 슬롯·F표·V노드 컨트롤러, `9a8cc09` 테스트 보정(심볼릭 링크 이름을 프로젝트 자리에서만 거절), `905395d` `XmApiClient` 범용 호출·타임아웃과 `XmRemote`, `ee91a09` 프록시 3개, `efdd709` 래퍼 3개, `756b694` `XMMiner.main` 연결, `6daa8f8` 살아남은 변이를 잡는 테스트.

- AC-1: met — `XmRemoteStartupTest` 3개 통과(수정 전 3/3 레드: 연결 없음, 종료 코드 없음).
- AC-2: met — `ProjectNamePolicyTest` 6개·`TableEndpointTest` 3개 통과(수정 전 9개 중 7개 레드; 허용 방향 2개는 수정 전에도 통과).
- AC-3: met — `SessionRegistryTest` 7개·`HandleEndpointTest` 3개 통과(수정 전 10개 중 7개 레드).
- AC-4: met — `RunEndpointTest` 7개 통과(수정 전 6/6 레드), exclusive→concurrent 변이 잡힘.
- AC-5: met — `RemoteTableEquivalenceTest` 5개·`RemoteRunTest` 3개 통과(수정 전 8/8 어서션 레드). 표 C3 시나리오 덤프 같음, `server_table7.csv` 바이트 같음, F표 정렬 고윳값과 고윳값 표 파일 8개 크기 같음, V노드 `GetResult` 같음, 원격 실행이 끝난 뒤에도 프록시 `Run`이 돌아오기 전에는 `IsRunning` true.
- AC-6: met — 래퍼 3개의 `xmminer.xmserver` grep rc 1, 그 밖의 클라이언트 main 변경 0.
- AC-7: met — `build --rerun-tasks` exit 0(core 1, api 0, server 181, client 129, 실패 0), 골든·`xmfiles`·`xm-core`·서버 `xmlib`·`xmgraph` diff 0, 역직렬화 grep rc 1, 실행 확인 124(stdout에 Tomcat INFO 7줄·종료 2줄, 토큰 없음, 끝난 뒤 리스너 없음), 상위 AC-4 grep rc 1, 작업 트리 깨끗함, `moai trailer-check` ok.
- AC-8: met — 사용자 화면 확인 두 차례(2026-12-24). 1차(rev 3 코드): (1) 데이터 표·스크롤, (2) 통계, (4) 빈도 차트, (5) 서버 저장(`…/user/<prj>/out/server_table<id>.csv`), (7) 앱 종료 뒤 프로세스 끝남, (8) 시작 실패 대화상자 모두 Pass. 오른쪽 클릭 메뉴가 Linux에서 뜨지 않는 레거시 결함(`XMMinerFrame.java:2196`) 때문에 결과 메뉴를 못 열어 (6)을 확인하지 못했고, `SPEC-20261224-linux-popup-menu`(머지 `417449f`)로 고친 뒤 2차 확인에서 (6) C4.5 결과 표(Result Learn·Test, REST 경로) Pass. (3) 통계 취소: 진행 창이 열리지만 WSLg에서 창이 잘려 Stop 버튼이 보이지 않아 화면으로는 누르지 못함 — REST 중지 경로는 `RunEndpointTest`(실행 중 중지가 1초 안에 응답)와 `RemoteRunTest`로 고정되어 있어 사용자 답("머지·닫고 UI SPEC 따로 (Recommended)")에 따라 met로 기록하고, 창 크기는 별도 UI SPEC으로 넘김. REST를 거치지 않는 레거시 결함(진행 창 잘림, C4.5 Show Tree 창이 뜨지 않음, 연관 규칙은 TID를 정수로 추출해야 규칙이 나옴)도 그 UI SPEC과 상위 Plan 18에 기록.
- AC-9: met — 테스트 4개 클래스 exit 0, headless 배포본 `notanumber` → 1·리스너 없음(디스플레이가 있으면 대화상자를 닫을 때까지 프로세스가 남음).
- rev 2·3(감사 후속, Interview Q5·Q6): `3580f5c` 골격, `7019480` 실패하는 테스트(레드 6개), `090314a` 잠금 2초·409 `BUSY`, `575484c` 프레임 단계 예외 때 서버 정지·종료 코드 1, `bc0f272` 서버 먼저 멈춤, `90ca5f5` 폴링 백오프 50→500 ms, `b5d3742` UNAVAILABLE·인터럽트 때 Run -1·IsRunning false, `6c513e3` 지킴 테스트, `dd37f9f` AC-9 headless 정정. 전체 `build --rerun-tasks` exit 0(core 1, server 184, client 135, 실패 0). 감사: 전체 `dfa7b35` PASS(비차단 8건, N1~N5 수정), 델타 `dfa7b35..dd37f9f` PASS(비차단 6건: 살아남은 변이 6개, stop 예외 때 실패 경로 빠짐, 다른 실행이 잠금을 잡은 동안 BUSY가 사용자에게 안 보이고 핸들이 샘, `run-status` 타임아웃 때 서버가 살아 있어도 Run을 포기, 시계에 기대는 테스트) — 상위 Plan 18에 기록.
- 변이 17개 모두 잡힘(M16 F표 `InitializeRunning` 초기화 제거는 처음에 살아남아 `6daa8f8`로 보강).
- 설계 메모: 메서드 호출은 모두 POST(열기 201, 반환값 없음 204, 실행 시작 202), `IsRunning`은 `run-status`로 합침. REQ-10과 D-8이 겹치면 프록시 `Run`이 돌아오기 전에는 FAILED라도 true, 돌아온 뒤에는 false. `FinalizeRunning`은 concurrent(`XMCORBARun.Run`이 실행 중에 부르므로 exclusive면 EDT가 막힘). `InitializeRunning`은 RUNNING이 아닌 슬롯을 IDLE로 되돌림. 이름 정책은 프로젝트 폴더와 `meta/<이름>.meta`만 실제 경로로 검사합니다(프로젝트 안 data·index·out 링크는 보지 않음, `@cc:careful`).
- Jackson 3 `StreamReadConstraints` 기본값: 깊이 500, 문서 길이 제한 없음, 문자열 100,000,000. 가장 큰 C3 샘플(`adult.csv` 91,784바이트)보다 훨씬 큽니다.
- 남은 위험: 30초 타임아웃 호출(표 스크롤)이 긴 통계 실행 뒤에 줄을 서면 `XmApiException`이 날 수 있음, `XMCORBATable:30`의 레거시 println이 클라이언트 projectPath를 찍음, 시작 실패 대화상자 경로는 headless 테스트라 확인하지 못함.
