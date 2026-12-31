---
id: SPEC-20261231-ui-language-m-nodes
title: "마이닝 노드 창의 화면 언어 통일"
status: completed
branch: spec/ui-language-m-nodes-20261231
revision: 1
created: 2026-12-31
approval: {by: user, at: 2026-12-31, basis: "승인 (Recommended)", digest: "sha256:c151ebf27535d361f5643293f8ed2f2ab233d5386cedb9be0dff890060e48d64"}
---

# 마이닝 노드 창의 화면 언어 통일

## Intent

마이닝(M) 노드 5종(회귀, 인공신경망, 연관규칙, 순차패턴, C4.5)의 창과 안내 문구에는 언어와 관계없이 한글과 영문이 섞여 있습니다. 이 창들의 문구를 실행 언어로 통일합니다. 3단계의 앞부분(3a)이며 서버가 만드는 문구는 다음 SPEC(3b)에서 다룹니다.

## Docs

`--args=ko`이면 마이닝 노드의 설정·진행·결과·트리·규칙 창이 한글로, 그 밖에는 영문으로 보입니다. 결과 테이블에 저장되는 문구와 매개변수명은 영문입니다.

## Interview

- Q1: 3단계를 나눌까? → A: 3a(M 노드 창)와 3b(서버 문구)로 나눕니다.
- Q2: 결과 테이블에 저장되는 문구(`Default class`, `is unknown`, `Premise`·`Consequent`·`Error` 등)는? → A: 영문 그대로 둡니다.
- Q3: 매개변수명·값·통계 기호·수식(MINOBS, CF, SUBSET, GAIN, GAINRATIO, SIGTEST, TRUE/FALSE, TID, df, SS 등)은? → A: 영문으로 두고, 설명 문구와 변환함수 이름은 번역하며, 오타 `REDUNNDANCY`는 `REDUNDANCY`로 고칩니다.
- Q4: 약어·고유명은? → A: C4.5, DB, SQL, CSV, Oracle, XM-Miner, URL, ID, KB, X·Y, PNG·SVG·PDF는 영문입니다.

## Decisions

- D-1: 문구는 `XMText`에 `mnode.*` 키로 둡니다. 지금 영문인 문자열은 En 번들에 글자 그대로 옮깁니다.
- D-2: 값으로 비교하거나 저장하는 문자열(`NO INPUT DATA`·`NO OUTPUT DATA` 상수, `<NONE>`, `Y`·`X`, `TRUE`·`FALSE`, `NeuralTableModel.CATEGORIES`, 모델 이름 기본값)은 그대로 두고 화면 표시만 번역합니다.
- D-3: 직렬화 클래스(`XMMNodeRegression`은 `serialVersionUID` 없음)는 메서드 본문만 바꾸고 private가 아닌 멤버나 새 static 초기화를 더하지 않습니다.
- D-4: 사용자·파일 문자열을 넣는 문구는 치환 자리로 시작하지 않습니다.

## Non-goals

- 서버가 만드는 문구와 언어 전달(3b)
- 결과 테이블에 저장되는 문구의 번역
- Column Compute·Episode Rule 메뉴(별도 SPEC)

## Requirements

