---
id: SPEC-20261225-rest-db-node
title: "C11d REST 전환 9: DB X노드"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:4e6d32e40427b44f75d129c6d0f01fb5ee0a8d94cf4e53abb39e63c7e6fe4a4e"}
parent: SPEC-20261222-java21-gradle-migration
---

# C11d REST 전환 9: DB X노드

## Intent

상위 Plan 9의 C11 마지막 단계입니다. 클라이언트 DB X노드는 서버 객체를 직접 만들지 않고 내장 REST 서버로만 부릅니다. SQL 생성 규칙(C11c)은 바꾸지 않습니다.

- 암호화(C13) 전까지 비밀번호는 접속 요청 본문에만 실립니다(루프백 HTTP). 저장된 값은 서버만 읽습니다.
- 지금 있는 신경망 노드용 `profile` 호출은 `xnodedb` 메타를 읽을 수 있어 저장된 비밀번호 줄이 나갑니다. 이번에 막습니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일은 상위 Plan 18에 적습니다.

## Non-goals

- 비밀번호 암호화(C13), `^` 구분 메타 형식 변경
- 모듈 의존 제거와 타입 이동(C12)
- 접속 중 Cancel, 접속 타임아웃 설정, 프로젝트당 `xnodedb.meta` 하나를 여러 DB 노드가 함께 쓰는 문제
- C11c의 남은 일, WHERE 화면, 실제 Oracle 확인
- `xm-core/**`, `xmlib/**` 수정

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: DB X노드 클라이언트는 서버의 DB X노드 클래스를 참조하지 않고 REST 프록시로만 서버 기능을 호출해야 한다(shall).
- REQ-2: When DB 노드 핸들 요청이 오면, 서버는 프로젝트 이름과 입력을 검사한 뒤 C8a의 잠금 규칙에 따라 레거시 메서드를 불러야 한다(shall).
- REQ-3 (REQ-2): IF 이름·입력이 거절되거나(비밀번호·ID·URL의 `^`·줄바꿈 포함), 핸들이 없거나, 잠금을 2초 안에 못 잡거나, 접속하지 않았거나, DB 조회가 실패하면, THEN 서버는 성공 응답 대신 고정 code의 오류를 돌려줘야 한다(shall).
- REQ-4: When 접속 요청을 받으면, 서버는 핸들의 이전 접속을 닫고 접속에 성공한 경우에만 접속 정보를 저장해야 한다(shall).
- REQ-5 (REQ-4): IF 접속하거나 접속 정보를 저장하거나 저장 확인에 실패하면, THEN 서버는 핸들을 미접속으로 두고 영문 오류를 돌려줘야 한다(shall).
- REQ-6: DB 노드의 오류 응답과 서버 로그는 서버가 만든 영문 문구, DB 오류 코드, SQLState, 행 번호만 담아야 한다(shall).
- REQ-7: 서버는 저장된 DB 비밀번호를 어떤 HTTP 응답에도 싣지 않아야 한다(shall). 다른 종류 핸들의 메타 호출은 `xnodedb`를 대소문자 무시로 거절합니다.
- REQ-8: When 설정 저장 요청을 받으면, 서버는 메타 생성과 설정 저장을 한 요청에서 하고 다시 읽어 확인해야 한다(shall).
- REQ-9 (REQ-8): IF 설정 읽기·메타 생성·저장 중 하나가 실패하면, THEN DB X노드 창은 영문 오류를 보이고 노드를 "변경됨"으로 처리하지 않아야 한다(shall).
- REQ-10: When 노드 Run을 시작하면, 클라이언트는 저장 정보 접속, 실행 초기화, 비동기 실행, 상태 폴링 순으로 부르고 그 실행의 결과를 돌려줘야 한다(shall).
- REQ-11: When 진행 창에서 Cancel을 누르거나 창을 닫으면, 서버는 시작 전의 중지까지 기억해 그 실행을 "실행 안 함"으로 끝내야 한다(shall). · failure: none — 중지 요청 실패는 REQ-12
- REQ-12 (REQ-10): IF 접속·시작·상태 조회·진행 조회·중지 요청 중 하나가 실패하거나 실행이 FAILED이면, THEN 클라이언트는 확인하지 못한 성공이나 중지를 돌려주지 않고 진행 창을 닫아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `bed63e2`입니다. 테스트는 `@TempDir`와 가짜 JDBC만 쓰고 실제 앱 홈을 쓰지 않습니다. 새 테스트는 수정 전 레드를 기록합니다.

