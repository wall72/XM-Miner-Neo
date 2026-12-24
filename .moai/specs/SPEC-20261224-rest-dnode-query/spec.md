---
id: SPEC-20261224-rest-dnode-query
title: "C9b REST 전환 4: 열 선택·계산·질의 데이터 노드"
status: completed
revision: 3
created: 2026-12-24
approval: {by: user, at: 2026-12-24, basis: "레거시 한 줄 수정 (Recommended)", digest: "sha256:91cc96cddc44593b5493bc4b00df18727cf8fd911a672fbea73589d7544db9e4"}
parent: SPEC-20261222-java21-gradle-migration
---

# C9b REST 전환 4: 열 선택·계산·질의 데이터 노드

## Intent

C9의 두 번째 단계입니다. 열 선택(`XMBDNodeColumnSelect`), 계산(`XMBDNodeCalculate`), 질의(`XMBDNodeDataQuery`)를 C9a(`SPEC-20261224-rest-dnode-split`)가 만든 지연 열기 프록시 방식으로 바꿉니다. 이 단계가 끝나면 데이터 노드 클라이언트 코드에 서버 패키지 참조가 남지 않습니다.

- 노드와 대화상자가 서버 객체 하나를 함께 쓰므로 프록시 인스턴스도 하나여야 합니다. 질의 대화상자는 조건을 넣은 객체로 노드 `Run`을 부릅니다.
- 계산 대화상자와 질의 대화상자는 `Run` 뒤에 결과를 확인하지 않고 메타를 저장합니다(`XMDialogDNodeCalculate.java:665-668`, `XMDialogDNodeDataQuery.java` 삭제·저장 버튼). REST에서는 실패한 실행의 메타를 저장하지 않습니다.
- 서버는 클라이언트가 보낸 이름으로 파일 경로를 만들고 열 이름을 메타 줄의 키로 씁니다. 옮기면서 검사합니다(상위 Plan 13).

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- 레거시 `xmgraph/**` 수정(질의 파서, 계산 알고리즘 포함). 예외는 D-5의 `CXMCalculater.setCalInitStatus` 초기화 한 줄
- 지금 판으로 저장한 프로젝트 파일(.xmg)의 호환
- 그래프에 직접 놓은 계산 노드의 `Edit` 결함, 핸들 정리, 클라이언트의 서버 모듈 의존 제거(C12)

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 열 선택·계산·질의 프록시의 메서드가 처음 불리면, 프록시는 그때 핸들 하나를 열어 그 인스턴스의 이후 호출에 계속 써야 한다(shall).
- REQ-2 (REQ-1): IF 핸들이 없거나 다른 종류이거나 잠금을 2초 안에 잡지 못하면, THEN 서버는 레거시 메서드를 부르지 않고(나중에도 부르지 않고) 404 또는 409 `BUSY`를 돌려줘야 한다(shall).
- REQ-3: When `setFileStatus` 요청을 받으면, 서버는 프로젝트 이름과 모든 arc 이름을 검증한 뒤에 레거시 메서드를 불러야 한다(shall).
- REQ-4 (REQ-3): IF 이름이 한 경로 조각이 아니거나 실제 경로가 앱 홈 밖이면, THEN 서버는 레거시를 부르지 않고 파일을 만들지 않으며 400을 돌려줘야 한다(shall).
- REQ-5: When 계산·열 선택의 열 이름·유형·옵션 설정이나 질의의 조건 배열·읽기 상태·필터 요청을 받으면, 서버는 형태와 범위를 검사한 뒤 레거시에 넘겨야 한다(shall).
- REQ-6 (REQ-5): IF 열 이름에 제어 문자나 `]`가 있거나 중복이거나 10000개를 넘거나, 유형 수가 열 수와 다르거나, 옵션이 길이 5의 0·1 배열이 아니거나, 질의 배열 네 개의 길이가 서로 다르거나 열 수를 넘거나, 열 번호가 범위 밖이거나, 조건 조각이 1024자를 넘거나, 읽기·변환 상태 번호가 정해진 값 밖이면, THEN 서버는 레거시를 부르지 않고 400 `BAD_REQUEST`를 돌려줘야 한다(shall).
- REQ-7: When 계산·질의의 실행 시작 요청을 받으면, 서버는 202를 돌려주고 작업 스레드가 잠금을 잡은 채 진행 범위를 갱신한 뒤 레거시 `Run`을 불러야 하며 진행률·중지·상태는 잠금 없이 처리해야 한다(shall). · failure: none — 실패 경로는 REQ-8
- REQ-8: IF 실행이 이미 진행 중이거나 `Run`이 예외를 던지거나 서버에 닿지 않으면, THEN 노드 `Run`은 성공을 돌려주지 않고 예외 원문을 응답과 REST 계층 출력에 쓰지 않아야 한다(shall).
- REQ-9: IF 계산 대화상자나 질의 대화상자 안에서 시작한 실행이 실패하면, THEN 대화상자는 결과를 읽거나 메타를 저장하지 않고 실패를 알려야 한다(shall).
- REQ-10: IF 대화상자의 취소나 창 닫기에서 서버 호출이 실패하면, THEN 대화상자는 닫혀야 한다(shall).
- REQ-11: 데이터 노드 클라이언트 코드는 `xmminer.xmserver`를 참조하지 않고 같은 이름·시그니처의 프록시만 불러야 하며, 호출이 거절되면 값을 지어내지 않고 예외를 던지게 해야 한다(shall).
- REQ-12: REST 경로의 반환 값과 쓴 파일은 같은 프로세스 안 경로와 같아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `7ec74972846647545d2e11f833f17fda0a150c56`, `<c>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 핸들과 이름 검증 · verify: `$G :xm-server:test --tests '*QueryNodeEndpointTest'` → exit 0(`..`, `a/b`, 빈 값, 루트 밖 링크 → 400, 레거시 호출 0회, 새 파일 0개; 404와 `BUSY`; 수정 전 레드 기록)
- AC-2 (REQ-5, REQ-6): 값 검증 · verify: `$G :xm-server:test --tests '*QueryNodeValidationTest'` → exit 0(열 이름 `a\nb`·`a]b`·중복, 유형 수 불일치, 옵션 길이 4·값 2, 조건 배열 길이 불일치, 열 번호 범위 밖, 1025자, 상태 번호 밖 → 400, 메타 그대로; 조건 0개 질의는 허용; 수정 전 레드 기록)
- AC-3 (REQ-7, REQ-8): 비동기 실행 · verify: `$G :xm-server:test --tests '*QueryNodeRunEndpointTest'` → exit 0(막히는 레거시에서 202가 1초 안에 옴; 진행률·중지·상태 응답; `RUN_ACTIVE`; 예외 센티널 → `FAILED`이고 응답·출력에 센티널 없음; `pb-min`·`pb-max`를 부르지 않고 실행해도 같은 범위; 수정 전 레드 기록)
- AC-4 (REQ-8, REQ-9, REQ-10): 실패 처리 · verify: `$G :xm-client:test --tests '*QueryNodeRunFailureTest' --tests '*QueryNodeDialogCancelTest'` → exit 0(실패 주입에서 노드 `Run`이 `XMGESTAT_RUN_SUCCESS`가 아님; 대화상자의 결과 읽기·메타 저장 호출 0회; 취소·창 닫기가 닫힘; 수정 전 레드 기록)
- AC-5 (REQ-1, REQ-11, REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteQueryNodeEquivalenceTest' --tests '*RemoteRunTest' --tests '*XMNodeConnectionGuardTest'` → exit 0(열 선택·계산·질의 삭제·저장의 `.meta`·`.nidx` `cmp` 0; 페이지 처음·이전·다음·끝의 `getData`와 필터 값이 같음; 첫 호출 전에는 HTTP 요청 0회)
- AC-6 (REQ-11): 서버 참조 제거 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`
- AC-7 (REQ-11, REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core xm-server/src/main/java/xmminer/xmserver/xmlib xm-server/src/main/java/xmminer/xmserver/xmgraph ':(exclude)xm-server/src/main/java/xmminer/xmserver/xmgraph/xmdnode/xmdnodecalculate/CXMCalculater.java' | wc -l` → `0`; `git diff --numstat <base>..HEAD -- xm-server/src/main/java/xmminer/xmserver/xmgraph/xmdnode/xmdnodecalculate/CXMCalculater.java`의 추가 줄이 2 이하이고 삭제 0; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `moai trailer-check main..HEAD` ok
- AC-8 (REQ-7, REQ-9, REQ-11): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<S>/h` 또는 배포본. (1) 열 선택 Edit와 저장, 뒤 노드 Run, (2) 열 선택에서 계산 통계, (3) 질의 조회와 처음·이전·다음·끝, 필터링값 보기, (4) 질의 삭제·저장(진행 창이 끝까지 뜨고 닫힘), 뒤의 열 속성 생성 질문에서 계산, (5) Cancel과 창 X, 다시 열어 설정 유지, (6) 앱을 닫은 뒤 남은 리스너 없음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`, `<c>/xmdnodecolumnselect/{XMDNodeColumnSelect,XMDialogDNodeColumnSelect}.java`, `<c>/xmdnodecalculate/{XMDNodeCalculate,XMDialogDNodeCalculate}.java`, `<c>/xmdnodedataquery/{XMDNodeDataQuery,XMDialogDNodeDataQuery}.java`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmdnode/xmdnodecalculate/CXMCalculater.java`(D-5의 초기화 줄만)
- read-only: `xm-server/src/main/java/xmminer/xmserver/{xmgraph,xmlib}/**`, `xm-core/**`, 골든 파일, `xmfiles/**`, `<c>/**/DNodeDialogPrgBar.java`, `<c>/xmdnodedataquery/{XMDialogDNodeFilterValueQuery,XMDNodeQueryTextParsing}.java`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일되는 빈 골격: xm-api record·경로 상수, 컨트롤러 3개, `LegacyFactory`·`LegacyHandles`·`TestLegacyFactory`, 프록시 3개(`RemoteDNode` 기반).
3. AC-1~AC-5의 실패하는 테스트를 커밋하고 어서션 레드를 기록합니다.
4. 이름·값 검증(`DNodePolicy` 확장).
5. 실행 밖 엔드포인트, 실행 엔드포인트.
6. 프록시, 노드·대화상자 연결, 실패 처리. 진행 창 스레드는 C9a처럼 실행 스레드가 끝날 때까지 돕니다.
7. AC-1~AC-7 실행과 변이 기록(이름 검증 빼기, 값 검증 빼기, 블로킹 실행, 실패 처리 빼기).
8. 감사 뒤 사용자 화면 확인(AC-8), Result, 상위 Plan 18.

## Risks

- 지금 판으로 저장한 .xmg는 필드 타입 변경으로 열리지 않을 수 있습니다(C9a D-4와 같음).
- `XMDNodeCalculate.m_sDNodeCalculate`는 transient가 아니어서 프록시는 transient여야 저장이 됩니다.
- 진행 창을 X로 닫으면 실행이 계속되고, 다음 호출은 `BUSY` 예외가 됩니다.
- 질의의 조회·페이지 이동은 EDT에서 HTTP를 부르며 큰 파일이면 화면이 멈춥니다(레거시도 EDT에서 읽음).
- 같은 열에 조건을 두 번 넣으면 조건 배열에 빈 자리가 생기는 레거시 동작은 그대로 둡니다.
- 계산의 진행 범위(행 수×열 수)는 아주 큰 데이터에서 int를 넘칠 수 있습니다(레거시, 진행 막대만 영향).
- 핸들을 닫지 않습니다. 질의에서 계산을 열 때마다 핸들이 하나 늘어납니다(세션당 1024개).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | C9a의 방식(지연 열기, 핸들 유지, 종류마다 컨트롤러, 실행 실패는 성공 아님, 저장 파일 호환 안 지킴)을 그대로 쓴다 | 사용자 답(C9a Interview Q1~Q4), 리더 결정 | C9a와 함께 바꿈 |
| D-2 | 대화상자 안 실행이 실패하면 메타를 저장하지 않는다. 사용자가 실행 확인에서 "아니오"를 고른 경우는 레거시 그대로다 | 리더 결정: C9a D-2를 대화상자에 적용 | 레거시처럼 항상 저장 |
| D-3 | 열 이름·조건 길이의 상한은 REQ-6 값으로 한다 | 리더 결정: 메타 줄 삽입 차단, 큰 문자열 차단 | 상한 변경 |
| D-4 | 계산 옵션은 열마다 고른 값을 적용한다. 레거시가 배열 하나를 함께 써서 모든 열에 마지막 선택을 적용하던 결함의 수정이며 REQ-12의 예외다 | 사용자 답(Interview Q5) | 모든 열에 마지막 배열을 보냄 |
| D-5 | `CXMCalculater.setCalInitStatus`에서 `max_freq_value`를 초기화한다. D-4 때문에 최빈값을 끈 문자열 열에 앞 열의 최빈값이 저장되는 것을 막는 레거시 한 줄 수정이다 | 사용자 답(Interview Q6), 감사 B-1 | 그 줄 삭제 |

## Interview

- Q1: C9(서버 메서드 83개)를 어떻게 나눌까? → A: C9a → C9b (Recommended)
- Q2: 데이터 노드의 REST 실행이 실패하면 노드 Run은 무엇을 돌려줄까? → A: 실행 안 함 (Recommended)
- Q3: 끝나지 않거나 메모리를 크게 잡는 값을 거절하도록 동작을 바꿔도 될까? → A: 거절 (Recommended)
- Q4: 지금 판으로 저장한 프로젝트 파일이 계속 열려야 할까? → A: 호환 불필요 (Recommended)
- Q5: 레거시는 계산 옵션 배열 하나를 함께 써서 모든 열에 마지막 선택을 적용한다. REST는 열마다 적용해 REQ-12와 다르다. 어느 쪽으로 할까? → A: 열마다 적용 (Recommended)
- Q6: 열별 적용 뒤 최빈값을 끈 문자열 열에 앞 열의 최빈값이 저장된다(감사 B-1). 어떻게 할까? → A: 레거시 한 줄 수정 (Recommended)

## Result

- 구현 head `92b5bb0`(base `7ec7497`). 커밋: 골격 35c5e1e, 레드 15693d0, 구현 836db1c·4931a69·302b15d·58cd8a6·0b1abee·035968c, 감사 후속 40bbb15(레드)·8a93ab8, ee0d477, 41cb41e(레드)·b8f1d7d, 43335a3·92b5bb0. `0b1abee`는 단독으로 컴파일되지 않고 `035968c`에서 고쳐진다.
- 레드 증거: 15693d0에서 서버 15개 중 14개, 클라이언트 22개 중 19개 실패. 40bbb15는 최빈값 누수(`"Private"`)로, 41cb41e는 3개 중 3개가 실패.
- 검사(92b5bb0): `build --rerun-tasks` exit 0(테스트 524개, 실패·건너뜀 0), AC-6 0줄, AC-7 금지 경로 diff 0·`CXMCalculater.java` numstat `1 0`·직렬화 grep 일치 없음·배포본 `timeout 15` → 124, `git diff --check` 0, `moai trailer-check` ok.
- 변이(구현 단계): 이름 검증, 열·질의 검사, 블로킹 실행, 실패 시 성공 반환, 대화상자 실패 처리, 옵션 공유를 넣은 뮤턴트가 모두 잡힘. `checkColumnTypes`·`checkOptions`와 질의 블로킹 뮤턴트는 넣지 않음.
- 감사: 전체 7ec7497..0da2746에서 B-1(최빈값 누수)과 비차단 N-1~N-6, B-1·N-2 수정 뒤 델타 0da2746..92b5bb0 차단 없음.
- AC-8 화면 확인(92b5bb0 배포본, 샘플을 넣은 앱 홈): 사용자 답 1~6 모두 pass. 항목은 (1) 열 선택 저장과 Run, (2) 열별 계산 통계, (3) 질의 조회·페이지·필터링값, (4) 삭제·저장과 이어지는 계산, (5) Cancel·창 X와 설정 유지, (6) 종료.
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
