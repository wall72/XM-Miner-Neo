---
id: SPEC-20261224-rest-dnode-split
title: "C9a REST 전환 3: 분할·샘플링 데이터 노드"
status: completed
revision: 1
created: 2026-12-24
approval: {by: user, at: 2026-12-24, basis: "승인 (Recommended)", digest: "sha256:0c0147c7370b177b46ebd4b89bca2bc86830e4b577318dd80251af2a4de7bc94"}
parent: SPEC-20261222-java21-gradle-migration
---

# C9a REST 전환 3: 분할·샘플링 데이터 노드

## Intent

상위 Plan 9의 C9를 둘로 나눈 첫 단계입니다. 분할(`XMBDNodePartitioning`)과 샘플링(`XMBDNodeSampling`) 데이터 노드에서 클라이언트가 직접 만들어 부르는 서버 객체를 C8a 프로토콜(세션, 핸들, `HandleCalls`, `RunSlot`, 2초 잠금, `ErrorResponse`) 위의 REST 프록시로 바꿉니다. 열 선택·계산·질의 노드는 다음 SPEC(C9b)입니다.

- 노드와 대화상자가 서버 객체 하나를 함께 쓰므로 프록시 인스턴스도 하나여야 합니다.
- 지금은 실행 값이 어긋나면 반복문이 끝나지 않거나(분할 수·비복원 샘플 수가 전체 초과), 0으로 나누거나, 큰 배열을 잡습니다(`XMBDNodeSampling.java:224-225,377`). 서버가 실행 전에 거절합니다(Interview Q3).
- 노드 `Run`은 지금 `Run`의 결과를 보지 않고 중지가 아니면 성공을 돌려줍니다(`XMDNodeSampling.java:503`). REST에서는 실패를 성공으로 보이지 않게 합니다(Interview Q2).

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- 열 선택·계산·질의 노드 — C9b
- 레거시 `xmgraph/**` 수정(샘플링·분할 알고리즘 포함)
- 지금 판으로 저장한 프로젝트 파일(.xmg)의 호환(Interview Q4)
- 다시 연 프로젝트의 Sampling Run에서 `finally close()`가 던지는 NPE, Edit의 중복 `setFileStatus` — 후속으로 기록
- 핸들 정리, 클라이언트의 서버 모듈 의존 제거(C12), 파일 노드 임시 메타 행 수 후속 SPEC

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 분할·샘플링 프록시의 메서드가 처음 불리면, 프록시는 그때 핸들 하나를 열어 그 인스턴스의 이후 호출에 계속 써야 한다(shall).
- REQ-2 (REQ-1): IF 핸들이 없거나 다른 종류이거나 잠금을 2초 안에 잡지 못하면, THEN 서버는 레거시 메서드를 부르지 않고(나중에도 부르지 않고) 404 또는 409 `BUSY`를 돌려줘야 한다(shall).
- REQ-3: When `setFileStatus` 요청을 받으면, 서버는 프로젝트 이름과 모든 arc 이름, `job`을 검증한 뒤에 레거시 메서드를 불러야 한다(shall).
- REQ-4 (REQ-3): IF 이름이 한 경로 조각이 아니거나 실제 경로가 앱 홈 밖이거나 `job`이 `edit`·`run`이 아니면, THEN 서버는 레거시를 부르지 않고 파일을 만들지 않으며 400을 돌려줘야 한다(shall).
- REQ-5: When 수·탭·구간 설정 요청을 받으면, 서버는 값을 검사한 뒤 레거시에 넘겨야 한다(shall).
- REQ-6 (REQ-5): IF 수가 음수이거나 탭 번호·복원 여부가 정해진 값 밖이거나 구간 배열이 10000쌍 이하의 숫자 쌍이 아니면, THEN 서버는 레거시를 부르지 않고 400 `BAD_REQUEST`를 돌려줘야 한다(shall).
- REQ-7: When `job=run`의 `setFileStatus` 요청을 받으면, 서버는 저장된 메타의 실행 값을 검사해야 한다(shall).
- REQ-8 (REQ-7): IF 분할에서 학습+검증 수가 전체를 넘거나 순차 구간이 `1≤시작≤끝≤전체`를 벗어나거나 한쪽 구간 길이 합이 전체를 넘거나, 샘플링에서 샘플 수가 1보다 작거나 비복원·체계적 추출의 샘플 수가 전체를 넘거나 군집 수가 1~전체 밖이거나 비복원 군집 추출의 군집별 몫이 그 군집 크기를 넘으면, THEN 서버는 레거시의 실패 값 1을 돌려주고 그 상태의 실행 시작을 거절해야 한다(shall).
- REQ-9: When 실행 시작 요청을 받으면, 서버는 202를 돌려주고 작업 스레드가 잠금을 잡은 채 레거시 `Run`을 불러야 하며 진행률·중지·상태는 잠금 없이 처리해야 한다(shall). · failure: none — 실패 경로는 REQ-10
- REQ-10: IF 실행이 이미 진행 중이거나 `Run`이 예외를 던지거나 서버에 닿지 않으면, THEN 노드 `Run`은 "실행 안 함"(`XMGESTAT_RUN_NORUN`) 또는 실행 오류를 돌려주고 성공을 돌려주지 않으며 예외 원문을 응답과 REST 계층 출력에 쓰지 않아야 한다(shall).
- REQ-11: 분할·샘플링 노드와 대화상자는 `xmminer.xmserver`를 참조하지 않고 같은 이름·시그니처의 프록시만 불러야 하며, 호출이 거절되면 값을 지어내지 않고 예외를 던지게 해야 한다(shall).
- REQ-12: REST 경로의 반환 값과 쓴 파일은 같은 프로세스 안 경로와 같아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `647a2df4d533530dcba784add148b65fb8d4ab82`, `<c>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 핸들과 이름 검증 · verify: `$G :xm-server:test --tests '*SplitNodeEndpointTest'` → exit 0(`..`, `a/b`, 빈 값, 루트 밖 링크, 잘못된 job → 400, 레거시 호출 0회, 새 파일 0개; 404와 `BUSY`; 수정 전 레드 기록)
- AC-2 (REQ-5, REQ-6, REQ-7, REQ-8): 값 검증 · verify: `$G :xm-server:test --tests '*SplitNodeValidationTest'` → exit 0(음수, 비숫자 구간, 학습+검증 > 전체, 구간 밖, 비복원 샘플 > 전체, 군집 0·전체+1, 군집 몫 초과, 샘플 0 → 400 또는 값 1; 설정의 0과 복원 추출의 전체 초과는 허용; 수정 전 레드 기록)
- AC-3 (REQ-9, REQ-10): 비동기 실행 · verify: `$G :xm-server:test --tests '*SplitNodeRunEndpointTest'` → exit 0(막히는 레거시에서 시작 202가 1초 안에 옴; 실행 중 진행률·중지·상태 응답; 두 번째 시작 409 `RUN_ACTIVE`; 예외 센티널 → `FAILED`이고 응답·출력에 센티널 없음; 수정 전 레드 기록)
- AC-4 (REQ-10): 노드의 실패 반환 · verify: `$G :xm-client:test --tests '*DNodeRunFailureTest'` → exit 0(실패 주입·서버 닿지 않음에서 `XMGESTAT_RUN_SUCCESS`가 아님; 수정 전 레드 기록)
- AC-5 (REQ-1, REQ-11, REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteSplitNodeEquivalenceTest' --tests '*RemoteRunTest' --tests '*XMNodeConnectionGuardTest'` → exit 0(순차 분할 `.meta`·`.nidx` `cmp` 0; 무작위는 크기·서로소·부분집합이 같음; `calKValue(0)`은 예외; 첫 호출 전에는 HTTP 요청 0회)
- AC-6 (REQ-11): 서버 참조 제거 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode/xmdnodepartitioning xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode/xmdnodesampling | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`
- AC-7 (REQ-11, REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core xm-server/src/main/java/xmminer/xmserver/xmlib xm-server/src/main/java/xmminer/xmserver/xmgraph | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `moai trailer-check main..HEAD` ok
- AC-8 (REQ-9, REQ-10, REQ-11): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<S>/h` 또는 배포본. (1) 분할 무작위·순차 Edit와 Run, 결과 V노드 행 수, (2) 샘플링 단순·군집·체계적, 복원·비복원, (3) Cancel 뒤 설정 유지, (4) 큰 파일 Run 중 중지, (5) 전체보다 큰 수를 넣고 Run하면 초기화 오류 창, (6) 앱을 닫은 뒤 남은 리스너 없음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`의 새 테스트, `<c>/xmdnodepartitioning/{XMDNodePartitioning,XMDialogDNodePartitioning}.java`, `<c>/xmdnodesampling/{XMDNodeSampling,XMDialogDNodeSampling}.java`
- read-only: `xm-server/src/main/java/xmminer/xmserver/{xmgraph,xmlib}/**`, `xm-core/**`, 골든 파일, `xmfiles/**`, `<c>/**/DNodeDialogPrgBar.java`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일만 되는 빈 골격: xm-api record·경로 상수, `PartitioningController`·`SamplingController`, `LegacyFactory`·`LegacyHandles`·`TestLegacyFactory`, `RemoteDNodePartitioning`·`RemoteDNodeSampling`.
3. AC-1~AC-5의 실패하는 테스트를 커밋하고 어서션 레드를 기록합니다.
4. 이름·값 검증(새 정책 클래스, `ProjectNamePolicy`는 호출만).
5. 실행 밖 엔드포인트.
6. 실행 사전 조건(서버가 `CXM*RunMetaDataReader`로 메타를 읽어 검사)과 실행 엔드포인트.
7. 프록시(지연 열기, `RemoteRun`, 파일을 읽고 쓰는 호출은 긴 타임아웃).
8. 노드·대화상자 연결과 실패 반환.
9. AC-1~AC-7 실행과 변이 기록(이름 검증 빼기, 사전 조건 빼기, 블로킹 실행, 지연 열기 빼기, 실패 반환 빼기).
10. 감사 뒤 사용자 화면 확인(AC-8), Result, 상위 Plan 18.

## Risks

- DNode 클래스에 `serialVersionUID`가 없고 `m_sDNode*` 필드 타입이 기본 UID에 들어가므로 지금 판으로 저장한 .xmg는 열리지 않을 것으로 보입니다(실행 확인 안 함, Interview Q4로 허용).
- 진행 스레드가 쉬지 않고 `GetPBValue`를 불러 루프백 요청이 계속 나갑니다(C8a V노드와 같음).
- 진행 창 스레드가 `Run`의 진행 플래그보다 먼저 `IsRunning`을 보는 레거시 경쟁이 있습니다.
- 대화상자의 키 입력마다 EDT에서 HTTP를 부르고, 다른 실행 중에는 2초 멈춥니다.
- 비복원 군집 추출의 난수 재귀는 군집이 아주 많으면 느리거나 `StackOverflowError`가 날 수 있습니다(레거시).
- 무작위 분할은 검증 수 설정과 상관없이 학습에 쓰지 않은 나머지 전부를 검증으로 씁니다(레거시 `randomPartition`, 바꾸지 않음).
- 핸들을 닫지 않습니다(세션당 1024개).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | C9를 C9a(분할·샘플링)와 C9b(열 선택·계산·질의)로 나눈다 | 사용자 답(Interview Q1) | 한 SPEC으로 합침 |
| D-2 | 실행 실패 때 노드 `Run`은 성공을 돌려주지 않는다("실행 안 함"). 2027-01-02에 사용자 요청으로 변경: 실패는 실행 오류로 알리고, 중지만 "실행 안 함"으로 둔다 | 사용자 답(Interview Q2) | 레거시처럼 중지만 봄 |
| D-3 | 끝나지 않거나 메모리를 크게 잡는 실행 값은 거절하고 기존 초기화 오류 창을 쓴다. 설정 저장은 음수만 거절한다(Cancel이 기존 값을 그대로 저장하므로) | 사용자 답(Interview Q3), 리더 결정 | 사전 조건 뺌 |
| D-4 | 저장 파일 호환은 지키지 않는다 | 사용자 답(Interview Q4) | 필드 타입을 바꾸기 전 `serialver` 값을 `serialVersionUID`로 고정 |
| D-5 | 핸들은 첫 호출 때 열고 닫지 않는다. 종류마다 컨트롤러 하나, DTO는 xm-api record, 새 오류 코드 없음 | 리더 결정: 생성 때 HTTP를 부르면 연결 확인 전에 실패, C8b D-2 | 생성 때 열기 |

## Interview

- Q1: C9(서버 메서드 83개)를 어떻게 나눌까? → A: C9a → C9b (Recommended)
- Q2: 데이터 노드의 REST 실행이 실패하면 노드 Run은 무엇을 돌려줄까? → A: 실행 안 함 (Recommended)
- Q3: 끝나지 않거나 메모리를 크게 잡는 값을 거절하도록 동작을 바꿔도 될까? → A: 거절 (Recommended)
- Q4: 지금 판으로 저장한 프로젝트 파일이 계속 열려야 할까? → A: 호환 불필요 (Recommended)

## Result

- 구현 head `302307a`(base `647a2df`). 커밋: 골격 0d72991, 레드 8be7da3, 구현 e588fc3·8272cfa·2fa67db·01f026a·bc084fb, 감사 후속 6215cc6(레드)·88c8695, ceda1e3(레드)·302307a.
- 레드 증거: 8be7da3에서 서버 20개 중 19개, 클라이언트 17개 중 16개가 어서션 실패. 6215cc6에서 5개 중 4개, ceda1e3에서 4개 중 4개가 실패.
- 검사(302307a): `build --rerun-tasks` exit 0(xm-core 1, xm-server 256, xm-client 225, 실패·건너뜀 0), AC-6 0줄, 골든·xmfiles·xm-core·xmlib·xmgraph diff 0, 직렬화 grep 일치 없음, 배포본 `timeout 15` → 124, `moai trailer-check main..HEAD` ok.
- 변이(구현 단계): 이름 검증, 실행 사전 조건, 블로킹 실행, 지연 열기, 실패 반환, 저장 실패 때 성공 유지, 샘플링 `runReady` 검사를 뺀 뮤턴트가 모두 잡힘.
- 감사: 전체 647a2df..bc084fb 차단 없음(비차단 N1~N8), 델타 bc084fb..302307a 차단 없음(D1). N1·N2는 고침. 남은 것은 상위 Plan 18.
- SPEC에 없던 변경: 진행 창 스레드의 종료 조건을 `IsRunning()`에서 실행 스레드 생존으로 바꿈(자동 테스트 없음, AC-8 4번으로 확인).
- AC-8 화면 확인(302307a 배포본, 샘플을 넣은 앱 홈): 사용자 답 "1에서 6까지 모두 Pass". 항목은 (1) 분할 무작위·순차 Run과 행 수, (2) 샘플링 3종·복원·비복원, (3) Cancel·창 X와 설정 유지, (4) 큰 파일 진행 창과 중지, (5) 입력보다 큰 수 → 오류 창, (6) 종료.
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