- AC-1 (REQ-1): 클라이언트의 서버 DB 참조 제거 · verify: `git grep -n -a -E 'xmserver\.xmgraph\.xmxnode\.xmxnodedb|XMBXNodeDB' HEAD -- xm-client/src/main; test $? -eq 1` → exit 0
- AC-2 (REQ-2, REQ-3): 경로와 거절 · verify: `$G :xm-server:test --tests '*DBNodeEndpointTest'` → exit 0(404, 409 `BUSY`, 미접속, 잘못된 이름·특수문자 거절 때 SQL 0회)
- AC-3 (REQ-4, REQ-5): 접속 · verify: `$G :xm-server:test --tests '*DBNodeEndpointTest'` 와 `$G :xm-client:test --tests '*DBLoginActionTest'` → exit 0(재접속 때 이전 접속 close, 실패 때 메타 불변)
- AC-4 (REQ-6, REQ-7): 비밀 비노출 · verify: `$G :xm-server:test --tests '*DBNodeSecretTest'` → exit 0(표식 비밀번호·URL·드라이버 문구가 오류 응답·stdout·stderr·JUL에 없음; 성공 응답에 비밀번호 없음; 신경망 `profile`의 `xnodedb`·`XNODEDB`는 400)
- AC-5 (REQ-8, REQ-9): 설정 저장 · verify: `$G :xm-server:test --tests '*DBNodeEndpointTest'` 와 `$G :xm-client:test --tests '*XNodeDBSaveTest' --tests '*XNodeDBPreviewTest'` → exit 0(쓰기 실패·타입 거절 때 "변경됨" 아님; 마지막 페이지 "다음" 유지)
- AC-6 (REQ-10, REQ-11): 실행과 중지 · verify: `$G :xm-server:test --tests '*DBNodeRunEndpointTest' --tests '*DBExtractTest'` 와 `$G :xm-client:test --tests '*XNodeDBRunTest'` → exit 0(성공, 시작 전·행 사이·조회 중 Stop과 창 X는 실행 안 함, arc 불변)
- AC-7 (REQ-12): 실패 · verify: `$G :xm-client:test --tests '*XNodeDBRunTest'` → exit 0(서버 정지·FAILED·RUN_ACTIVE·진행 조회 예외·중지 요청 실패에서 성공 아님, 창 닫힘)
- AC-8 (REQ-1, REQ-10): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteXNodeDBEquivalenceTest'` → exit 0(내장 서버와 가짜 JDBC에서 추출 파일과 arc 메타가 레거시 직접 호출과 같음)
- AC-9 (REQ-1): 전체 빌드 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-core xmfiles xm-server/src/test/resources/golden | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `moai trailer-check main..HEAD` ok
- AC-10 (REQ-3, REQ-12): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<scratch>` 에서 닿지 않는 DB의 영문 오류, 설정 안 한 노드의 Run이 성공으로 표시되지 않음. 접속에 성공한 뒤의 화면은 실제 DB가 없어 확인하지 못합니다.

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb/XMBXNodeDB.java`, `xm-server/src/test/java/xmminer/xmserver/{rest,xmgraph/xmxnode/xmxnodedb}/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/**`, `xm-client/src/test/java/xmminer/xmclient/**`
- read-only: `xm-core/**`, `xmlib/**`, `xmfiles/**`, 골든 파일, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 계약(경로·record·`DB_FAILED`)과 컴파일 골격, 실패하는 서버 테스트를 커밋합니다.
3. `xnodedb` 메타 접근 차단(REQ-7).
4. 서버 접속·조회·설정(REQ-2~6, REQ-8). 핸들 종류 `dbnodes`, 실패는 409 `DB_FAILED`와 서버 문구.
5. 서버 실행·중지·진행(REQ-10, REQ-11). 실행 초기화는 `run`과 따로 불러 일찍 누른 중지를 지킵니다.
6. 클라이언트 `RemoteXNodeDB`와 오류 문구 전달, 동등성 테스트.
7. 클라이언트 전환(REQ-1, REQ-9, REQ-10, REQ-12).
8. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- 접속이나 긴 추출이 전역 잠금을 잡는 동안 다른 노드는 `BUSY`입니다.
- 클라이언트 긴 호출 시간을 넘긴 설정 저장은 화면에는 실패인데 서버가 나중에 메타를 쓸 수 있습니다.
- `xnodedb` 거절은 모든 REST 경로에 적용되어 그 이름의 표나 모델을 쓸 수 없습니다.
- 가짜 JDBC는 호출 계약만 확인합니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 비밀번호는 접속 요청에만 싣고 저장값은 서버만 읽는다. 메타 평문 저장은 C13까지 유지 | 사용자 답(Interview Q1) | C13 |
| D-2 | `xnodedb` 메타는 REST에서 거절한다 | 사용자 답(Interview Q2) | 거절 제거 |
| D-3 | `^`·줄바꿈이 든 접속 정보는 거절한다 | 사용자 답(Interview Q3) | 저장 형식 변경 |
| D-4 | 접속은 재접속, Run 끝, 핸들 DELETE에서 닫는다. 잠금은 exclusive. 접속 타임아웃 설정은 넣지 않는다 | 리더 결정 | 항목별로 바꿈 |
| D-5 | 실패는 409 `DB_FAILED`와 서버 문구, 설정 저장은 한 요청, 예외 타입은 클라이언트 `DbNodeException` | 리더 결정 | 항목별로 바꿈 |
| D-6 | C8a~C11b의 지연 핸들·`Remote*`·가짜 HTTP 서버 테스트 방식을 그대로 쓴다 | 리더 결정 | 기존 테스트 구조 유지 |

