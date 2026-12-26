---
id: SPEC-20261226-visible-defects
title: "눈에 보이는 결함"
status: completed
revision: 1
created: 2026-12-26
approval: {by: user, at: 2026-12-26, basis: "승인 (Recommended)", digest: "sha256:695d31bfcad4ee7a99d37d33c15636e5d3f5975bf03812cf93c6c9b45572bc5f"}
parent: SPEC-20261222-java21-gradle-migration
---

# 눈에 보이는 결함

## Intent

상위 Plan 18에 쌓인 것 가운데 사용자가 화면에서 겪는 작은 결함 8건을 고칩니다. 실행 실패가 안내 없이 지나가거나 성공 색으로 남고, 저장이 실패해도 종료를 계속하며, 몇 가지 조작은 콘솔 예외만 냅니다.

## Docs

없음. NOTICE는 바꾸지 않습니다.

## Non-goals

- 계산·질의·샘플링·분할의 실패 상태 체계 변경, 파일 추출 실패를 알리는 프로토콜 변경
- 설정 안 한 연관·순차·C4.5 노드의 안내, Stop이 계산을 멈추게 하는 일, DB 노드 화면
- 프로젝트 파일의 원자적 쓰기

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When Run·Rerun·Run to here에서 노드의 `Run`이 `RUN_ERROR`를 돌려주면, 클라이언트는 그 노드 이름이 든 "Running error at" 안내를 띄워야 한다(shall).
- REQ-2 (REQ-1): IF 결과가 `RUN_NORUN`이면, THEN 클라이언트는 실행 오류 안내를 띄우지 않아야 한다(shall).
- REQ-3: When Run·Rerun에서 한 가지가 `RUN_ERROR`로 끝나면, 클라이언트는 나머지 말단 가지를 계속 실행한 뒤 첫 실패 노드를 알려야 한다(shall).
- REQ-4 (REQ-3): IF 중대 변경 노드 때문에 막힌 경우면, THEN 클라이언트는 지금처럼 바로 멈추고 안내해야 한다(shall).
- REQ-5: When 메인 메뉴·툴바·팝업의 Run alone이 끝나면, 클라이언트는 반환값을 노드 실행 상태에 반영해야 한다(shall).
- REQ-6 (REQ-5): IF 반환값이 `RUN_ERROR`면, THEN 클라이언트는 "Running error at" 안내를 띄워야 한다(shall).
- REQ-7: IF 파일 추출 진행 창이 Stop이나 X로 닫혀 추출이 끝까지 가지 않았으면, THEN 파일 노드의 `Run`은 성공이 아닌 `RUN_NORUN`을 돌려줘야 한다(shall).
- REQ-8: IF 열린 프로젝트가 없는 상태에서 Save를 누르면, THEN 클라이언트는 예외 없이 아무것도 쓰지 않아야 한다(shall).
- REQ-9: IF 종료·열기 전의 저장 질문에서 "예"를 고른 뒤 저장이 실패하면, THEN 클라이언트는 오류를 알리고 현재 그래프를 유지해야 한다(shall).
- REQ-10: When File > New나 Open에서 고른 경로가 파일이 아니면, 클라이언트는 `.xmf`가 붙은 경로를 써야 한다(shall). · failure: none — 그 파일의 읽기 실패는 기존 열기 실패 처리를 씁니다
- REQ-11: IF 연관·순차 창에서 행을 고르지 않고 `→`를 누르면, THEN 창은 필드를 바꾸지 않아야 한다(shall).
- REQ-12: 클라이언트는 이번 변경 뒤에도 `099f3d3`판이 저장한 프로젝트를 열 수 있어야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`입니다. 새 테스트는 수정 전 결과를 기록합니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 실패 알림 · verify: `$G :xm-client:test --tests '*RunFailureNoticeTest'` → exit 0(ERROR 노드는 안내 대상, NORUN은 없음, 다른 가지 실행)
- AC-2 (REQ-5, REQ-6): Run alone · verify: 위와 같음(성공 색이던 노드가 ERROR 뒤 오류 상태, 안내 1회)
- AC-3 (REQ-7): 추출 중지 · verify: `$G :xm-client:test --tests '*XMXNodeFileRunResultTest'` → exit 0. 창 배선은 AC-9에서 확인
- AC-4 (REQ-8, REQ-9): 저장 · verify: `$G :xm-client:test --tests '*FileSaveGuardTest'` → exit 0
- AC-5 (REQ-10): 이름 · verify: 위와 같음(`abc` → `abc.xmf`, 있는 `abc.xmf` 열기, `abc` 폴더가 있어도 `abc.xmf`)
- AC-6 (REQ-11): 화살표 · verify: `$G :xm-client:test --tests '*RuleDialogNoSelectionTest'` → exit 0
- AC-7 (REQ-12): 저장 호환 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest'` → exit 0. `XMNode`·`XMGraph`·`XMXNodeFile`·두 입력 창의 `serialver` 값이 전후 같음
- AC-8 (REQ-1): 전체 · verify: `$G build --rerun-tasks` → exit 0; `moai trailer-check main..HEAD` ok
- AC-9 (REQ-7): 사용자가 화면을 확인합니다 · verify: 저장 없는 시작 직후 Save, New 이름, 실패 안내, 추출 중 Stop, 저장 실패 때 종료, 선택 없는 `→`

