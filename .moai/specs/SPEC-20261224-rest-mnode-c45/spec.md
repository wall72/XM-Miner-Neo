---
id: SPEC-20261224-rest-mnode-c45
title: "C10b REST 전환 6: C4.5 모델 노드"
status: completed
revision: 1
created: 2026-12-24
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:5187b4e855e1904ca3f7bd1c78514c51a2a6a297b25fbe9a4e8ef16d080c9530"}
parent: SPEC-20261222-java21-gradle-migration
---

# C10b REST 전환 6: C4.5 모델 노드

## Intent

상위 Plan 9의 C10 가운데 둘째 단계입니다. C4.5 노드(`XMMNodeC45`, `XMMNodeC45DLG`)가 직접 만들어 부르는 `XMBMNodeC45`를 C8a 프로토콜 위의 REST 프록시로 바꿉니다.

- 노드, 속성 창, 팝업, 실행·진행 스레드가 서버 객체 하나를 함께 씁니다.
- 메타 읽기·쓰기는 서버 객체에 상태로 남는 여러 번의 호출입니다. 프록시가 같은 메서드 모양을 흉내 내고, 서버에는 요청 하나로 읽고 씁니다.
- 지금 `Run`은 실패해도 늘 성공이고, 레거시의 규칙 학습만·규칙 테스트만은 성공해도 1(실패와 같은 값)을 돌려줍니다. 둘 다 고칩니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- 아래 반환값 두 줄 외의 레거시 `xmgraph/**`, `xmlib/**` 수정(학습 알고리즘 포함)
- C4.5 학습 중지 구현(Stop 버튼은 지금도 효과가 없음), 정적 `CF` 값이 JVM에 남는 기존 동작
- 회귀·연관·순차(C11), 클라이언트의 서버 모듈 의존 제거(C12), 지금 판으로 저장한 .xmg 호환, 핸들 정리

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When C4.5 프록시의 메서드가 처음 불리면, 프록시는 그때 핸들 하나를 열어 그 인스턴스의 이후 호출에 계속 써야 한다(shall).
- REQ-2 (REQ-1): IF 핸들이 없거나 다른 종류이거나 잠금을 2초 안에 잡지 못하면, THEN 서버는 레거시 메서드를 부르지 않고(나중에도 부르지 않고) 404 또는 409 `BUSY`를 돌려줘야 한다(shall).
- REQ-3: When 메타 읽기·쓰기, 트리, 상태, 실행 요청을 받으면, 서버는 프로젝트 이름, 메타 파일 이름, 모델 이름과 메타 값에 담긴 arc 이름을 검증한 뒤에 레거시를 불러야 한다(shall).
- REQ-4 (REQ-3): IF 이름이 앱 홈 안의 한 경로 조각이 아니면, THEN 서버는 레거시를 부르지 않고 파일을 만들거나 비우지 않으며 400을 돌려줘야 한다(shall).
- REQ-5: When 메타 쓰기 요청을 받으면, 서버는 모든 키와 값을 검사하고 `PROJECT_PASS`를 서버 값으로 덮어쓴 뒤에 한 요청 안에서 저장해야 한다(shall).
- REQ-6 (REQ-5): IF 키에 제어 문자나 `]`가 있거나 값이 null이거나 제어 문자가 있거나 배열이 비었으면, THEN 서버는 기존 메타를 그대로 두고 400 `BAD_REQUEST`를 돌려줘야 한다(shall).
- REQ-7: When 실행 시작 요청을 받으면, 서버는 202를 돌려주고 작업 스레드가 잠금을 잡은 채 저장된 실행 값을 검사하고 진행 값을 초기화한 뒤 레거시 `Run`을 불러야 한다(shall). · failure: none — 실패 경로는 REQ-8
- REQ-8: IF 실행 값이 없거나, `CF`가 0 초과 1 이하가 아니거나, `MINOBS`·`REDUNDANCY`가 1보다 작거나, `SIGTHRESH`가 0~1 밖이거나, 행 수가 숫자가 아니거나, 학습 없이 테스트만 하는데 그 방식(트리·규칙)의 학습 결과가 없으면, THEN 서버는 레거시 `Run`을 부르지 않고 실행을 실패로 두어야 한다(shall).
- REQ-9: IF 실행이 실패하거나, 진행 창을 닫았거나, 앞선 실행이 아직 돌고 있거나, 서버에 닿지 않으면, THEN 노드 `Run`은 성공을 돌려주지 않고 예외 원문을 응답과 REST 계층 출력에 쓰지 않아야 한다(shall).
- REQ-10: IF 속성 창·팝업·트리 보기에서 사용자가 취소하거나 서버 호출이 실패·거절되면, THEN 화면은 저장이나 결과 표시를 멈추고 영문 안내를 띄우거나 닫히며 노드 값을 바꾸지 않아야 한다(shall).
- REQ-11: 레거시 `Rule_Learn`과 `Rule_Test`는 성공하면 0을 돌려줘야 한다(shall).
- REQ-12: C4.5 클라이언트 코드는 `xmminer.xmserver`를 참조하지 않으면서 REST 경로의 반환 값과 쓴 파일이 같은 프로세스 안 경로와 같게 해야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `cd9a1df1288dffad683c6c95e5eedd6dc2e3bd8e`, `<c>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodec45`, `<S45>`는 `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodec45/XMBMNodeC45.java`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 핸들과 이름 검증 · verify: `$G :xm-server:test --tests '*C45NodeEndpointTest'` → exit 0(`..`, `a/b`, 빈 값, 루트 밖 링크 → 400, 레거시 호출 0회, 파일 변화 0; 404와 `BUSY`; 수정 전 레드 기록)
- AC-2 (REQ-5, REQ-6): 메타 쓰기 검증 · verify: `$G :xm-server:test --tests '*C45NodeValidationTest'` → exit 0(`a]b`, 줄바꿈 값, null, 빈 배열 → 400이고 기존 메타 바이트 동일; `PROJECT_PASS`는 덮어씀; 수정 전 레드 기록)
- AC-3 (REQ-7, REQ-8, REQ-9): 비동기 실행과 실행 값 · verify: `$G :xm-server:test --tests '*C45NodeRunEndpointTest'` → exit 0(202가 1초 안에 옴; `RUN_ACTIVE`; 예외 센티널 비노출; `CF` 0·1.5, `MINOBS` 0, 행 수 `"null"`, 학습 결과 없는 테스트만 → 실패이고 `Run` 0회; 기본값은 통과; 수정 전 레드 기록)
- AC-4 (REQ-9): 노드의 실패 반환과 진행 창 · verify: `$G :xm-client:test --tests '*C45NodeRunFailureTest'` → exit 0(실패·창 닫기·앞선 실행 중·닿지 않음에서 성공 아님; Edit 없는 새 노드 Run은 성공 아님; 수정 전 레드 기록)
- AC-5 (REQ-10): 속성 창·팝업·트리 · verify: `$G :xm-client:test --tests '*C45NodeDialogCancelTest' --tests '*XMMNodeC45ShowTreeTest' --tests '*XMMNodeC45DLGSelectionTest'` → exit 0(취소·거절·서버 실패에서 저장 0회, 노드 값 불변, 안내; 열 선택이 틀린 OK는 메타 바이트 불변; 새 노드와 설정된 노드의 열기 → OK → 저장은 실제 내장 서버로 확인)
- AC-6 (REQ-11): 규칙 모드 반환값 · verify: `$G :xm-server:test --tests '*C45RuleReturnTest'` → exit 0(규칙 학습만·테스트만이 성공하면 0, 실패하면 1; 수정 전 레드 기록); `git diff --numstat <base>..HEAD -- <S45>` → `2	2	<S45>`
- AC-7 (REQ-1, REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteC45NodeEquivalenceTest' --tests '*RemoteRunTest' --tests '*XMNodeConnectionGuardTest'` → exit 0(트리·규칙의 학습+테스트, 학습만, 테스트만에서 `.tree`·`.rule`·결과 표·메타가 바이트 동일, 트리 보기 줄 동일; 첫 호출 전 HTTP 0회)
- AC-8 (REQ-12): 서버 참조 제거 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodec45 | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`
- AC-9 (REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core xm-server/src/main/java/xmminer/xmserver/xmlib xm-server/src/main/java/xmminer/xmserver/xmgraph` → `<S45>` 한 줄; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `moai trailer-check main..HEAD` ok
- AC-10 (REQ-9, REQ-10): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<S>/h` 또는 배포본. (1) 트리 학습+테스트 Run, 결과 V노드, (2) Show Tree, (3) 규칙 방식 학습만 Run이 성공으로 표시되고 Show Rule, (4) Result Learn/Test, (5) 값을 바꾸고 Cancel → 다시 열어 그대로, (6) 새 노드를 Edit 없이 Run, (7) 앱을 닫은 뒤 남은 리스너 없음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`, `<c>/XMMNodeC45.java`, `<c>/XMMNodeC45DLG.java`, `<S45>`(`Rule_Learn`·`Rule_Test`의 성공 반환 두 줄만)
- read-only: 그 밖의 `xm-server/src/main/java/xmminer/xmserver/{xmgraph,xmlib}/**`, `xm-core/**`, 골든 파일, `xmfiles/**`, `<c>/{TreeDLG,C45TableModel,MessageBox}.java`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일되는 빈 골격: xm-api record·경로 상수, `C45Controller`, `LegacyFactory`·`LegacyHandles`·`TestLegacyFactory`, `RemoteMNodeC45`.
3. AC-1~AC-7의 실패하는 테스트를 커밋하고 어서션 레드를 기록합니다. 새 노드 상태는 실제 내장 서버로 엽니다.
4. 레거시 반환값 두 줄 수정.
5. 검사(`ModelPolicy`에 C4.5 값 추가, 저장 메타 사전 검사).
6. 실행 밖 엔드포인트(메타 읽기 한 번, 쓰기 한 번, 트리 한 번)와 실행 엔드포인트.
7. 노드: 프록시 연결, 진행 루프는 실행 스레드 생존 기준, 실패 반환. 속성 창: 검사 → 저장 → 노드 반영, 저장 실패 때 결과 메타를 만들지 않음.
8. AC-1~AC-9 실행과 변이 기록.
9. 감사 뒤 사용자 화면 확인(AC-10), Result, 상위 Plan 18.

## Risks

- C4.5 학습 코드는 예외를 삼키는 곳이 많아, 일부 실패는 반환값을 고쳐도 성공으로 남을 수 있습니다.
- 진행 창을 닫아도 서버 실행은 계속되고, 끝날 때까지 다른 노드 호출은 `BUSY`입니다.
- 팝업·속성 창·트리 보기는 화면 스레드에서 HTTP를 부릅니다.
- 핸들을 닫지 않습니다(세션당 1024개).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 규칙 학습만·테스트만의 성공 반환값을 레거시에서 0으로 고친다 | 사용자 답(Interview Q1) | 두 줄 되돌림 |
| D-2 | C4.5 진행 창을 X로 닫으면 "실행 안 함"이고 서버 실행은 계속된다. REQ-12의 예외다 | 사용자 답(Interview Q2) | 성공 반환 |
| D-3 | 학습 결과 없이 테스트만 하면 실패다(레거시는 아무것도 안 하고 성공). REQ-12의 예외다 | 리더 결정(C10a D-3과 같은 규칙), 승인 때 알림 | 사전 검사 뺌 |
| D-4 | C9·C10a의 방식(지연 열기, 핸들 유지, 저장 파일 호환 안 지킴, 거절된 창은 저장 없음)을 그대로 쓴다 | 리더 결정 | C9와 함께 바꿈 |

## Interview

- Q1: C4.5 규칙 학습·테스트가 성공해도 1을 돌려주는 것은 어떻게 할까? → A: 레거시 수정 (Recommended)
- Q2: 권장값(C4.5 진행 창 X는 실행 안 함 등)을 한 번에 정해도 될까? → A: 권장값 적용 (Recommended)

## Result

- 구현 head `5a8a58b`(base `cd9a1df`). 커밋: 골격 f53d13a, 레드 d89d0c9, 구현 569d522·7e7e92e·eba77be·5a08aac, 테스트 e294c42, 감사 후속 cc728a9(레드)·5a8a58b.
- 레드 증거: d89d0c9에서 서버 17개, 클라이언트 19개 실패. cc728a9에서 3개 실패. e294c42의 저장 원자성 테스트는 레드 없이 추가했고 묶음 쓰기 제거 변이에서 실패함.
- 검사(5a8a58b): `build --rerun-tasks` exit 0(테스트 614개, 실패·건너뜀 0), `git diff --check` 0.
- 검사(e294c42): AC-6 numstat `2 2`, AC-8 0줄, AC-9 금지 경로 diff는 `XMBMNodeC45.java` 한 줄·직렬화 grep 일치 없음·배포본 `timeout 15` → 124, `moai trailer-check` ok.
- 변이(구현 단계): 값·이름 검사, 블로킹 실행, 실패 처리, 진행 루프 판정, 레거시 반환값, 저장 실패 때 결과 메타 생성, 묶음 쓰기를 뺀 뮤턴트가 모두 잡힘.
- 감사: 전체 cd9a1df..e294c42에서 B1(팝업 빈 항목)·B2(모델 이름 `.`·`..`)와 비차단 N1~N6, 델타 e294c42..5a8a58b 차단 없음.
- 레드 커밋 뒤 바꾼 테스트: 실제 레거시 테스트의 결과 행 수 비교를 결과 파일 크기 확인으로 바꿔 약해짐.
- AC-10 화면 확인(5a8a58b): 사용자 답 "1~6 은 pass, 7은 GradleDaemon 이 계속 떠있네?". 7번은 프로세스 목록에 `GradleDaemon`(PID 192836)만 있고 그 리스너 하나만 있어 앱 리스너가 남지 않은 것으로 판정.
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
- AC-10: met