## Interview

- Q1: 암호화(C13) 전까지 DB 비밀번호는 어떻게 다룰까? → A: 서버만 읽기 (Recommended)
- Q2: 신경망 `profile` 호출로 저장된 비밀번호가 읽히는 길을 막을까? → A: 이번에 막음 (Recommended)
- Q3: 접속 정보의 `^`·줄바꿈은? → A: 접속 때 거절 (Recommended)

## Result

- 구현 head `473bc01`(base `bed63e2`). 커밋: 서버 레드 4ba9efb, `xnodedb` 차단 29f91ed, 서버 5ac0af8, 클라이언트 레드 beee78f, 클라이언트 전환 d399c50, 문구 고정 473bc01.
- 레드 증거: 4ba9efb에서 서버 39개 중 39개, beee78f에서 클라이언트 36개 중 34개 실패(감사 재현). 구현 변이는 모두 테스트가 잡았고, 접속 확인 가드 변이는 473bc01의 문구 검사를 더한 뒤 잡음.
- 검사: 473bc01에서 감사의 `build --rerun-tasks` exit 0(테스트 786개, 실패·건너뜀 0). AC-1 grep 일치 없음, AC-9 금지 경로 diff 0·직렬화 grep 일치 없음·`moai trailer-check` ok. `moai check affected`는 선언된 검사가 없어 `not_run`이고 전체 빌드로 확인함.
- 감사: bdee3ae..473bc01 차단 없음(비차단 N1~N7, 주요 항목은 상위 Plan 18).
- REQ-6의 한계: `xm-core`의 메타 읽기·쓰기는 I/O 오류의 원문(파일 경로)을 표준 출력에 씁니다(읽기 전용 범위).
- AC-8은 단일 테이블·첫 페이지 범위에서 확인함.
- AC-10 화면 확인: 안내한 1~6에 대한 사용자 답 "1~6번 all pass". 접속 성공 뒤의 화면과 실제 Oracle 19c는 확인하지 못함.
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