## Scope

- write: 이 SPEC, 상위 SPEC Plan 18, `xm-client/src/main/java/xmminer/xmclient/{XMMinerFrame.java,xmgraph/{XMNode,XMGraph}.java,xmgraph/xmxnode/xmxnodefile/XMXNodeFile.java,xmgraph/xmmnode/xmmnodeassociationrule/assoInputDialog.java,xmgraph/xmmnode/xmmnodesequencerule/seqInputDialog.java}`, `xm-client/src/test/java/**`
- read-only: `xm-server/**`, `xm-core/**`, `xm-api/**`, `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

1. 이 SPEC을 문서 커밋으로 넣습니다.
2. 항목마다 실패하는 테스트를 먼저 커밋합니다.
3. `XMNode.Run2Here`가 오류 노드를 돌려주고 `XMGraph.Run`은 첫 실패를 기억하며 계속 돕니다(REQ-1~REQ-4).
4. `ShowRunError`가 오류를 먼저 판정하고 Run alone 세 곳이 상태를 반영합니다(REQ-5, REQ-6).
5. 파일 추출 완료 표시(REQ-7), 저장 결과와 `.xmf` 이름(REQ-8~REQ-10), 화살표 무시(REQ-11).
6. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- `serialVersionUID`가 없는 클래스라, private이 아닌 멤버를 더하면 저장한 프로젝트가 열리지 않습니다. 메서드 본문만 고치고 새 멤버는 private(필드는 transient)로 둡니다.
- 자체 안내가 있는 노드는 안내 창이 두 번 뜹니다(이유, 그다음 노드 이름).
- 저장 도중 쓰기가 실패하면 기존 `.xmf`가 잘린 채 남을 수 있습니다(기존, 범위 밖).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 범위는 눈에 보이는 결함 | 사용자 답(Interview Q1) | 다른 묶음 |
| D-2 | 안내 창 두 번은 허용, 실패 뒤 다른 가지는 계속 실행 | 리더 결정 | 노드별 억제, 첫 실패에서 중단 |

## Interview

- Q1: Plan 18의 어느 묶음을 처리할까? → A: 눈에 보이는 결함 (Recommended)

## Result

- 구현 head `790fce6`(base `099f3d3`). 테스트 커밋 `b4f4e8e`·`48c71d0`, 수정 커밋 `ac9a007`·`790fce6`.
- 레드 증거: 첫 수정 전 47개 중 24개 실패, 감사 지적 수정 전 28개 중 3개 실패(감사 재현).
- 검사: 감사의 `build --rerun-tasks` exit 0(core 1, server 475, client 477, 실패·건너뜀 0), `serialver` 값 전후 같음, `moai trailer-check` ok.
- 감사: 첫 감사(`ac9a007`)에서 차단 1건(창 X에서 저장 실패 뒤 창이 사라짐)과 N-1(중지한 추출이 같은 실행에서 다시 시작). 둘 다 고쳤고 재감사(`790fce6`) 차단 없음.
- 요구를 넘는 판단: 한 번의 실행에서 성공하지 못한 노드의 아래는 실행하지 않습니다.
- 남는 한계: 프로젝트 없이 Save As는 NPE, 추출 창을 닫아도 서버 추출은 계속되고 바로 다시 실행하면 예외 가능, `Run`의 추출 결과 배선은 자동 테스트 없음(AC-9로 확인).
- AC-9 화면 확인: 사용자 답 "1~5. pass", 이어서 "6번 pass, 7번 pass". 6~7번의 첫 실패는 확인 순서에 "아래 노드 Properties 열기"가 빠진 탓이며, 그 판정 코드는 `099f3d3`과 같습니다.
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
