---
id: SPEC-20261224-rest-mnode-regression
title: "C11a REST 전환 7: 회귀 모델 노드"
status: completed
revision: 1
created: 2026-12-24
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:16fc5b7b34a075f2de8be7500afc4fb32a53a8d81da9f761416f59e53d5e0dab"}
parent: SPEC-20261222-java21-gradle-migration
---

# C11a REST 전환 7: 회귀 모델 노드

## Intent

상위 Plan 9의 C11을 넷으로 나눈 첫 단계입니다. 회귀 노드가 직접 만들어 부르는 `XMBMNodeRegression`을 C8a 프로토콜 위의 REST 프록시로 바꿉니다. 실패·중지·창 닫기·지난 결과가 성공으로 보이지 않게 합니다.

- 지금 속성 창 OK는 입력을 검사하기 전에 노드의 y·x를 덮어쓰고, 설정을 바꿔도 지난 '성공' 상태가 남습니다.
- 지금 `Run`은 예외가 나면 실행 중 표시가 남아 진행 창이 끝나지 않을 수 있습니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- `xm-server`의 `xmgraph/**`·`xmlib/**`, `xm-core/**` 수정. 저장 예외를 삼키는 레거시 저장 코드 포함
- 연관·순차(C11b), DB(C11c·C11d), 클라이언트의 서버 모듈 의존 제거(C12), 지금 판으로 저장한 .xmg 호환, 핸들 정리

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 회귀 프록시의 서버 메서드가 처음 불리면, 프록시는 그때 핸들 하나를 열어 그 인스턴스의 이후 호출에 계속 써야 한다(shall).
- REQ-2 (REQ-1): IF 핸들이 없거나 다른 종류이거나 잠금을 2초 안에 잡지 못하면, THEN 서버는 레거시 메서드를 부르지 않고(나중에도 부르지 않고) 404 또는 409 `BUSY`를 돌려줘야 한다(shall).
- REQ-3: When 스키마 요청이나 실행 요청을 받으면, 서버는 프로젝트 이름, 입력·출력 arc 이름, y·x 열, 입력 메타를 검사한 뒤에 레거시를 불러야 한다(shall).
- REQ-4 (REQ-3): IF 이름이 앱 홈 안의 한 경로 조각이 아니거나, 입력 메타가 없거나, 행 수가 1 이상의 정수가 아니거나, y·x가 비었거나 겹치거나 입력 열이 아니면, THEN 서버는 파일을 만들거나 바꾸지 않고 요청 또는 실행을 실패로 두어야 한다(shall).
- REQ-5: When 실행 시작 요청을 받으면, 서버는 202를 돌려주고 작업 스레드가 잠금을 잡은 채 `Initialize`, `InitializeRunning`, `Run`, `Finalize`를 차례로 불러야 한다(shall). · failure: none — 실패 경로는 REQ-6
- REQ-6: IF 실행이 실패·중지되거나, 진행 창을 닫았거나, 앞선 실행이 아직 돌거나, 서버에 닿지 않으면, THEN 노드 `Run`은 성공을 돌려주지 않고 예외 원문을 응답과 REST 계층 출력에 쓰지 않아야 한다(shall).
- REQ-7: While 실행 스레드가 살아 있으면, 회귀 노드는 진행 창을 유지해야 한다(shall).
- REQ-8: When 노드의 스키마를 만들면, 서버는 `Initialize`·`SetSchema`·`Finalize`를 한 요청의 잠금 안에서 불러야 한다(shall).
- REQ-9 (REQ-8): IF 스키마 호출이 거절되거나 실패하면, THEN 노드 `SetSchema`는 성공을 돌려주지 않아야 한다(shall).
- REQ-10: When 속성 창 OK로 y·x·절편 설정이 바뀌면, 노드는 지난 실행 상태를 버리고 "실행 안 함"이 되어야 한다(shall). · failure: none — 메모리 값 대입뿐
- REQ-11: IF 속성 창에서 취소하거나 X로 닫거나 입력 검사·서버 호출이 실패하면, THEN 화면은 노드의 y·x·절편을 바꾸지 않고 "변경 없음"을 돌려줘야 한다(shall).
- REQ-12: 회귀 클라이언트 코드는 `xmminer.xmserver`를 참조하지 않으면서 REST 경로의 계수·제곱합·반환값·쓴 파일이 프로세스 안 경로와 같게 해야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `3eadf80`, `<c>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnoderegression`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 핸들과 입력 검사 · verify: `$G :xm-server:test --tests '*RegressionNodeEndpointTest'` → exit 0(`..`, `a/b`, 루트 밖 링크, 없는 메타, 행 수 `"null"`, 빈·겹친·없는 열 → 거절, 레거시 호출 0회, 파일 변화 0; 404와 `BUSY`; 수정 전 레드 기록)
- AC-2 (REQ-5, REQ-8): 비동기 실행과 스키마 · verify: `$G :xm-server:test --tests '*RegressionNodeRunEndpointTest'` → exit 0(202가 1초 안에 옴; 호출 순서; 실행과 예외 뒤 `BUSY`가 남지 않음; `RUN_ACTIVE`; 예외 센티널 비노출; 수정 전 레드 기록)
- AC-3 (REQ-6, REQ-7, REQ-9): 실패 반환과 진행 창 · verify: `$G :xm-client:test --tests '*RegressionNodeRunFailureTest'` → exit 0(특이행렬·숫자 아닌 값·중지·창 닫기·앞선 실행·닿지 않음에서 성공 아님; 늦게 시작하는 실행에서도 창 유지; 스키마 거절이 성공 아님; 수정 전 레드 기록)
- AC-4 (REQ-10, REQ-11): 속성 창과 지난 상태 · verify: `$G :xm-client:test --tests '*RegressionNodeDialogCancelTest'` → exit 0(설정 변경 뒤 상태가 "실행 안 함"; 취소·X·검사 실패에서 y·x·절편 불변이고 "변경 없음"; 설정 안 한 새 노드의 팝업·스키마는 서버 호출 0회; 수정 전 레드 기록)
- AC-5 (REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteRegressionEquivalenceTest' --tests '*RemoteRunTest' --tests '*XMNodeConnectionGuardTest' --tests '*XMNodeGuardCauseTest' --tests '*ProgressDialogSizeTest'` → exit 0(절편 있음·없음의 계수, 제곱합, 결과 arc, 메타가 같음; NaN·Infinity가 있으면 그대로 왕복; 첫 호출 전 HTTP 0회)
- AC-6 (REQ-12): 서버 참조 제거 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnoderegression | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`
- AC-7 (REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-core xmfiles xm-server/src/test/resources/golden xm-server/src/main/java/xmminer/xmserver/xmgraph xm-server/src/main/java/xmminer/xmserver/xmlib | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `moai trailer-check main..HEAD` ok
- AC-8 (REQ-6, REQ-10, REQ-11): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<S>/h`. (1) Run과 Add Data, (2) Show Result, (3) 값을 바꾸고 Cancel → 다시 열어 그대로, (4) 설정을 바꾸면 Show Result가 다시 Run 전에는 안 열림, (5) Run 중 Stop과 창 X, (6) 설정 안 한 새 노드 Run, (7) 앱을 닫은 뒤 남은 앱 프로세스 없음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`, `<c>/{XMMNodeRegression,XMDialogEditMNodeRegression,XMDialogMNodeRegression}.java`
- read-only: `xm-server/src/main/java/xmminer/xmserver/{xmgraph,xmlib}/**`, `xm-core/**`, `<c>/XMDialogShowMNodeRegression.java`, 골든 파일, `xmfiles/**`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일되는 빈 골격: xm-api record·경로 상수, `RegressionController`, `LegacyFactory`·`LegacyHandles`·`TestLegacyFactory`, `RemoteMNodeRegression`.
3. AC-1~AC-5의 실패하는 테스트를 커밋하고 어서션 레드를 기록합니다. 새 노드 상태는 실제 내장 서버로 엽니다.
4. 이름·열·메타 검사(`ModelPolicy`).
5. 서버 엔드포인트: 스키마, 실행, 상태, 중지, 진행 값, 결과.
6. 프록시: `Initialize`는 값을 보관만 하고 `Finalize`·`FinalizeRunning`은 서버를 부르지 않습니다.
7. 노드: 진행 루프는 실행 스레드 생존 기준, 실패 반환, 결과를 읽은 뒤에만 성공.
8. 속성 창: 지역 값으로 검사한 뒤 노드에 반영, 편집 결과 표시 초기화, 지난 실행 상태 버림.
9. AC-1~AC-7 실행과 변이 기록, 감사, 화면 확인(AC-8), Result, 상위 Plan 18.

## Risks

- 레거시 저장 코드가 쓰기 예외를 삼켜, 일부 저장 실패는 성공으로 남습니다.
- 진행 창을 닫아도 서버 실행은 계속되고, 끝날 때까지 다른 노드 호출은 `BUSY`입니다.
- Stop은 진행 단계 사이에서만 확인되고 결과 행을 쓰는 중에는 효과가 없습니다.
- 뒤 노드가 스키마를 읽을 때 화면 스레드에서 HTTP를 부릅니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | C11을 회귀 → 연관·순차 → DB SQL 서버 생성 → DB REST로 나눈다 | 사용자 답(Interview Q1) | 순서 변경 |
| D-2 | 회귀 설정을 바꾸면 지난 결과를 버린다. REQ-12의 예외다 | 사용자 답(Interview Q2) | 결과와 설정을 함께 보관 |
| D-3 | 진행 창을 X로 닫으면 "실행 안 함"이다 | C10에서 승인된 규칙 | 성공 반환 |
| D-4 | 저장 예외를 삼키는 레거시 저장 코드는 후속으로 남긴다 | 리더 결정 | 결과 파일 확인 추가 |
| D-5 | C9·C10의 방식(지연 열기, 핸들 유지, 저장 파일 호환 안 지킴)을 그대로 쓴다 | 리더 결정 | C9와 함께 바꿈 |

## Interview

- Q1: C11을 네 단계(회귀 → 연관+순차 → DB SQL을 서버가 만들기 → DB 노드 REST)로 나눌까? → A: 회귀부터 4분할 (Recommended)
- Q2: 회귀 설정을 바꾸면 지난 결과는 어떻게 할까? → A: 지난 결과 버림 (Recommended)

## Result

- 구현 head `cd04cc3`(base `3eadf80`). 커밋: 골격 acae8cb, 레드 d44901c, 구현 c542a33·0e9fcd6·b89d8d4·cd04cc3, 테스트 수정 2a35c66.
- 레드 증거: d44901c에서 서버 11개 중 11개, 클라이언트 22개 중 19개 어서션 실패. 2a35c66의 고친 테스트는 옛 노드 코드에서 실패(감사에서 확인).
- 검사(cd04cc3): `build --rerun-tasks` exit 0(감사의 복사본, 테스트 647개, 실패·건너뜀 0), AC-6 0줄, AC-7 금지 경로 diff 0·직렬화 grep 일치 없음·배포본 `timeout 15` → 124, `git diff --check` 0, `moai trailer-check` ok.
- 변이(구현 단계): 9개 중 8개가 잡힘. 서버 결과 초기값을 성공으로 바꾸는 변이는 살아남음(실패하면 결과 읽기도 실패해 이중 방어).
- 감사: 3eadf80..cd04cc3 차단 없음, 비차단 N1~N6.
- AC-8 화면 확인(cd04cc3): 사용자 답 "1번~7번 All Pass".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
