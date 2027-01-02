---
id: SPEC-20270102-episode-rule
title: "Episode Rule 노드 복원"
status: completed
branch: spec/episode-rule-20270102
revision: 1
created: 2027-01-02
approval: {by: user, at: 2027-01-02, basis: "2-승인함.", digest: "sha256:b362ce6d4c75145ceccad178ae76a7616113b7b1d4dd177d97ae7280003155de"}
---

# Episode Rule 노드 복원

## Intent

원본 XM-Miner의 README에는 시간 순서로 일어난 이벤트에서 자주 나오는 순서 패턴을 찾는 Episode Rule 노드가 있습니다. 그러나 공개된 레거시 소스와 릴리스에는 아이콘, 메뉴 정의, 읽기 코드 같은 조각만 있고 노드 구현이 없습니다. 시간 창 방식(WINEPI)의 순서 있는 규칙으로 이 노드를 새로 구현해 메뉴에 연결합니다.

## Docs

Draw > Add 메뉴, 노드 도구 모음, 빈 곳의 오른쪽 클릭 메뉴에서 Episode Rule을 추가합니다. 데이터 노드 사이에 연결하고 Properties에서 시간 필드, 이벤트 필드, 시간 창의 폭, 최소 빈도, 최소 신뢰도, 최대 길이를 정한 뒤 실행하면, 뒤의 데이터 노드에 규칙 표가 나옵니다.

예: 이벤트가 `(1,A) (2,B) (4,A) (5,C) (6,B)`이고 폭이 4이면 시간 창은 시작 -2부터 6까지 9개입니다. 최소 빈도 20%, 최소 신뢰도 60%의 결과는 세 행입니다.

| premise | consequent | support_num | support_per | confidence |
|---|---|---|---|---|
| C | B | 3 | 0.333333 | 0.750000 |
| A | B | 5 | 0.555556 | 0.714286 |
| A;C | B | 2 | 0.222222 | 0.666667 |

첫 행은 "C 다음에 B가 나온 창이 9개 중 3개이고, C가 나온 창의 75%에서 뒤에 B가 나온다"는 뜻입니다.

## Interview

- Q1: 원본에 구현이 없는데 Episode Rule은 어떤 규칙을 찾을까요? → A: 순서 있는 규칙(시간 창을 옮겨 가며 셈)입니다.
- Q2: 찾은 규칙을 화면 어디에서 볼까요? → A: 뒤에 연결한 데이터 노드에서 봅니다.
- Q3: 시각이나 이벤트 값이 빈 행이 있으면? → A: 실행을 멈추고 이유를 알립니다.
- Q4: 이 SPEC(approval_digest `sha256:b362ce6d4c75145ceccad178ae76a7616113b7b1d4dd177d97ae7280003155de`)을 승인할까요? → A: 승인함.

## Decisions

