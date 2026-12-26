---
id: SPEC-20261225-sequence-time-order
title: "순차 규칙: 시각 정렬과 누락 결함"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:e8a38840b7370cb74dd346d9597efccf7ce95aa4622bdf551ca5a5102313a231"}
parent: SPEC-20261222-java21-gradle-migration
---

# 순차 규칙: 시각 정렬과 누락 결함

## Intent

순차 규칙이 틀린 결과를 성공으로 냅니다. 처음 실행은 시각 정렬이 깨지고, 정렬 순서를 거꾸로 써서 다른 고객의 행을 읽습니다. 3항목 이상의 순차 대부분과 같은 품목의 반복이 빠지고, 긴 순차가 있으면 짧은 최대 순차가 사라집니다. 이 결함들을 고칩니다.

## Docs

README의 알려진 문제에서 순차 규칙 항목을 지우고, 이전에 실행한 순차 규칙은 다시 실행해야 한다고 적습니다.

## Non-goals

- 길이 한도 7 변경, 최대성 정의 변경, 성능 개선
- 저장된 옛 규칙의 자동 무효화
- 연관 규칙의 항목 묶음 생성(`join`) 변경

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 순차 규칙이 거래 표를 만들면, 순차 계산은 각 고객 자신의 행만 시각 오름차순의 거래로 묶어야 한다(shall).
- REQ-2: While 한 고객의 행들이 같은 시각이면, 순차 계산은 그 거래의 품목을 입력의 행 순서로 두어야 한다(shall).
- REQ-3: 순차 계산은 시각 열이 `INTEGER`·`REAL`이면 수로, 그 밖이면 문자열로 시각을 비교해야 한다(shall).
- REQ-4: When 같은 내용의 입력과 설정으로 실행하면, 순차 계산은 실행 횟수와 입력 행 순서에 관계없이 같은 규칙 행을 내야 한다(shall).
- REQ-5 (REQ-1, REQ-4): IF 숫자형 시각 열의 값이 비었거나 수가 아니거나 길이 7인 빈발 순차가 있으면, THEN 순차 계산은 실행을 성공으로 끝내지 않아야 한다(shall).
- REQ-6: When 순차 규칙이 실행되면, 순차 계산은 입력 arc의 메타를 바꾸지 않아야 한다(shall). · failure: none — 입력에 쓰는 일이 없습니다
- REQ-7: Where 입력 메타에 지난 실행이 남긴 `sorted` 표시가 있으면, 데이터 질의기는 원래 행 순서로 읽어야 한다(shall).
- REQ-8: 순차 계산은 최소 지지도를 채우는 순차를 품목 번호의 순서와 관계없이, 같은 항목 묶음의 반복까지 모두 찾아야 한다(shall).
- REQ-9: 순차 계산은 더 긴 빈발 순차에 포함되지 않는 길이 2 이상의 순차를 길이와 관계없이 규칙 대상으로 삼아야 한다(shall).
- REQ-10: 순차 계산은 규칙의 결론을 순차에서 전제 뒤에 이어지는 부분으로 써야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 구현을 시작하는 `main`입니다. 새 테스트는 수정 전 결과를 기록합니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 거래 표 · verify: `$G :xm-server:test --tests '*SequenceTransactionOrderTest'` → exit 0(`sequence.csv`와 역순·무작위 순 입력의 1·2번째 실행에서 거래가 손계산과 같고 규칙 4개)
- AC-2 (REQ-5): 실패 · verify: 위와 같음과 `$G :xm-server:test --tests '*RuleNodeRunEndpointTest'` → exit 0
- AC-3 (REQ-6, REQ-7): 메타 · verify: `$G :xm-server:test --tests '*SequenceTransactionOrderTest'` → exit 0(실행 뒤 입력 메타가 같고 `.sidx` 없음)
- AC-4 (REQ-8, REQ-9, REQ-10): 후보와 규칙 · verify: `$G :xm-server:test --tests '*SequenceCandidateTest'` → exit 0(순열·반복·짧은 최대·고정 시드 무작위 표의 규칙 집합이 완전 탐색 정답과 같음)
- AC-5 (REQ-4): 골든 · verify: `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden` → `xm-server/src/test/resources/golden/sequence/sequence.txt` 한 줄
- AC-6 (REQ-1): 전체 · verify: `$G build --rerun-tasks` → exit 0; `moai trailer-check main..HEAD` ok
- AC-7 (REQ-4): 사용자가 화면을 확인합니다 · verify: `sequence.csv`를 새로 추출해 처음 실행한 규칙이 4개이고, 다시 실행해도 같음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 18, `xm-core/src/main/java/xmminer/xmlib/{xmcompute/CXMGetSequenceTransaction,xmcompute/CXMColumnSort,xmtable/CXMDataQuerier}.java`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodesequencerule/{LSitemset,SeqPattern,SequenRule}.java`, `xm-server/src/test/**`, `xm-client/src/test/java/xmminer/xmclient/rest/RuleNodeFields.java`, `README.md`
- read-only: 그 밖의 `xm-core/**`, `xm-server/src/main/**`, `xmfiles/**`, 다른 골든
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

1. 이 SPEC을 문서 커밋으로 넣습니다.
2. 정렬 테스트를 먼저 넣고 레드를 기록합니다.
3. 순차 거래가 고객의 행을 시각으로 안정 정렬하고 `CXMColumnSort`를 지웁니다. 시각은 거래를 만들기 전에 한 번에 읽어 해석합니다(REQ-1~REQ-6).
4. 질의기가 늘 `.nidx`를 읽습니다(REQ-7).
5. 후보 테스트를 먼저 넣고 레드를 기록합니다.
6. 순차 전용 후보 생성(`join`은 그대로), 최대성, 포함 검사, 결론을 고칩니다(REQ-8~REQ-10).
7. 골든과 낡은 주석, README를 고칩니다.
8. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- 같은 데이터의 규칙이 이전 판보다 늘고 달라집니다.
- 반복 구매가 많은 데이터는 길이 한도 7에 걸려, 지금은 성공하던 실행이 실패로 바뀔 수 있습니다.
- 실행 시간이 늘어납니다(조사에서 작은 표본 기준 대략 1~2.4배, 더 큰 데이터는 재지 않음).
- 저장된 옛 규칙은 다시 실행하기 전까지 남습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 고객 행을 메모리에서 안정 정렬하고 질의기는 `sorted`를 무시 | 사용자 답(Interview Q1) | 기존 정렬 코드만 고침 |
| D-2 | 3항목 누락을 함께 고침 | 사용자 답(Interview Q2) | 후속 SPEC |
| D-3 | 같은 품목의 반복도 규칙으로 냄 | 사용자 답(Interview Q3) | 반복 제외 |
| D-4 | 짧은 최대 순차 누락을 함께 고침 | 사용자 답(Interview Q4) | 후속 SPEC |
| D-5 | `CXMColumnSort` 삭제, 옛 규칙은 그대로 두고 다시 실행 안내 | 리더 결정 | 파일 복원 |

## Interview

- Q1: 순차 규칙 오류를 xm-core와 골든까지 고칠까? → A: 고침 (Recommended)
- Q2: 3항목 이상 순차 누락 의심은? → A: 이번에 함께 확인
- Q3: 같은 품목을 다시 산 순서도 규칙으로 낼까? → A: 냄 (Recommended)
- Q4: 긴 규칙이 있으면 짧은 규칙이 사라지는 결함도 고칠까? → A: 함께 고침 (Recommended)

## Result

- 구현 head `aa01002`(base `91e3c33`).
- 레드 증거: 수정 전 코드에서 새 테스트 25건 중 10건 실패(감사 재현).
- 검사: 감사의 `build --rerun-tasks` exit 0(core 1, server 475, client 435, 실패·건너뜀 0), 바뀐 골든 `sequence/sequence.txt` 하나, `moai trailer-check` ok.
- 감사: 차단 없음. 별도 방식의 무작위 600건 대조에서 불일치 0. 구현의 변이 7개는 모두 실패(구현 보고).
- 남는 한계: 반복이 많은 데이터는 길이 한도 실패까지 오래 걸림(고객 2명 × 40건, 품목 12종에서 약 122초). Risks의 "1~2.4배"는 이 경우를 말하지 않음.
- AC-7 화면 확인: 사용자 답 "1~7번 all pass".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
