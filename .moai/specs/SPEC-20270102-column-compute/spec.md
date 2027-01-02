---
id: SPEC-20270102-column-compute
title: "Column Compute 노드 복원"
status: completed
branch: spec/column-compute-20270102
revision: 1
created: 2027-01-02
approval: {by: user, at: 2027-01-02, basis: "승인 (Recommended)", digest: "sha256:a8b9b61e580e29510ba734bb6fb7ee7e2a0c24b801b728292a1cddb9983bd701"}
---

# Column Compute 노드 복원

## Intent

원본 XM-Miner의 README와 화면에는 기존 컬럼으로 새 컬럼을 계산하는 Column Compute 노드가 있습니다. 그러나 공개된 레거시 소스와 릴리스 1.0·1.5에는 아이콘, 메뉴 정의, 메타 관리 클래스 같은 조각만 있고 노드 구현이 없어, 지금 앱에서는 쓸 수 없습니다. 원본 설정 창 화면을 기준으로 이 노드를 새로 구현해 메뉴에 연결합니다.

## Docs

Draw > Add 메뉴, 노드 도구 모음, 빈 곳의 오른쪽 클릭 메뉴에서 Column Compute(한글: 컬럼 생성)를 추가합니다. 데이터 노드 사이에 연결하고 Properties에서 새 컬럼 이름과 수식을 입력한 뒤 실행하면, 입력 표의 모든 컬럼에 새 컬럼이 더해진 표가 나옵니다.

예: 이름 `new_age`, 수식 `(age*3)`. 수식에는 `+ - * /`, 괄호, 컬럼 이름이나 별칭(`C0`, `C1`, …), 함수 20개(`abs`, `log`, `max`, `pow`, `sqrt` 등)를 씁니다. 공백이나 연산자가 든 컬럼 이름은 `[컬럼 이름]`으로 씁니다. 계산할 수 없는 행은 빈 셀이 됩니다.

## Interview

- Q1: 원본에 구현이 없는데 어떻게 진행할까요? → A: 레거시 저장소(github.com/wall72/XM-Miner)를 참조해서 다시 봅니다. 확인 결과 전체 이력과 두 릴리스에 구현은 없고, README 화면 이미지에 원본 설정 창이 있습니다.
- Q2: 새 컬럼의 값은 어떻게 정의할까요? → A: 수식을 입력합니다.
- Q3: 계산할 수 없는 행은? → A: 그 행만 빈 셀로 둡니다.
- Q4: 문자(STRING) 컬럼도 수식에 쓸 수 있게 할까요? → A: 허용합니다.
- Q5: 이 SPEC(approval_digest `sha256:a8b9b61e580e29510ba734bb6fb7ee7e2a0c24b801b728292a1cddb9983bd701`)을 승인할까요? → A: 승인 (Recommended)

## Decisions

- D-1: 출력은 입력 컬럼 전체에 새 컬럼을 마지막으로 더한 일반 표입니다. 레거시의 `NEW_COLUMN_LIST`·`new_<arc>` 형식은 읽기 코드에 결함이 있어 쓰지 않습니다(`CXMNewDataQuerier`가 `"new_" + 번호`를 정수로 읽음).
- D-2: 남아 있는 `CXMColumnComputeMetaDataManager`, `CXMColumnComputeRunMetaDataReader`, `CXMComputeDataSaver`는 쓰지 않고 그대로 둡니다. `XMDNodeColumnComputeTableModel`만 다시 씁니다.
- D-3: 노드 하나는 새 컬럼 하나를 만듭니다. 더 필요하면 노드를 이어 붙입니다.
- D-4: 수식은 서버의 전용 파서로만 계산합니다. 스크립트 엔진과 리플렉션은 쓰지 않습니다.
- D-5: 문법은 이항 `+ - * /`(왼쪽 결합, `* /`가 먼저), 단항 부호, 괄호, 소수점·지수 상수, 함수 호출입니다. 함수는 `function.meta`의 20개와 그 인수 개수로 고정합니다.
- D-6: 이름은 실제 컬럼 이름, `C0`부터의 별칭 순으로 찾고, 바로 뒤에 `(`가 오면 함수로 봅니다. 글자·숫자·`_`로만 되고 숫자로 시작하지 않는 이름은 그대로, 그 밖의 이름은 `[이름]`으로 씁니다.
- D-7: 수식은 1,024자, 중첩 64단계까지입니다.
- D-8: 빈 셀, 숫자로 읽히지 않는 값, 0으로 나누기, 계산 중간이나 결과의 NaN·무한대는 그 행의 새 컬럼을 빈 셀로 만듭니다.
- D-9: STRING 컬럼은 셀마다 숫자로 읽습니다. DATE 컬럼은 저장된 숫자 값(초)으로 계산합니다.
- D-10: 새 컬럼의 타입은 REAL이고 값은 `Double.toString` 표기입니다. `random()`은 행과 실행마다 새 값입니다.
- D-11: 새 컬럼 이름은 필수이고, 기존 컬럼과 같은 이름, `[ ] ^`, 제어 문자, 앞뒤 공백, 메타 예약 키는 거절합니다.
- D-12: 대화상자는 원본 화면의 구성(이름, 컬럼 표, 연산자·함수 단추, 수식 초기화, 수식 영역, 확인·취소)을 따릅니다. 제목은 "New Column (Column Compute)"와 "새 컬럼 생성"입니다.