- D-1: 계산은 WINEPI의 직렬 에피소드 정의를 따릅니다(Mannila·Toivonen·Verkamo, "Discovery of Frequent Episodes in Event Sequences", 1997, 2~3장).
- D-2: 시간 창은 시작 `s`, 폭 `w`인 `[s, s+w)`입니다. `s`는 `첫 시각-w+1`부터 `마지막 시각`까지 1씩 움직이고, 창의 수는 `N = 마지막 시각-첫 시각+w`입니다.
- D-3: 시간 필드는 INTEGER 컬럼입니다. DATE 컬럼은 저장된 초 값으로 계산합니다. 폭은 양의 정수와 단위(초, 분, 시간, 일)로 넣고, 일반 정수 컬럼에서는 "초"가 값 1입니다.
- D-4: 에피소드는 순서가 있는 이벤트 목록이고 사이에 다른 이벤트가 있어도 됩니다. 앞 이벤트의 시각이 뒤보다 작아야 하며, 같은 시각끼리는 순서가 없습니다. 같은 이벤트의 반복(`A;A`)을 허용합니다.
- D-5: 빈도는 에피소드가 한 번 이상 나온 창의 수 `f`입니다. `f`가 `N × 최소 빈도(%) / 100`의 올림(최소 1) 이상이면 빈발입니다.
- D-6: 길이 2 이상의 빈발 에피소드를 모든 위치에서 앞(전제)과 뒤(결론)로 나눕니다. 신뢰도는 `f(전체)/f(전제)`입니다. 두 기준의 비교는 반올림하지 않은 값으로 합니다.
- D-7: 최대 길이는 2~8입니다. 기본값은 폭 10분, 최소 빈도 1%, 최소 신뢰도 60%, 최대 길이 5입니다.
- D-8: 결과는 뒤 데이터 노드의 일반 표입니다. 컬럼은 `premise`·`consequent`(STRING), `support_num`(INTEGER), `support_per`·`confidence`(REAL, 0~1, 소수 6자리)입니다. 이벤트는 `;`로 잇고, 이름에 `;`나 `"`가 있으면 따옴표로 감쌉니다.
- D-9: 결과 순서는 신뢰도 내림차순, 창 수 내림차순, 전체 길이, 전제, 결론입니다.
- D-10: 정렬되지 않은 입력은 읽은 뒤 시각으로 정렬합니다. 입력 파일과 입력 표의 내용은 바꾸지 않습니다.
- D-11: 입력 1,000,000행, 이벤트 종류 100,000, 창 2,147,483,647개, 후보 누계 200,000, 결과 100,000행을 넘으면 일부 결과를 쓰지 않고 이유를 알리며 실패합니다.
- D-12: 남아 있는 `CXMGetEpisodeTransaction`과 `getEpisodeTransaction`은 시각을 돌려주지 않고 창마다 표 전체를 다시 읽으므로 쓰지 않고 그대로 둡니다.
- D-13: 메타 읽기·쓰기, 임시 파일 교체, 출력이 입력의 원본 데이터인지 보는 검사는 Column Compute에서 공용 클래스로 옮겨 함께 씁니다. 같은 안전 검사를 두 벌 두지 않습니다.

## Non-goals

- 순서 없는(병렬) 에피소드, MINEPI, 전제와 결론의 창 폭을 따로 두는 규칙
- 사용자나 세션별로 나눈 계산
- 실수·문자열 시각, 같은 시각의 행 순서를 이벤트 순서로 쓰기
- Show Rule 메뉴로 보기, Sequence Rule의 변경
- 쓰지 않는 레거시 에피소드 코드의 수정과 삭제

## Requirements

