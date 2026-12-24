---
id: SPEC-20261224-rest-mnode-neural
title: "C10a REST 전환 5: 신경망 모델 노드"
status: completed
revision: 1
created: 2026-12-24
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:0bf90b6225d564a051654998a60eebb737d5993cda60f325945d31ce2404a2cb"}
parent: SPEC-20261222-java21-gradle-migration
---

# C10a REST 전환 5: 신경망 모델 노드

## Intent

상위 Plan 9의 C10을 둘로 나눈 첫 단계입니다. 신경망 노드(`XMMNodeNeuralNetwork`, `XMMNodeNeuralDialog`)가 직접 만들어 부르는 `XMBMNodeNeuralNetwork`를 C8a 프로토콜 위의 REST 프록시로 바꿉니다. C4.5는 다음 SPEC(C10b)입니다.

- 노드, 대화상자, 진행 창, 실행 스레드가 서버 객체 하나를 함께 씁니다.
- 대화상자는 임의 메타 파일의 키를 읽고 씁니다. 서버는 프로젝트 안으로 제한하고 값이 파일 경로·할당·반복 상한이 되는 것을 검사합니다.
- 학습을 중지해도 지금은 성공이 되고 결과가 없습니다. 실패와 중지를 성공으로 보이지 않게 합니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- 레거시 `xmgraph/**`, `xmlib/**` 수정(학습 알고리즘 포함)
- C4.5(C10b), 회귀·연관·순차(C11), 클라이언트의 서버 모듈 의존 제거(C12)
- 지금 판으로 저장한 .xmg 호환, 핸들 정리, 입력 노드 폭(데이터에서 옴)의 상한

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 신경망 프록시의 메서드가 처음 불리면, 프록시는 그때 핸들 하나를 열어 그 인스턴스의 이후 호출에 계속 써야 한다(shall).
- REQ-2 (REQ-1): IF 핸들이 없거나 다른 종류이거나 잠금을 2초 안에 잡지 못하면, THEN 서버는 레거시 메서드를 부르지 않고(나중에도 부르지 않고) 404 또는 409 `BUSY`를 돌려줘야 한다(shall).
- REQ-3: When 메타 읽기·쓰기·스키마·실행 요청을 받으면, 서버는 프로젝트 이름, 메타 파일 이름, 네트워크 이름과 메타 값에 담긴 arc 이름을 검증한 뒤에 레거시를 불러야 한다(shall).
- REQ-4 (REQ-3): IF 이름이 앱 홈 안의 한 경로 조각이 아니면, THEN 서버는 레거시를 부르지 않고 파일을 만들거나 비우지 않으며 400을 돌려줘야 한다(shall).
- REQ-5: When 메타 쓰기 요청을 받으면, 서버는 키와 값을 모두 검사하고 프로젝트 경로 값은 서버 값으로 덮어쓴 뒤에 저장해야 한다(shall).
- REQ-6 (REQ-5): IF 키에 제어 문자나 `]`가 있거나 값이 null이거나 제어 문자가 있거나 배열이 비었으면, THEN 서버는 기존 메타를 그대로 두고 400 `BAD_REQUEST`를 돌려줘야 한다(shall).
- REQ-7: When 실행 시작 요청을 받으면, 서버는 202를 돌려주고 작업 스레드가 잠금을 잡은 채 저장된 실행 값을 검사하고 오차·진행 값과 진행 범위를 초기화한 뒤 레거시 `Run`을 불러야 한다(shall). · failure: none — 실패 경로는 REQ-8
- REQ-8: IF 실행 값이 없거나, 은닉 노드 수가 1~1000 밖이거나, 은닉층 수가 1~3 밖이거나, epoch가 1보다 작거나 `(epoch+1)×행 수`가 int를 넘거나, 학습률·모멘텀·오차 기준이 0 이상의 유한한 수가 아니거나, 테스트만 하는데 가중치 파일이 없으면, THEN 서버는 레거시 `Run`을 부르지 않고 실행을 실패로 두어야 한다(shall).
- REQ-9: IF 실행이 실패하거나 사용자가 중지했거나 서버에 닿지 않으면, THEN 노드 `Run`은 성공을 돌려주지 않고 예외 원문을 응답과 REST 계층 출력에 쓰지 않아야 한다(shall).
- REQ-10: IF 속성 대화상자를 취소하거나 창을 닫거나 열기·저장이 거절되면, THEN 대화상자는 닫히고 노드 값과 실행 상태를 바꾸지 않아야 한다(shall).
- REQ-11: While 실행 스레드가 살아 있으면, 진행 창은 닫히지 않고 남아 있어야 한다(shall).
- REQ-12: 신경망 클라이언트 코드는 `xmminer.xmserver`를 참조하지 않으면서 REST 경로의 반환 값과 쓴 파일이 같은 프로세스 안 경로와 같게 해야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `a6edb4f73c3883e70aea40188fd7a78c7e81dc9f`, `<c>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeneuralnetwork`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 핸들과 이름 검증 · verify: `$G :xm-server:test --tests '*NeuralNodeEndpointTest'` → exit 0(`..`, `a/b`, 빈 값, 루트 밖 링크, 메타 값의 잘못된 arc 이름 → 400, 레거시 호출 0회, 파일 변화 0; 404와 `BUSY`; 수정 전 레드 기록)
- AC-2 (REQ-5, REQ-6): 메타 쓰기 검증 · verify: `$G :xm-server:test --tests '*NeuralNodeValidationTest'` → exit 0(`a]b`, 줄바꿈 값, null, 빈 배열 → 400이고 기존 메타 바이트 동일; 프로젝트 경로 값은 덮어씀; 수정 전 레드 기록)
- AC-3 (REQ-7, REQ-8, REQ-9): 비동기 실행과 실행 값 · verify: `$G :xm-server:test --tests '*NeuralNodeRunEndpointTest'` → exit 0(202가 1초 안에 옴; 진행률·오차·중지·상태 응답; `RUN_ACTIVE`; 예외 센티널 비노출; epoch 0, 행 수 `"null"`, 은닉 노드 0·1001, 가중치 없는 테스트 → 실패이고 `Run` 0회; `pb-max`를 부르지 않아도 같은 범위; 수정 전 레드 기록)
- AC-4 (REQ-9, REQ-11): 노드의 실패 반환과 진행 창 · verify: `$G :xm-client:test --tests '*NeuralNodeRunFailureTest' --tests '*XMMNodeNeuralNetworkRunStatusTest'` → exit 0(실패·중지·닿지 않음에서 성공 아님; 원격 시작 전 창 닫기 요청이 창을 닫지 않음; Edit 없는 새 노드 Run은 성공 아니고 HTTP 0회; 수정 전 레드 기록)
- AC-5 (REQ-10): 대화상자 · verify: `$G :xm-client:test --tests '*NeuralNodeDialogCancelTest'` → exit 0(취소·창 X·거절에서 저장 호출 0회, 은닉 노드 배열과 열 목록이 그대로, `Edit`가 변경 없음; 수정 전 레드 기록)
- AC-6 (REQ-1, REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteNeuralNodeEquivalenceTest' --tests '*RemoteRunTest' --tests '*XMNodeConnectionGuardTest'` → exit 0(설정 메타와 스키마가 바이트 동일; 학습은 난수라 결과의 행·열 수가 같음; 같은 가중치의 테스트만 실행은 결과가 바이트 동일; 첫 호출 전 HTTP 0회)
- AC-7 (REQ-12): 서버 참조 제거 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeneuralnetwork | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`
- AC-8 (REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core xm-server/src/main/java/xmminer/xmserver/xmlib xm-server/src/main/java/xmminer/xmserver/xmgraph | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `moai trailer-check main..HEAD` ok
- AC-9 (REQ-9, REQ-10, REQ-11): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<S>/h` 또는 배포본. (1) Edit 설정 저장 뒤 학습 Run, 진행 창의 오차 목록, (2) 테스트 Run과 결과 V노드, (3) 학습 중 Stop → 실행 안 함, 학습 중 창 X, (4) 값을 바꾸고 Cancel → 다시 열어 그대로, (5) 새 노드를 Edit 없이 Run, (6) 앱을 닫은 뒤 남은 리스너 없음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`, `<c>/XMMNodeNeuralNetwork.java`, `<c>/XMMNodeNeuralDialog.java`
- read-only: `xm-server/src/main/java/xmminer/xmserver/{xmgraph,xmlib}/**`, `xm-core/**`, 골든 파일, `xmfiles/**`, `<c>/NeuralProBar.java`, `XMDialogGraphElement.java`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일되는 빈 골격: xm-api record·경로 상수, `NeuralNetworkController`, `LegacyFactory`·`LegacyHandles`·`TestLegacyFactory`, `RemoteMNodeNeuralNetwork`.
3. AC-1~AC-6의 실패하는 테스트를 커밋하고 어서션 레드를 기록합니다. 새 노드 상태는 실제 내장 서버로 엽니다.
4. 검사(`ModelPolicy`: 이름·키·값·범위, 저장 메타 사전 검사).
5. 실행 밖 엔드포인트와 실행 엔드포인트.
6. 노드: 프록시 연결, 진행 루프와 창 닫기 판정은 실행 스레드 생존 기준, 실패 반환.
7. 대화상자: 배열·열 목록은 복사본을 쓰고, 검사 → 저장 → 노드 반영 순서, 열기 거절 때 저장 없음.
8. AC-1~AC-8 실행과 변이 기록.
9. 감사 뒤 사용자 화면 확인(AC-9), Result, 상위 Plan 18.

## Risks

- 긴 학습 중에는 다른 노드 호출이 `BUSY`입니다(잠금 하나).
- 학습 시작 직후의 중지는 사라질 수 있습니다(레거시 `Run`이 `m_bStop`을 다시 끔).
- 대화상자의 `setProfile`은 호출마다 메타 파일을 다시 씁니다. 중간에 서버가 끊기면 일부만 저장됩니다.
- `Run`이 `Error`(메모리 부족)를 내면 서버 객체의 진행 표시가 남습니다. 클라이언트는 `FAILED`를 봅니다.
- 핸들을 닫지 않습니다(세션당 1024개).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | C10을 C10a(신경망)와 C10b(C4.5)로 나눈다 | 사용자 답(Interview Q1) | 한 SPEC으로 합침 |
| D-2 | 중지한 학습은 "실행 안 함"이다 | 사용자 답(Interview Q2) | 성공 유지 |
| D-3 | 가중치 파일 없는 테스트만 실행은 실패다. REQ-12의 예외다 | 사용자 답(Interview Q2) | 사전 검사 뺌 |
| D-4 | 설정을 Cancel하면 노드 값과 실행 상태를 유지한다. 레거시는 상태를 초기화했으며 REQ-12의 예외다 | 사용자 답(Interview Q2) | 레거시 반환값 |
| D-5 | 은닉 노드 수는 1~1000, 은닉층은 1~3이다 | 사용자 답(Interview Q2), 리더 결정(층 수) | 상한 변경 |
| D-6 | C9의 방식(지연 열기, 핸들 유지, 저장 파일 호환 안 지킴, 거절된 창은 저장 없음)을 그대로 쓴다 | 리더 결정 | C9와 함께 바꿈 |

## Interview

- Q1: C10(C4.5와 신경망 REST 전환)을 어떻게 나눌까? → A: 신경망 → C4.5 (Recommended)
- Q2: 권장값(C4.5 진행 창 X는 실행 안 함, 신경망 중지는 실행 안 함, 가중치 없는 테스트만 실행은 실패, 설정 Cancel은 상태 유지, 은닉 노드 수 1~1000)을 한 번에 정해도 될까? → A: 권장값 적용 (Recommended)
- Q3: C4.5 규칙 학습·테스트가 성공해도 1을 돌려주는 것은 어떻게 할까(C10b)? → A: 레거시 수정 (Recommended)

## Result

- 구현 head `d13581d`(base `a6edb4f`). 커밋: 골격 e945a1b, 레드 032a064, 구현 d46fdde·eedc31c·3d5ba05, 감사 후속 71b8179(레드)·d13581d.
- 레드 증거: 032a064에서 서버 14개 중 13개, 클라이언트 18개 중 17개 실패. 71b8179에서 9개 중 2개 실패. eedc31c의 읽기 키 어서션은 수정 전 실패를 확인하지 않음.
- 검사(d13581d): `build --rerun-tasks` exit 0(테스트 573개, 실패·건너뜀 0), `git diff --check` 0, `moai trailer-check` ok.
- 검사(3d5ba05): AC-7 0줄, AC-8 금지 경로 diff 0·직렬화 grep 일치 없음·배포본 `timeout 15` → 124.
- 변이(구현 단계): 이름·값 검사, 실행 값 검사, 블로킹 실행, 실패 처리, 창 닫기·진행 루프 판정, 배열·열 목록 복사를 뺀 뮤턴트가 모두 잡힘.
- 감사: 전체 a6edb4f..3d5ba05에서 B1(열 한쪽만 고른 저장의 부분 덮어쓰기)과 비차단 N1~N6, B1 수정 뒤 델타 3d5ba05..d13581d 차단 없음.
- SPEC과 다르게 한 것: REQ-6의 키 규칙은 쓰기에만 적용(읽기에 적용하면 `]`가 든 열 이름에서 대화상자가 열리지 않음).
- AC-9 화면 확인(d13581d): 사용자 답 "all pass 확인 완료". 항목은 (1) 학습 Run과 오차 목록, (2) 테스트 결과 V노드, (3) Stop·창 X, (4) Cancel 뒤 값 유지, (5) Edit 없는 Run, (6) 열 한쪽만 고른 경고, (7) 종료.
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
