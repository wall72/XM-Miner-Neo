---
id: SPEC-20261225-file-node-row-count
title: "File 노드 임시 행 수와 Column Select 색인"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:32e67c2eeec405e915f0ab48a06d3a7817040cc2350d28454ddb83ce76ed6124"}
parent: SPEC-20261222-java21-gradle-migration
---

# File 노드 임시 행 수와 Column Select 색인

## Intent

상위 Plan 18의 두 결함을 고칩니다. 파일 노드는 설정 직후 원본의 줄 수를 행 수로 적어, Run 전에 데이터를 열면 표가 깨지고 샘플링·분할 Run이 거부됩니다. Column Select는 설정을 저장할 때만 행 색인(`.nidx`)을 복사해, Run 전에 설정하면 Run 뒤에도 표를 읽지 못합니다.

## Docs

없음. NOTICE는 바꾸지 않습니다.

## Non-goals

- 옛 `data`·`index` 파일 삭제, 기존 프로젝트 자동 보정
- Data Query 출력의 낡은 메타, 설명 줄이 있는 파일의 열 수 계산, 빈 원본 NPE
- 추출 결과 형식 변경, 외부 라이브러리 추가

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 서버가 파일 노드의 `createMetafile`을 수행하면, 서버는 같은 설정으로 끝까지 추출할 때 데이터 행이 되는 줄의 수를 arc 메타의 `NUMBER_OF_ROWS`에 기록해야 한다(shall).
- REQ-2 (REQ-1): IF 원본을 열거나 읽을 수 없으면, THEN 서버는 `NUMBER_OF_ROWS`에 `0`을 기록해야 한다(shall).
- REQ-3: 서버는 행을 셀 때 `data/`와 `index/`의 파일을 바꾸지 않아야 하고, 세지 않았을 때와 바이트가 같은 추출 산출물을 만들어야 한다(shall).
- REQ-4: When Column Select 설정을 저장하면, 서버는 입력 메타의 `ROW_INDEX`가 가리키는 `.nidx`를 출력 arc의 `.nidx`로 복사해야 한다(shall).
- REQ-5 (REQ-4): IF 그 파일이 아직 없으면, THEN 서버는 설정만 저장해야 한다(shall).
- REQ-6: When 설정된 Column Select 출력의 색인 갱신을 요청받으면, 서버는 다른 메타 키를 유지한 채 출력 `.nidx`와 `NUMBER_OF_ROWS`를 입력의 것으로 바꿔야 한다(shall).
- REQ-7 (REQ-6): IF 입력 메타, `ROW_INDEX`, `NUMBER_OF_ROWS`, `.nidx` 중 하나가 없거나 경로 검증이나 복사에 실패하면, THEN 서버는 출력 메타와 색인을 그대로 둔 채 실패를 돌려줘야 한다(shall).
- REQ-8: When 설정하지 않은 출력 arc의 갱신을 요청받으면, 서버는 파일을 바꾸지 않고 성공을 돌려줘야 한다(shall). · failure: none — 읽기만 합니다
- REQ-9: When 입력과 출력이 연결된 Column Select 노드를 Run하면, 클라이언트는 서버에 색인 갱신을 요청해야 한다(shall).
- REQ-10 (REQ-9): IF 서버가 실패를 돌려주거나 호출이 실패하면, THEN 노드는 Run 오류 상태가 되어야 한다(shall).
- REQ-11: 클라이언트는 `1587786`판이 저장한 Column Select 포함 프로젝트를 열 수 있어야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`입니다. 새 테스트는 수정 전 결과를 기록합니다.

- AC-1 (REQ-1, REQ-2): 행 수 · verify: `$G :xm-server:test --tests '*FileNodeTempRowCountTest'` → exit 0(머리 줄 유무, 끝 줄바꿈 유무, 건너뛰는 줄, 오류·빈 줄에서 임시 값이 추출 행 수와 같음; 원본이 없으면 0)
- AC-2 (REQ-3): 추출 불변 · verify: 위와 같음; `git diff --exit-code 1587786 -- xm-server/src/test/resources/golden/adult` 처럼 추출 골든 무변경
- AC-3 (REQ-4, REQ-5): 설정 저장 · verify: `$G :xm-server:test --tests '*ColumnSelectRowIndexTest'` → exit 0
- AC-4 (REQ-6, REQ-7): 갱신 · verify: 위와 같음과 `$G :xm-server:test --tests '*ColumnSelectRefreshEndpointTest'` → exit 0(Run 전 설정과 재추출 뒤 표가 정상; 실패하면 출력 바이트 불변; `..`와 구분자가 든 이름 거절)
- AC-5 (REQ-8): 미설정 · verify: `$G :xm-server:test --tests '*ColumnSelectRefreshEndpointTest'` → exit 0
- AC-6 (REQ-9, REQ-10): 클라이언트 Run · verify: `$G :xm-client:test --tests '*ColumnSelectRunTest'` → exit 0
- AC-7 (REQ-11): 저장 호환 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest'` → exit 0
- AC-8 (REQ-1): 전체 · verify: `$G build --rerun-tasks` → exit 0; `moai trailer-check main..HEAD` ok
- AC-9 (REQ-9): 사용자가 화면을 확인합니다 · verify: 파일 Run 전에 Column Select와 분할을 설정하고 Run to here 뒤 데이터 보기가 정상; 파일 Run 뒤 파일 Properties에서 OK 하고 데이터 보기가 정상