- REQ-1: 메뉴, 노드 도구 모음, 빈 곳의 오른쪽 클릭 메뉴는 Sequence Rule 바로 뒤에 Episode Rule을 보여야 한다(shall).
- REQ-2: When 사용자가 확인을 누르면, 노드는 설정을 저장해 다시 열 때 그대로 보여야 한다(shall).
- REQ-3 (REQ-2): IF 설정이 규칙에 맞지 않으면, THEN 대화상자는 이유를 알리고 저장하지 않아야 한다(shall).
- REQ-4: When 노드를 실행하면, 노드는 D-1~D-9대로 찾은 규칙을 뒤 데이터 노드의 표로 만들어야 한다(shall).
- REQ-5 (REQ-4): IF 시각이나 이벤트가 비었거나 시각이 정수가 아니면, THEN 노드는 이전 결과를 남긴 채 이유를 알리고 실패해야 한다(shall).
- REQ-6 (REQ-4): IF D-11의 한도를 넘거나, 입력 컬럼 구성이 저장 때와 다르거나, 쓰기에 실패하면, THEN 노드는 이전 결과를 남긴 채 이유를 알리고 실패해야 한다(shall).
- REQ-7: When 사용자가 실행을 중지하면, 노드는 계산 중에도 멈추고 이전 결과를 바꾸지 않아야 한다(shall). · failure: none — 쓰기가 끝나기 전에는 결과 파일을 바꾸지 않습니다
- REQ-8: IF 출력 노드가 입력의 원본 데이터를 가지고 있으면, THEN 노드는 아무 파일도 바꾸지 않고 열기·저장·실행을 거절해야 한다(shall).
- REQ-9: 결과 표는 규칙이 없을 때도 데이터 노드에서 열리고, 뒤에 연결한 다른 노드에서 행과 컬럼이 맞게 읽혀야 한다(shall).
- REQ-10: When 프로젝트를 저장하고 다시 열면, 노드와 설정은 그대로 있어야 한다(shall). · failure: none — 열기 실패 처리는 기존 동작을 따릅니다
- REQ-11: 새 화면 문구는 선택한 실행 언어(영문·한글)로 보여야 한다(shall).
- REQ-12: 기존 노드(Column Compute 포함)의 동작과 이전 저장본 열기는 바뀌지 않아야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`입니다. 새 테스트는 구현 전 실패를 기록합니다.

- AC-1 (REQ-4): Docs의 예와 같은 시각·반복 이벤트·창 경계·결과 순서가 맞고, 고정 시드 무작위 입력의 결과가 창을 하나씩 센 계산과 같음 · verify: `$G :xm-server:test --tests '*EpisodeMinerTest'` → exit 0
- AC-2 (REQ-6, REQ-7): 행, 종류, 창, 후보, 결과의 한도에서 실패하고 계산 중에 중지됨 · verify: AC-1과 같은 명령 → exit 0
- AC-3 (REQ-2, REQ-4): 결과 표와 메타가 D-8대로이고, 설정이 남으며, 섞인 순서의 입력도 결과가 같고 입력 파일이 그대로임 · verify: `$G :xm-server:test --tests 'xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule.EpisodeRuleNodeTest'` → exit 0
- AC-4 (REQ-5, REQ-6, REQ-7, REQ-8): 빈 값, 정수가 아닌 시각, 컬럼 변경, 쓰기 실패, 중지에서 이전 결과가 남고, 출력이 입력의 원본 데이터이면 파일이 하나도 바뀌지 않음 · verify: AC-3과 같은 명령 → exit 0
- AC-5 (REQ-9): DATE 컬럼과 Column Select·Sampling 뒤의 입력을 맞게 읽고, 데이터 표·Data Query·Column Select가 결과를 맞게 읽음 · verify: AC-3과 같은 명령 → exit 0
- AC-6 (REQ-2, REQ-3, REQ-4, REQ-7): REST에서 잘못된 입력 400, 잠금 409, 실행 202, 중지와 진행 값이 맞음 · verify: `$G :xm-server:test --tests '*EpisodeRuleEndpointTest'` → exit 0
- AC-7 (REQ-2, REQ-3, REQ-5, REQ-6, REQ-7, REQ-9): 대화상자의 확인·취소·오류와 실행 실패·중지가 맞고, 규칙 0개의 표가 열리며, 컬럼 이름을 HTML로 그리지 않음 · verify: `$G :xm-client:test --tests '*EpisodeRule*'` → exit 0
- AC-8 (REQ-10, REQ-12): 노드가 든 프로젝트를 저장하고 다시 열며 이전 저장본도 열림 · verify: `$G :xm-client:test --tests '*ProjectStreamFilterTest' --tests '*ProjectSaveContentTest' --tests '*SavedProjectCompatTest'` → exit 0
- AC-9 (REQ-11): 두 언어의 문구와 연결 안내가 규칙을 지킴 · verify: `$G :xm-client:test --tests '*XMTextTest' --tests '*MNodeLanguageTest' --tests '*XMNodeConnectionGuardTest'` → exit 0
- AC-10 (REQ-1): 세 메뉴에서 Sequence Rule 바로 뒤에 있음 · verify: `$G :xm-client:test --tests '*EpisodeRuleMenuTest' --tests '*ColumnComputeMenuTest'` → exit 0
- AC-11 (REQ-12): 공용 클래스로 옮긴 뒤 Column Compute의 동작이 같음 · verify: `$G :xm-server:test --tests '*ColumnCompute*' --tests '*ComputeFormulaTest'` → exit 0
- AC-12 (REQ-12): 전체 통과, `xm-core`와 기존 골든 무변경 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code 58caec2 -- xm-core xm-server/src/test/resources` → exit 0
- AC-13 (REQ-1, REQ-2, REQ-4, REQ-5, REQ-7, REQ-10, REQ-11): 사용자가 `log.csv`로 두 언어의 메뉴, 설정 창, 실행, 결과 표, 저장 후 다시 열기를 확인 · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/arcfile/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmdnode/xmdnodecolumncompute/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodeepisoderule/**`, `xm-server/src/test/java/**`, `xm-client/src/main/java/xmminer/xmclient/XMMinerFrame.java`, `xm-client/src/main/java/xmminer/xmclient/XMText*.java`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/XMMNode.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeepisoderule/**`, `xm-client/src/main/java/xmminer/xmclient/xmlib/XMCORBATable.java`, `xm-client/src/main/resources/xmminer/xmclient/project-classes-data.txt`, `xm-client/src/test/java/**`
- read-only: `xm-core/**`, `xmfiles/**`, `xm-server/src/test/resources/**`, `xm-client/src/test/resources/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다. 1단계는 동작을 바꾸지 않으므로 기존 테스트가 기준입니다.

1. Column Compute의 파일 처리와 안전 검사를 공용 패키지 `arcfile`로 옮깁니다. Column Compute 감사에서 남은 작은 지적 두 가지(이름 길이 안내 문구, 테스트가 없는 두 검사)도 여기서 보완합니다.
2. 계산기 `EpisodeMiner`. 파일을 모르는 순수 계산이며 한도와 중지를 포함합니다. 한도에서 걸리는 시간을 재고 기록합니다.
3. 서버 노드 `XMBMNodeEpisodeRule`. 설정 저장, 읽기와 정렬, 실행, 교체, 거절.
4. REST 계약과 컨트롤러. 형태는 Column Compute를 따릅니다.
5. 클라이언트 프록시, 노드, 설정 창, 두 언어의 문구.
6. 규칙 0개의 데이터 창. 실패 테스트가 실제로 실패할 때만 `XMCORBATable`을 고칩니다.
7. 프로젝트 저장 허용 목록.
8. 메뉴 세 곳에 추가. 마지막에 합니다.
9. README, 전체 빌드, Result, 독립 감사, 사용자 화면 확인.

## Risks

- 최소 빈도가 낮거나 창이 넓으면 규칙이 급히 늘어 한도로 실패할 수 있습니다. `log.csv`(100행)에서도 30분·1%이면 약 6만 개입니다. 안내에 빈도를 높이거나 창을 줄이라고 적습니다.
- `log.csv`의 시각은 분 단위입니다. 같은 분의 이벤트는 순서로 세지 않으며 README에 적습니다.
- 여러 사용자의 기록이 섞인 입력은 한 줄로 이어진 이벤트로 봅니다.
- 1단계는 감사를 마친 Column Compute 코드를 옮깁니다. AC-11과 독립 감사로 확인합니다.
- 결과 파일을 한 번에 바꿀 수는 없습니다. 바꾸는 도중 앱이 죽으면 섞일 수 있고, 다시 실행하면 복구됩니다.
- 이 노드가 든 프로젝트는 이전 버전의 앱에서 열리지 않습니다.
- DB 노드의 DATE 값은 실제 Oracle로 확인하지 못했습니다.

## Result

검증 대상은 `ce0fef0`입니다. `./gradlew --no-daemon build --rerun-tasks`는 exit 0이고, 테스트 결과 XML 합계는 1403개(`xm-client` 746, `xm-core` 11, `xm-server` 646), 실패·오류·건너뜀 0입니다. AC-1~AC-11의 테스트는 모두 이 빌드에 들어 있습니다. 그 뒤에는 네 파일의 띄어쓰기와 이 문서만 바꿨습니다.

- AC-1: met — `EpisodeMinerTest` 17개 통과. 고정 시드 무작위 입력 20,000개가 창을 하나씩 센 결과와 같습니다.
- AC-2: met — AC-1과 같은 테스트 클래스.
- AC-3: met — 서버 `EpisodeRuleNodeTest` 23개 통과.
- AC-4: met — AC-3과 같은 테스트 클래스.
- AC-5: met — AC-3과 같은 테스트 클래스.
- AC-6: met — `EpisodeRuleEndpointTest` 9개 통과.
- AC-7: met — 구현 에이전트가 `ce0fef0`에서 실행, 33개 통과.
- AC-8: met — 구현 에이전트가 `ce0fef0`에서 실행, 36개 통과.
- AC-9: met — 구현 에이전트가 `ce0fef0`에서 실행, 78개 통과.
- AC-10: met — 구현 에이전트가 `ce0fef0`에서 실행, 12개 통과.
- AC-11: met — `ColumnComputeNodeTest` 49개, `ColumnComputeEndpointTest` 9개, `ComputeFormulaTest` 16개 통과.
- AC-12: met — 위 빌드 exit 0, `git diff --exit-code 58caec2 -- xm-core xm-server/src/test/resources` exit 0.
- AC-13: met — 2027-01-02 사용자가 `bd1e0a2`에서 안내한 8개 항목(메뉴 위치, Docs의 예, 잘못된 설정, `log.csv`의 207행, 규칙 0개, 빈 값, 중지, 저장 후 다시 열기와 영문 화면)을 모두 pass로 답했습니다. 207행은 앱과 별개인 스크립트로 계산한 값과 같습니다.

독립 감사(`bd1e0a2`)에서 막는 지적은 없었습니다. 그 뒤에는 `README.md`와 이 문서만 바꿨습니다.

계산 시간은 구현 에이전트가 무작위 이벤트 1,000,000행, 폭 1000, 최대 힙 512MB로 쟀습니다. 이벤트 447종·길이 2는 1.9초, 20종·길이 4는 26.2초, 거의 모든 조합이 빈발하는 7종·길이 6은 73.4초였습니다. 계산 중에 진행 값이 오르고 중지할 수 있어 D-11의 한도는 그대로 두었습니다.

구현하며 정한 동작입니다.

- 설정을 바꿔 저장하면 이 노드의 이전 결과 파일을 지웁니다. 바뀐 것이 없으면 그대로 둡니다.
- 규칙 0개의 표는 데이터 노드에서 열려서 `XMCORBATable`은 고치지 않았습니다.
- 1단계에서 Column Compute의 이름 길이 안내 문구와 테스트가 없던 두 검사를 보완했습니다.

남는 한계입니다.

- 실행에 실패하면 이유 안내 뒤에 기존 프레임의 실행 오류 안내가 한 번 더 뜹니다.
- 서버가 끝나는 순간에 중지하거나 진행 창을 닫으면, 결과가 기록되었는데도 노드가 "실행 안 함"으로 남을 수 있습니다.
- 진행 창을 닫은 직후 다시 실행하면 앞 실행이 끝날 때까지 거절될 수 있습니다.
- 다른 노드가 만든 표를 가진 데이터 노드를 출력으로 연결하면 그 표가 이 노드의 결과로 바뀝니다. 입력 데이터는 잃지 않습니다.
- DB 노드는 DATE 값을 초가 아닌 문자열로 저장하므로, 그 컬럼을 시간 필드로 쓰면 "정수가 아닌 시각"으로 실패할 것으로 보입니다. 코드와 같은 모양의 표로만 확인했고 실제 Oracle로는 확인하지 못했습니다.
- 이벤트 이름이 길어 결과 한 행이 16,383바이트를 넘으면 실패하지만, 안내에 이 원인이 적혀 있지 않습니다.
- 문자로 바꿀 수 없는 바이트가 든 이벤트 이름은 서로 달라도 같은 이벤트로 셉니다. 현재 파일 추출이 쓰는 데이터에서는 생기지 않습니다.
- 행 색인이 메타의 행 수보다 길면 실행이 실패합니다. Partitioning을 REST로 직접 불러 일부 행만 나눌 때만 생기고, Column Compute도 같습니다.
- 테스트가 지키지 않는 부분이 있습니다: 실행 때 저장된 설정의 재검사, 이전 결과가 없는 첫 실행의 되돌리기, 결과 한도의 정확한 경계(100,000과 100,001), 후보 가지치기.