## Non-goals

- Episode Rule(다음 SPEC)
- 요약 컬럼(합계·평균처럼 여러 행을 묶는 계산), 조건식, 문자열·날짜 함수
- `NEW_COLUMN_LIST` 읽기 코드의 결함 수정과 쓰지 않는 레거시 클래스의 삭제
- 빈 셀이 있는 컬럼을 읽는 통계와 회귀의 동작 변경

## Requirements

- REQ-1: 메뉴, 노드 도구 모음, 빈 곳의 오른쪽 클릭 메뉴는 Sampling과 Column Select 사이에 Column Compute를 보여야 한다(shall).
- REQ-2: When 사용자가 확인을 누르면, 노드는 새 컬럼 이름과 수식을 저장해 다시 열 때 그대로 보여야 한다(shall).
- REQ-3 (REQ-2): IF 이름이나 수식이 규칙에 맞지 않으면, THEN 대화상자는 이유(수식은 위치 포함)를 알리고 저장하지 않아야 한다(shall).
- REQ-4: When 노드를 실행하면, 노드는 입력 표의 모든 행과 컬럼에 계산한 새 컬럼을 더한 표를 만들어야 한다(shall).
- REQ-5 (REQ-4): IF 한 행을 계산할 수 없으면, THEN 노드는 그 행의 새 컬럼을 빈 셀로 두고 계속해야 한다(shall).
- REQ-6 (REQ-4): IF 입력 컬럼 구성이 저장 때와 다르거나, 한 행이 저장 형식의 한계(16,383바이트)를 넘거나, 쓰기에 실패하면, THEN 노드는 이전 결과를 남긴 채 실행 실패를 알려야 한다(shall).
- REQ-7: When 사용자가 실행을 중지하면, 노드는 이전 결과를 바꾸지 않고 끝내야 한다(shall). · failure: none — 쓰기가 끝나기 전에는 결과 파일을 바꾸지 않습니다
- REQ-8: 결과 표는 데이터 노드와 뒤에 연결한 다른 노드에서 행과 컬럼이 맞게 읽혀야 한다(shall).
- REQ-9: 수식 계산은 정해진 문법과 함수만 실행해야 한다(shall).
- REQ-10: When 프로젝트를 저장하고 다시 열면, 노드와 설정은 그대로 있어야 한다(shall). · failure: none — 열기 실패 처리는 기존 동작을 따릅니다
- REQ-11: 새 화면 문구는 선택한 실행 언어(영문·한글)로 보여야 한다(shall).
- REQ-12: 기존 노드의 동작과 이전 저장본 열기는 바뀌지 않아야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`입니다. 새 테스트는 구현 전 실패를 기록합니다.

- AC-1 (REQ-3, REQ-9): 우선순위, 단항 부호, 함수 20개와 인수 개수(`function.meta`와 일치), 컬럼 이름·`[이름]`·별칭, 길이·중첩 한도, 오류 위치가 D-5~D-8대로임 · verify: `$G :xm-server:test --tests '*ComputeFormulaTest'` → exit 0
- AC-2 (REQ-2, REQ-4): 결과 값과 메타가 맞고, 재편집 때 이름과 수식이 남으며, 열기만으로는 파일이 바뀌지 않음 · verify: `$G :xm-server:test --tests 'xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.ColumnComputeNodeTest'` → exit 0
- AC-3 (REQ-5, REQ-6, REQ-7): 빈 셀, 숫자가 아닌 값, 0으로 나누기, 입력 0행, 컬럼 구성 변경, 행 길이 초과, 쓰기 실패, 중지가 규칙대로이고 이전 결과가 남음 · verify: AC-2와 같은 명령 → exit 0
- AC-4 (REQ-8): 데이터 표, 샘플링, 분할, 컬럼 선택, 질의, 회귀, C4.5, 신경망, 이 노드 두 개를 이은 경우에 행과 컬럼이 맞음 · verify: AC-2와 같은 명령 → exit 0
- AC-5 (REQ-2, REQ-3, REQ-4, REQ-7): REST에서 잘못된 입력 400, 잠금 409, 실행 202, 중지와 진행 값이 맞음 · verify: `$G :xm-server:test --tests '*ColumnComputeEndpointTest'` → exit 0
- AC-6 (REQ-2, REQ-3, REQ-4, REQ-6, REQ-7): 클라이언트 결과가 서버 직접 호출과 같고, 대화상자의 확인·취소·오류와 실행 실패·중지가 맞게 처리됨 · verify: `$G :xm-client:test --tests '*ColumnCompute*'` → exit 0
- AC-7 (REQ-10, REQ-12): 노드가 든 프로젝트를 저장하고 다시 열며 이전 저장본도 열림 · verify: `$G :xm-client:test --tests '*ProjectStreamFilterTest' --tests '*ProjectSaveContentTest' --tests '*SavedProjectCompatTest'` → exit 0
- AC-8 (REQ-11): 두 언어의 문구, 연결 안내, 진행 창 규칙을 지킴 · verify: `$G :xm-client:test --tests '*XMTextTest' --tests '*DNodeLanguageTest' --tests '*XMNodeConnectionGuardTest' --tests '*ProgressDialogSizeTest'` → exit 0
- AC-9 (REQ-1): 세 메뉴에서 Sampling과 Column Select 사이에 있음 · verify: `$G :xm-client:test --tests '*ColumnComputeMenuTest'` → exit 0
- AC-10 (REQ-9): 스크립트 엔진과 리플렉션을 쓰지 않음 · verify: `/usr/bin/grep -raE -e ScriptEngine -e java.lang.reflect -e Method.invoke -e Class.forName xm-server/src/main/java/xmminer/xmserver/xmgraph/xmdnode/xmdnodecolumncompute` → 0줄(폴더가 있어야 함)
- AC-11 (REQ-12): 전체 통과, `xm-core`와 기존 골든 무변경 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code 32f44bf -- xm-core xm-server/src/test/resources` → exit 0
- AC-12 (REQ-1, REQ-2, REQ-4, REQ-7, REQ-10, REQ-11): 사용자가 두 언어로 메뉴, 설정 창 배치, 단추와 컬럼 삽입, 실행과 중지, 결과 표, 저장 후 다시 열기를 확인 · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmdnode/xmdnodecolumncompute/**`, `xm-server/src/test/java/**`, `xm-client/src/main/java/xmminer/xmclient/XMMinerFrame.java`, `xm-client/src/main/java/xmminer/xmclient/XMText*.java`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/XMDNode.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode/xmdnodecolumncompute/**`, `xm-client/src/main/resources/xmminer/xmclient/project-classes-data.txt`, `xm-client/src/test/java/**`
- read-only: `xm-core/**`, `xmfiles/**`, `xm-server/src/test/resources/**`, `xm-client/src/test/resources/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다.

1. 수식 계산기 `ComputeFormula`. 오류는 코드와 위치로 돌려줍니다.
2. 서버 노드 `XMBDNodeColumnCompute`. 설정 저장, 실행, 중지. 임시 파일에 쓰고 크기를 검사한 뒤 바꿉니다.
3. REST 계약과 컨트롤러. 실행·상태·중지·진행은 Sampling 컨트롤러의 형태를 따릅니다.
4. 클라이언트 프록시 `RemoteDNodeColumnCompute`.
5. 화면 문구, 노드, 대화상자, 진행 창, `XMDNode.Create` 분기.
6. 프로젝트 저장 허용 목록.
7. 메뉴 세 곳에 추가. 동작하지 않는 메뉴가 보이지 않도록 마지막에 합니다.
8. README, 전체 빌드, Result, 독립 감사, 사용자 화면 확인.

## Risks

- 빈 셀이 있는 새 컬럼은 데이터 노드의 통계와 회귀에서 오류가 납니다. 빈 셀이 있는 기존 숫자 컬럼과 같으며, README에 적습니다.
- 결과 파일 네 개를 한 번에 바꿀 수는 없습니다. 바꾸는 도중 앱이 죽으면 섞일 수 있고, 다시 실행하면 복구됩니다.
- 한 행이 16,383바이트에 가까우면 컬럼 하나를 더해 실행이 실패합니다. 틀린 값을 쓰지 않으려는 선택입니다.
- 이 노드가 든 프로젝트는 이전 버전의 앱에서 열리지 않습니다.
- 한글 "컬럼 생성"은 통계 대화상자의 기존 제목과 같습니다. 기존 문구는 바꾸지 않습니다.

## Result

검증 대상은 `ef46bc6`입니다. `./gradlew --no-daemon build --rerun-tasks`는 exit 0이고, 테스트 결과 XML 합계는 1310개(`xm-client` 704, `xm-core` 11, `xm-server` 595), 실패·오류·건너뜀 0입니다. AC-1~AC-9의 테스트는 모두 이 빌드에 들어 있습니다.

- AC-1: met — `ComputeFormulaTest` 16개 통과.
- AC-2: met — 서버 `ColumnComputeNodeTest` 47개 통과.
- AC-3: met — AC-2와 같은 테스트 클래스.
- AC-4: met — AC-2와 같은 테스트 클래스.
- AC-5: met — `ColumnComputeEndpointTest` 9개 통과.
- AC-6: met — `*ColumnCompute*` 38개 통과.
- AC-7: met — 저장·열기 테스트 클래스 3개 통과.
- AC-8: met — 문구·연결 안내·진행 창 테스트 클래스 4개 통과.
- AC-9: met — `ColumnComputeMenuTest` 6개 통과.
- AC-10: met — 검색 0줄.
- AC-11: met — 위 빌드 exit 0, `git diff --exit-code 32f44bf -- xm-core xm-server/src/test/resources` exit 0.
- AC-12: met — 2027-01-02 사용자가 `58caec2`에서 안내한 8개 항목(메뉴 위치, 연결, 설정 창, 잘못된 수식, 실행 결과, 빈 셀, 저장 후 다시 열기, 영문 화면)을 모두 pass로 답했습니다. 예제 실행이 금방 끝나 중지는 화면 항목에 넣지 않았고, 자동 테스트(AC-3, AC-5, AC-6)로만 확인했습니다.

구현하며 정한 동작입니다.

- 이름이나 수식을 바꿔 저장하면 이 노드의 이전 결과 파일을 지웁니다. 바뀐 것이 없으면 그대로 둡니다.
- 정렬·필터 표시는 결과 표에 물려주지 않습니다.
- 커밋 보안 검토에서 나온 두 가지를 고쳤습니다. 입력 메타의 `DATA_FILE`로 프로젝트 폴더 밖을 읽을 수 있던 문제(`d14b1f0`)와 컬럼 이름이 HTML로 그려지던 문제(`fc89219`)입니다.
- 첫 독립 감사(`4eedda9`)에서 데이터 손실 1건이 나와 고쳤습니다(`eef8a3f`). 출력이 입력의 원본 데이터를 가진 노드이면 열기·저장·실행을 거절합니다.
- 같은 커밋에서 메타 키와 이름이 같은 입력 컬럼을 거절하고, 새 컬럼 이름을 255자로 제한하고, 저장에 실패하면 이전 결과와 설정을 되돌리게 했습니다.

남는 한계입니다.

- 실행에 실패하면 이유 안내 뒤에 기존 프레임의 실행 오류 안내가 한 번 더 뜹니다.
- 출력이 입력의 원본 데이터이거나 입력 컬럼 이름이 메타 키와 같아 거절할 때, 화면은 구체적인 이유 없이 열지 못했다고만 안내합니다.
- 다른 노드가 만든 표를 가진 데이터 노드를 출력으로 연결하면 그 표가 이 노드의 결과로 바뀝니다. 그 표를 읽던 다른 노드의 결과도 깨질 수 있습니다. 입력 데이터는 잃지 않습니다.
- 255자를 넘는 이름을 거절할 때의 안내 문구에 길이 제한이 적혀 있지 않습니다.
- `COLUMN_INDEX` 길이 비교와 입력 쪽 임시 이름 비교는 지켜 주는 테스트가 없습니다.
- 기존 노드의 창은 지금도 컬럼 이름이나 노드 이름을 HTML로 그릴 수 있습니다(이 SPEC의 범위 밖).