## Scope

- write: 이 SPEC, 상위 SPEC Plan 18, `xm-server/src/main/java/xmminer/xmserver/{xmgraph,rest}/**`, `xm-api/src/main/java/xmminer/xmapi/ApiPaths.java`, `xm-client/src/main/java/xmminer/xmclient/{rest/RemoteDNodeColumnSelect,rest/RemoteXNodeFile,xmgraph/xmdnode/xmdnodecolumnselect/XMDNodeColumnSelect}.java`, `xm-server/src/test/java/**`, `xm-client/src/test/java/**`
- read-only: `xm-core/**`, `xmfiles/**`, 골든 파일
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

1. 이 SPEC을 문서 커밋으로 넣습니다.
2. 실패하는 테스트를 먼저 커밋합니다.
3. `ExtractRunner`의 줄 판정을 나눠 세기 전용 경로를 만들고 `XMBXNodeFile`이 씁니다(REQ-1~REQ-3).
4. Column Select 설정의 복사 원본을 입력 `ROW_INDEX`로 바꿉니다(REQ-4, REQ-5).
5. 색인 갱신 REST 호출 `refresh-row-index`를 더합니다(REQ-6~REQ-8).
6. `XMDNodeColumnSelect`에 현재 `serialVersionUID`를 먼저 명시하고 `Run`을 더합니다(REQ-9~REQ-11).
7. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- 줄 판정을 나누다가 추출 결과가 달라질 수 있습니다. 골든으로 확인합니다.
- 파일 노드 Properties의 OK에 원본 읽기가 한 번 늘어 큰 파일에서 느려집니다.
- `XMDNodeColumnSelect`에 메서드를 더하므로 `serialVersionUID`를 잘못 적으면 저장한 프로젝트가 열리지 않습니다.
- 상류를 다시 실행하고 Column Select를 Run하지 않으면 지난 결과가 남습니다(지금과 같음).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 임시 행 수는 추출과 같은 규칙으로 셉니다 | 리더 결정 | 머리 줄만 빼기 |
| D-2 | Column Select 결함을 함께 고칩니다 | 사용자 답(Interview Q1) | 별도 SPEC |
| D-3 | 색인은 복사를 유지하고 Run 때 갱신합니다 | 리더 결정(입력 색인 공유는 샘플링·정렬이 깨짐) | 색인 공유 |

## Interview

- Q1: Run 전 Column Select 설정 뒤 오류를 이번에 포함할까? → A: 포함 (Recommended)

## Result

- 구현 head `4d4fbb2`(base `1587786`). 커밋: 레드 42e3c6a, 구현 17e6b59, 테스트 보강 670083a, 공백 정리 a481c31, 경로 검증·원본 불일치 4d4fbb2.
- 검사: 감사의 `build --rerun-tasks` exit 0(core 1, server 463, client 435, 실패·건너뜀 0), 골든 diff 없음, `moai trailer-check` ok.
- 감사: f4295cf..a481c315와 a481c315..4d4fbb2 모두 차단 없음. 자동 보안 리뷰의 `ROW_INDEX` 경로 지적은 4d4fbb2에서 고침.
- SPEC에 없는 동작: 출력과 입력의 `DATA_FILE`이 다르면 갱신을 거절(다른 원본으로 다시 연결한 경우, Properties를 다시 해야 함). 연결하지 않은 Column Select의 Run은 샘플링·분할처럼 안내를 띄우고 실행 안 함.
- 남는 한계: 같은 파일 노드에서 원본 파일만 바꾸면 거절하지 않음. 두 번째 이름 바꾸기만 실패하면 색인만 바뀜.
- AC-9 화면 확인: 사용자 답 "A/B/C 모든 테스트 pass". 연결하지 않은 Column Select는 처음 답이 "안내 없이 파란색"이었고 같은 판에서 다시 확인해 "pass".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