- REQ-1: M 노드의 안내·설정·진행 창은 선택한 언어의 문구만 보여야 한다(shall). 서버가 보낸 문구와 결과 테이블의 문구는 제외합니다.
- REQ-2: M 노드의 결과·트리·규칙 창(메뉴 포함)은 선택한 언어의 문구만 보여야 한다(shall). 서버가 보낸 문구와 결과 테이블의 문구는 제외합니다.
- REQ-3: 언어를 바꿔도 모델 값, 저장 메타, 결과 파일 내용은 그대로여야 한다(shall).
- REQ-4: 두 언어에서 고정 크기 컴포넌트의 글자는 잘리지 않아야 한다(shall).
- REQ-5: 기존 저장 프로젝트는 그대로 열려야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `C`는 `xm-client/src/main/java/xmminer/xmclient`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-1, REQ-2): En·Ko 키가 같고, En에 한글이 없고, Ko의 영문뿐인 값은 허용 용어뿐이며, 치환 자리로 시작하는 문구가 없음 · verify: `$G :xm-client:test --tests '*XMTextTest'` → exit 0
- AC-2 (REQ-1, REQ-2, REQ-3, REQ-4): M 노드 안내, 표 머리글, 콤보 표시가 선택 언어이고 모델 값은 그대로이며 고정 폭이 글자 폭 이상 · verify: `$G :xm-client:test --tests '*MNodeLanguageTest' --tests '*RuleNode*' --tests '*RegressionNode*' --tests '*C45*' --tests '*Neural*' --tests '*XMDialogLegacySizeTest' --tests '*ProgressDialogSizeTest'` → exit 0
- AC-3 (REQ-1, REQ-2): M 노드에 한글 리터럴이 남지 않음 · verify: `/usr/bin/grep -rnaP '"[^"]*[가-힣][^"]*"' C/xmgraph/xmmnode | /usr/bin/grep -avP ':\d+:\s*(//|\*|/\*)|System\.(out|err)\.print'` → 0줄
- AC-4 (REQ-1, REQ-2): 대표 영문 문구와 메뉴 하드코딩이 남지 않음 · verify: `/usr/bin/grep -rnaE '"(Initialization Error|No (input|output) node is connected\.|Cannot (get|save|read)[^"]*|Data was not prepared\.|Error: while[^"]*|Decision Tree[^"]*|The decision tree[^"]*|Output node is not defined\.|Variables?[^"]*not specified\.|Select Series|Estimated B|Analysis of Variance|Regression Result|Description|Data|Starting \.\.\.|File|Print\.\.\.|Close)"' C/xmgraph/xmmnode | /usr/bin/grep -avP ':\d+:\s*//|System\.(out|err)\.print'` → 0줄
- AC-5 (REQ-5): 옛 저장본이 열림 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest'` → exit 0
- AC-6 (REQ-3): 전체 통과, 서버·계약·core 무변경 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code 4feaaa4 -- xm-server xm-api xm-core` → exit 0
- AC-7 (REQ-1, REQ-2, REQ-4): 사용자가 두 언어로 M 노드 5종 창, 진행 창, 결과·트리·규칙 창을 확인 · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-client/src/main/java/xmminer/xmclient/XMText_En.java`, `xm-client/src/main/java/xmminer/xmclient/XMText_Ko.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/**`, `xm-client/src/test/**`
- read-only: `xm-server/**`, `xm-api/**`, `xm-core/**`, `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다.

1. `MNodeLanguageTest`를 더하고 `RuleNodeRunFailureTest`의 혼합 문구 단언을 맞춥니다.
2. M 노드 클래스 5개의 안내 문구를 옮깁니다.
3. 회귀 창 3개를 옮깁니다.
4. 인공신경망 창, 표 모델, 진행 창을 옮깁니다.
5. 연관규칙·순차패턴 창을 옮깁니다.
6. C4.5 설정 창, 표 모델, 트리 창을 옮깁니다.
7. 잘림을 고치고, 전체 빌드, 감사, 화면 확인, Result.

## Risks

- 서버가 만드는 진행 설명과 오류 문구는 3b까지 영문 또는 한글로 남습니다.
- 대부분의 창이 크기를 바꿀 수 없고 headless에서 만들 수 없어 잘림은 화면 확인이 필요합니다(AC-7).

## Result

- AC-1: met — 구현 에이전트가 `dfd9112`에서 AC-1 명령을 실행해 exit 0.
- AC-2: met — 구현 에이전트가 `dfd9112`에서 AC-2 명령을 실행해 exit 0.
- AC-3: met — 검색 결과 0줄. `cad7a87`에서도 다시 실행해 0줄.
- AC-4: met — 처음 명령은 콘솔 로그(`System.out.println`) 3줄에 걸렸습니다. 2026-12-31 사용자가 '로그 제외 추가'를 골라 명령을 고쳤고(`cad7a87`), 고친 명령은 0줄.
- AC-5: met — 구현 에이전트가 `dfd9112`에서 `SavedProjectCompatTest`를 실행해 exit 0.
- AC-6: met — 부모 세션이 `cad7a87`에서 `build --rerun-tasks` exit 0, `git diff --exit-code 4feaaa4 -- xm-server xm-api xm-core` exit 0. 테스트 XML 결과에서 직접 센 개수는 `xm-client` 652개, 전체 1,172개(`xm-core` 11, `xm-server` 509 포함)이며 실패·오류·건너뜀은 0입니다.
- AC-7: met — 2026-12-31 사용자가 두 언어 화면을 확인해 모두 pass.

구현 중 정한 것:

- 좁은 고정 폭을 넓혔습니다(`e158028`): 연관규칙·순차패턴 설정 창의 라벨, C4.5의 테스트 체크박스와 컬럼 표 열, 인공신경망 표의 `사용(X)` 열.
- C4.5 설정 창의 `REDUNNDANCY`는 화면 라벨만 `REDUNDANCY`로 고쳤습니다.
- 한글 표기를 정리했습니다: 데이타→데이터, 칼럼→컬럼, 생성 되엇습니다→생성되었습니다, 트랙잭션→트랜잭션, 모델 명→모델 이름.
- `XMTextTest`의 한글 문구 허용 목록에 `%d`, `V1.0`, `B`, `N`을 더했습니다.

남은 것:

- `mnode.needPositive` 안내("0이상의 정수를 입력하세요", "Enter an integer of 0 or more.")가 실제 검사와 다릅니다. 최소 지지도 단위가 '개'일 때 `xmmnodeassociationrule/assoInputDialog.java` 611행과 `xmmnodesequencerule/seqInputDialog.java` 531행은 `min_sup <= 0f`이면 안내를 띄우므로 0은 거부합니다. 값은 `Float.parseFloat`로 읽고(각 606행, 526행) 이 검사에는 정수 여부 조건이 없습니다. 이번 변경에서는 고치지 않았습니다.
- 서버가 만드는 문구와 언어 전달은 3b에서 다룹니다.
- `moai check affected`: not_run.
- 인공신경망 표의 `데이터 타입` 열(120→100)과 `변환함수` 열(150→130)은 좁아졌습니다. 셀 글자가 잘리는지는 화면 확인 대상입니다.

독립 감사(`72e5393`, base `4feaaa4`): 차단 결함 없음, AC-1~AC-6 재실행 통과. 비차단으로 남긴 것은 허용 목록의 `B`·`N`에 단어 경계가 없는 점, `TreeDLG`의 인쇄 작업 이름이 옛 제품명인 점(기존), 새 테스트의 수정 전 실패 출력을 옮기지 않은 점입니다.
