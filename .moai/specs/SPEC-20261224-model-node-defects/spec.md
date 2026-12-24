---
id: SPEC-20261224-model-node-defects
title: "모델 노드 레거시 결함 수정: C4.5 출력 노드 선택, 신경망 노드 한도·같은 arc 테스트·실패 안내"
status: completed
revision: 3
created: 2026-12-24
approval: {by: user, at: 2026-12-24, basis: "Interview Q7: rev 3로 지금 고침 (Recommended)", digest: "sha256:f661507d834fb94fdab73f211de740ab17f4e5d2b239829016e1b88676d79ac6"}
parent: SPEC-20261222-java21-gradle-migration
---

# 모델 노드 레거시 결함 수정: C4.5 출력 노드 선택, 신경망 노드 한도·같은 arc 테스트·실패 안내

## Intent

C8a와 레거시 UI SPEC 화면 확인(WSLg)에서 모델 노드 결함이 나왔습니다. 사용자는 이것을 별도 SPEC으로 고치기로 했습니다(`SPEC-20261224-legacy-progress-tree-ui` Interview Q3). 세 결함 모두 기준선 `88c55ce`부터 있던 레거시 동작이고, C1~C8a에서 생긴 회귀가 아닙니다.

- **C4.5 출력 노드 선택이 유지되지 않음**: 속성 창은 학습 결과·테스트 데이터·테스트 결과를 arc 이름(`arc7`)으로 저장하지만(`XMMNodeC45DLG.java:1695-1698`), 다시 열 때는 노드 표시 이름 콤보에서 그 값을 찾습니다(`:693`, `:706`, `:713`, `:1534`, `:1590`, `:1643`). 그래서 늘 첫 항목이 선택됩니다. OK를 누를 때도 표시 이름으로 arc를 찾으므로(`:1000-1024`) 이름이 같은 노드(기본값 `Data`)는 구분할 수 없습니다.
- **신경망 결과 V노드에 'Data was not prepared.'**: 세 결함이 겹친 결과입니다.
  - 층 배열이 300으로 고정돼 있어 입력 노드가 299개를 넘으면 `ArrayIndexOutOfBoundsException`(`XMNeuralNetwork.java:93-98,114`)이 납니다.
  - 학습과 테스트에 같은 arc를 쓰면 One of N 열의 고유값 파일을 지운 뒤 자기 자신을 복사해 `NegativeArraySizeException`이 납니다.
  - 클라이언트가 서버 `Run()` 반환값을 버리고 늘 0을 돌려주어(`XMMNodeNeuralNetwork.java:367,423`), 실패가 화면에 나오지 않습니다.
- **C4.5 잎 하나 트리는 결함이 아님**: 값이 거의 다 다른 열(STRING으로 읽은 `fnlwgt`, 722개 값)과 gain 기준이 겹친 결과입니다(스크래치 재현: gain ratio로 바꾸면 트리 8줄, `fnlwgt`를 빼면 49줄). 사용자 답에 따라 새 C4.5 노드의 기본 분할 기준을 원본 C4.5처럼 gain ratio로 바꿉니다(Interview Q1).

- **rev 2 — 결과 표가 뒤섞임**: 1차 화면 확인에서 C4.5·신경망 결과 V노드 표에 열이 한 칸에 합쳐진 행이 나왔습니다. 파일 노드를 Run하기 전에 모델 노드 속성을 설정하면, 파일 노드 임시 메타의 행 수(머리 줄 포함 733, `XMBXNodeFile.java:154`)가 결과 메타 `NUMBER_OF_ROWS`로 복사됩니다. 실제 결과는 732행이라 `CXMDataQuerier.java:148`이 `.nidx` 항목 크기를 1바이트로 잘못 계산해 행을 뒤섞습니다(스크래치 재현: 메타만 732로 고치면 합쳐진 행 129개 → 0). 기준선부터 있던 결함입니다. 결과를 쓰는 쪽에서 실제 행 수를 기록해 고칩니다(Interview Q4·Q5).
- **rev 2 — 감사 비차단 지적**: 신경망 진행 창을 X로 닫으면 학습이 끝날 때까지 EDT가 `join`에서 멈춥니다(N-2). C4.5 저장 arc가 연결돼 있지 않으면 변경 판단 기준이 첫 arc로 덮여 출력 노드를 바꿔도 C4.5가 다시 돌지 않습니다(N-3).

## Docs

- README와 NOTICE는 바꾸지 않습니다. 사용 안내(파일 노드에서 `fnlwgt`를 INTEGER로 추출, `nn_data_adult.csv`에는 머리 줄이 없음, 신경망 결과의 출력 열(`class`)은 추정값이고 실제 값은 입력 Data 노드에 있음)는 상위 Plan 18에 적습니다.

## Non-goals

- 파일 노드의 열 유형 기본값(모두 STRING), 머리 줄 없는 샘플 파일
- C4.5 Show Tree·진행 창(`SPEC-20261224-legacy-progress-tree-ui`), C4.5 클라이언트 Run이 서버 실패를 무시하는 것(`XMMNodeC45.java`가 그 SPEC 범위) — 후속
- C4.5 규칙이 100개를 넘을 때의 NPE, 트리 보기 가지 건수 합이 이상해 보이는 것(가설), REST 전환(C8b~C11)
- 이미 저장된 C4.5 노드의 분할 기준 설정
- 파일 노드 임시 메타의 행 수(`XMBXNodeFile.java:154`)와 연관·순차 대화상자의 같은 문제 — 후속 SPEC(Interview Q5)
- 신경망 결과의 `Estimate_Value` 열, 신경망 학습 결과 보기 메뉴 — 레거시 설계 유지(Interview Q6)
- `CXMDataQuerier`가 `.nidx` 길이와 행 수 불일치를 알리는 검사, 사용자 중지 뒤 신경망 Run 반환값 — 후속

## Requirements

- REQ-1: When 저장된 파라미터로 C4.5 속성 창이 열리면, 클라이언트는 학습 결과·테스트 데이터·테스트 결과 콤보에서 저장된 `LEARNRESULT`·`TESTDATA`·`TESTRESULT` arc에 연결된 노드를 선택해야 한다(shall).
- REQ-2 (REQ-1): IF 저장된 arc가 지금 연결된 노드 중에 없으면, THEN 클라이언트는 첫 항목을 선택해야 한다(shall).
- REQ-3: When 사용자가 C4.5 속성 창에서 OK를 누르면, 클라이언트는 표시 이름이 아니라 콤보에서 고른 위치의 노드 arc 이름을 저장해야 한다(shall). · failure: none — 콤보는 편집할 수 없어 고른 위치가 늘 연결된 노드 하나를 가리킴
- REQ-4: When 저장된 파라미터 없이 새 C4.5 속성 창이 열리면, 클라이언트는 분할 기준으로 gain ratio를 미리 선택해야 한다(shall). · failure: none — 저장된 값이 없을 때의 기본값만 정함
- REQ-5: 신경망 서버는 층의 노드 수가 299개를 넘어도 배열 범위 예외 없이 학습과 테스트를 마쳐야 한다(shall).
- REQ-6: When 테스트 데이터가 학습 데이터와 같은 arc이면, 신경망 서버는 학습에서 만든 고유값 파일을 잃지 않고 테스트 결과 arc를 써야 한다(shall). · failure: none — 실행 실패는 REQ-7이 다룸
- REQ-7: IF 신경망 서버 실행이 0이 아닌 값을 돌려주면, THEN 클라이언트 신경망 노드의 Run은 `XMGESTAT_RUN_ERROR`를 돌려줘 기존 "Running error at <노드 이름>." 안내가 나오게 해야 한다(shall).
- REQ-8: When C4.5 서버가 결과 arc 행을 다 쓰면, 서버는 결과 arc 메타의 `NUMBER_OF_ROWS`를 그 실행에서 쓴 행 수로 기록해야 한다(shall). · failure: none — 같은 실행에서 이미 쓴 행 수를 적을 뿐 새 실패 경로가 없음
- REQ-9: When 신경망 서버가 학습 또는 테스트 결과 arc 행을 다 쓰면, 서버는 결과 arc 메타의 `NUMBER_OF_ROWS`를 그 실행에서 쓴 행 수로 기록해야 한다(shall). · failure: none — 같은 이유
- REQ-10: IF 사용자가 신경망 진행 창을 창 닫기(X)로 닫으면, THEN 클라이언트는 서버 학습에 중지(`StopRunning`)를 요청해야 한다(shall).
- REQ-12 (REQ-10): IF 사용자가 신경망 진행 창을 X로 닫을 때 서버 실행이 이미 끝나 있으면, THEN 클라이언트는 진행 창을 닫아야 한다(shall).
- REQ-11 (REQ-2): IF 저장된 arc가 지금 연결된 노드 중에 없으면, THEN C4.5 속성 창은 OK의 변경 판단에 저장된 arc 값을 그대로 기준으로 써야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `cd0fa6a1d7d36e40c4962b52af3197c4f367e2a6`입니다. 테스트는 임시 앱 홈만 씁니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): C4.5 선택 · verify: `$G :xm-client:test --tests '*XMMNodeC45DLGSelectionTest'` → exit 0(저장 arc가 위치로 바뀜: `arc9`는 1, 없는 arc는 0; 이름이 둘 다 `Data`인 출력 노드에서 1번을 고르면 두 번째 arc가 저장됨; 새 노드 기본은 gain ratio; 수정 전 레드 기록)
- AC-2 (REQ-5): 노드 한도 · verify: `$G :xm-server:test --tests '*NeuralNetworkInvariantTest'` → exit 0(새 테스트: 입력 노드가 299개를 넘는 One of N 설정, `ENDINGEPOCH 1`, 학습·테스트 arc 따로; `Run()==0`, 결과 arc 행 수 = 테스트 행 수; 수정 전 AIOOBE 레드 기록)
- AC-3 (REQ-6): 같은 arc 테스트 · verify: 같은 명령 exit 0(새 테스트: One of N 열, 학습 = 테스트 = 같은 arc; `Run()==0`, 테스트 결과 arc 행 수가 입력 행 수와 같음, 신경망 메타 `INPUT_COLUMN_SIZE`에 `-1`이 없음; 수정 전 `NegativeArraySizeException` 레드 기록)
- AC-4 (REQ-7): 실패 안내 · verify: `$G :xm-client:test --tests '*XMMNodeNeuralNetworkRunStatusTest'` → exit 0(서버 결과 0은 `XMGESTAT_RUN_SUCCESS`, -1과 1은 `XMGESTAT_RUN_ERROR`; 수정 전 레드 기록)
- AC-5 (REQ-5, REQ-6): 회귀 · verify: `$G :xm-server:test --tests 'xmminer.xmserver.characterization.*'` → exit 0; `git diff --name-only main..HEAD -- xm-server/src/test/resources/golden | wc -l` → `0`(rev 2: 브랜치에 main을 머지했으므로 이 브랜치 변경만 셈)
- AC-6 (REQ-1, REQ-5, REQ-7): 범위와 전체 빌드 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only main..HEAD -- xm-client/src/main xm-server/src/main xm-core/src/main | wc -l` → `5`(rev 2: `XMCData.java` 추가); `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-7 (REQ-1, REQ-3, REQ-4, REQ-5, REQ-6, REQ-7): 사용자가 화면을 확인한다 · verify: 새 스크래치 앱 홈에서 `$G :xm-client:run -PminerDir=<S>/h`. 사용자가 알려 준 통과 여부를 Result에 기록한다 — (1) C4.5 출력 노드 둘(기본 이름 `Data`·`Data`)에서 학습 결과에 두 번째, 테스트 결과에 첫 번째를 고르고 OK → 다시 열어도 그대로 → Run 뒤 두 V노드 표가 모두 열림, (2) 신경망: `nn_data_adult.csv`, 기본 열 유형, 학습 = 테스트 = 같은 Data 노드 → 학습·테스트가 끝나고 결과 V노드 두 개의 표가 열림, (3) 새 C4.5 노드를 `c45_data_adult.csv` 14열로 실행 → Show Tree에 여러 줄(레거시 UI SPEC 머지 뒤 확인), (4) `c45_data_adult.csv` 파일 노드를 Run하기 전에 C4.5·신경망 속성을 설정하고 Run → 결과 V노드 표 4개가 모두 732행이고 합쳐진 행이 없음; C4.5의 저장된 출력 노드를 지우고 새 Data 노드를 연결 → OK → Run → 새 결과 표가 열림, (5) 신경망 학습 중 진행 창을 X로 닫으면 곧 학습이 멈추고 메인 창이 응답함.
- AC-8 (REQ-8): C4.5 결과 행 수 · verify: `$G :xm-server:test --tests '*C45ResultRowCountTest'` → exit 0(새 테스트: 추출 뒤 결과 arc 메타의 `NUMBER_OF_ROWS`를 추출 행 수+1로 미리 써서 파일 노드 임시 메타를 재현하고 학습·테스트 실행; 두 결과 메타 `NUMBER_OF_ROWS` = 추출 행 수, 2번째 행이 입력 2번째 행 + 추정값, 모든 행의 열 수 = 입력 열 + 추정값; 수정 전 레드 기록)
- AC-9 (REQ-9): 신경망 결과 행 수 · verify: `$G :xm-server:test --tests '*NeuralNetworkInvariantTest'` → exit 0(새 테스트: `_par`의 `NUMBER_OF_LEARN/TEST_DATA_SET` = 행 수+1; 두 결과 메타 `NUMBER_OF_ROWS` = 행 수, 모든 행의 열 수 = 입력 + 출력, 2번째 행의 입력 열 = 입력 2번째 행; 수정 전 레드 기록)
- AC-10 (REQ-10): 진행 창 닫기 · verify: `$G :xm-client:test --tests '*XMMNodeNeuralNetworkRunStatusTest'` → exit 0(새 테스트: `stopOnClose(r).windowClosing(null)` 뒤 r이 한 번 호출됨; 수정 전 레드 기록; `DO_NOTHING_ON_CLOSE` 설정과 EDT 응답은 AC-7 (5)로 판정)
- AC-12 (REQ-12): 끝난 실행의 진행 창 닫기 · verify: `$G :xm-client:test --tests '*XMMNodeNeuralNetworkRunStatusTest'` → exit 0(새 테스트: 창 닫기 판단 도우미가 실행 중이면 중지 요청만, 실행이 끝났으면 창 닫기를 고름; 수정 전 레드 기록; 실제 창 동작은 AC-7 (5))
- AC-11 (REQ-11): C4.5 기준값 유지 · verify: `/usr/bin/grep -a -c 'old_m_sSelected[A-Za-z]* = new String(m_s[A-Za-z]*Arc\[0\])' xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodec45/XMMNodeC45DLG.java` → `4`(rev 1 head에서 7), 동작은 AC-7 (4)

## Scope

- write: 이 SPEC, 상위 SPEC Plan 18 줄, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodec45/XMMNodeC45DLG.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeneuralnetwork/XMMNodeNeuralNetwork.java`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodeneuralnetwork/XMNeuralNetwork.java`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodeneuralnetwork/XMNNFile.java`, `xm-server/src/test/java/xmminer/xmserver/characterization/NeuralNetworkInvariantTest.java`, `xm-client/src/test/java/xmminer/xmclient/xmgraph/xmmnode/**`, rev 2: `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodec45/treegen/XMCData.java`, 새 파일 `xm-server/src/test/java/xmminer/xmserver/characterization/C45ResultRowCountTest.java`
- read-only: 그 밖의 소스(`XMMNodeNeuralDialog.java`, `XMBMNodeNeuralNetwork.java`, `XMNNData.java`, `xm-core/**`, `XMVNode.java`, `XMDialogVNode.java`, `treegen/**`(`XMCData.java` 제외), `XMBXNodeFile.java`, `NeuralProBar.java` 포함), 골든 파일, 빌드 스크립트
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, 동시 진행 SPEC `SPEC-20261224-legacy-progress-tree-ui`의 write 파일(`XMMNodeC45.java`, `XMBMNodeC45.java`, `XMCTreeView.java`, 진행 창 11개, `xmlib/XMDialogFit.java`, `golden/c45/tree.txt`, `C45CharacterizationTest.java`)

## Plan

1. 이 SPEC을 문서 커밋으로 넣습니다.
2. 골격(동작 그대로): `XMMNodeC45DLG`에 정적 도우미 `selectionIndex(String[] arcs, String savedArc)`와 `arcAt(String[] arcs, int index)`, `XMMNodeNeuralNetwork`에 `runStatus(int serverResult)`(지금처럼 늘 성공).
3. AC-1~AC-4의 실패하는 테스트를 따로 커밋하고 레드를 기록합니다.
4. C4.5: 콤보 표시 이름과 짝인 arc 배열을 채우고, 위치로 복원하고 저장합니다. 새 노드 기본 분할 기준은 gain ratio입니다.
5. `XMNeuralNetwork.init_net_For_common`의 배열 크기를 층 노드 수의 최댓값에 맞춥니다.
6. `XMNNFile.Normalize_Test`: 테스트 arc가 학습 arc와 같으면 학습 모드처럼 고유값을 다시 계산합니다.
7. `XMMNodeNeuralNetwork.Run`: 실행 스레드가 서버 반환값을 보관하고, 진행 창이 닫힌 뒤 `runStatus(result)`를 돌려줍니다.
8. AC-1~AC-6을 실행하고 변이를 기록합니다(위치 대신 이름 비교, 배열 300 되돌림, 같은 arc 분기 제거, `runStatus` 상수화, 기본값 되돌림).
9. 사용자 화면 확인(AC-7)을 요청하고 Result와 상위 Plan 18을 적습니다.
10. rev 2: SPEC 문서 커밋 → 골격(행 수 기록 빈 메서드, `stopOnClose` 빈 어댑터) → 실패하는 테스트(AC-8~AC-10) 따로 커밋·레드 기록 → `XMCData.MakeResultTable`·`XMNNFile` open/close에서 행 수 기록 → `Run`에 `DO_NOTHING_ON_CLOSE`와 `stopOnClose` → `XMMNodeC45DLG.java` 기준값 덮어쓰기 세 줄 삭제 → AC-1~AC-11 실행과 변이(기록 줄 제거, 리스너가 중지를 부르지 않음, 세 줄 복원) → 새 스크래치 홈에서 화면 확인(AC-7 (1)~(5)).

## Risks

- 같은 arc 테스트를 학습 모드로 다시 계산하는 방법은 같은 데이터에서 고유값 순서가 결정적이라는 가정에 기댑니다. AC-3은 행 수와 메타만 봅니다.
- 배열을 동적으로 잡으면 노드 수의 제곱으로 메모리가 늘어납니다(노드 약 800개에 약 30 MB). 수천 개면 메모리가 모자랄 수 있습니다.
- 노드가 많은 신경망은 학습이 오래 걸려 화면 확인 (2)가 길어질 수 있습니다.
- 신경망 Run이 실행 스레드를 기다리는 동안 EDT가 잠시 막힐 수 있습니다. rev 1 감사에서 X로 닫으면 학습이 끝날 때까지 막히는 것이 확인돼 rev 2에서 X를 중지 요청으로 바꿉니다(REQ-10). 서버가 `KeepRunning()`을 보는 간격만큼은 기다립니다.
- 결과 메타 행 수를 실행 뒤 다시 쓰므로, 결과 작성기가 도중에 실패하면 메타가 고쳐지지 않습니다(그때는 Run이 실패를 돌려줌).
- C4.5 속성 창은 headless로 만들 수 없어 선택 동작은 도우미 테스트와 화면 확인으로만 판정됩니다.
- 동시 진행 SPEC과 상위 Plan 18 줄을 함께 고치므로 나중에 머지하는 쪽이 충돌을 풉니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | C4.5 선택은 표시 이름이 아니라 짝 arc 배열의 위치로 복원·저장한다 | 리더 결정: 신경망 대화상자(`XMMNodeNeuralDialog.java:535-576`)와 같은 방식, 이름이 같은 노드 구분 | 도우미 호출 되돌림 |
| D-2 | 새 C4.5 노드의 기본 분할 기준은 gain ratio다 | 사용자 답(Interview Q1), 원본 C4.5 기본값 | `XMMNodeC45DLG.java:1311` 되돌림 |
| D-3 | 신경망 층 배열 크기는 실제 층 노드 수에 맞춘다 | 사용자 답(Interview Q2) | 배열 300 복원 |
| D-4 | 같은 arc 테스트는 `XMNNFile.Normalize_Test`에서 학습 모드로 다시 계산한다 | 리더 결정: xm-server 한 곳, 가장 작은 변경 | 분기 제거 |
| D-5 | 신경망 Run 실패는 `XMGESTAT_RUN_ERROR`로 돌려 기존 `ShowRunError` 안내를 쓴다 | 사용자 답(Interview Q3) | `return 0` 복원 |
| D-6 | 파일 노드 유형 기본값과 nn 샘플 머리 줄은 사용 안내로만 기록한다 | 리더 결정: 사용자 데이터 설정 | 후속 SPEC |
| D-7 | 결과 행 수는 결과를 쓰는 쪽(`XMCData.MakeResultTable`, `XMNNFile.closeNNOutputTableSaver`)에서 실행 시점 입력 arc의 `NUMBER_OF_ROWS`로 다시 기록한다 | 사용자 답(Interview Q4·Q5), 파일 노드 임시 행 수는 머리 줄·끝 줄바꿈·오류 행 때문에 맞추기 어려움 | 기록 줄 제거 |
| D-8 | 진행 창 X는 `XMMNodeNeuralNetwork.Run`에서 `DO_NOTHING_ON_CLOSE`와 `StopRunning`을 부르는 리스너로 처리한다(`NeuralProBar.java`는 그대로) | 리더 결정: 감사 N-2 권고, `ProgressDialogSizeTest`가 `NeuralProBar.java` 소스를 읽음 | 리스너 제거 |
| D-9 | 신경망 결과의 출력 열을 추정값으로 바꾸는 레거시 설계는 유지하고 사용 안내만 적는다 | 사용자 답(Interview Q6) | 새 기능 SPEC |
| D-10 | 진행 창 X는 서버가 실행 중이면 중지만 요청하고, 실행이 끝났으면 창을 닫는다(`IsRunning()`으로 판단) | 사용자 답(Interview Q7), rev 2 감사 F-1 | 판단 분기 제거 |

## Interview

- Q1: 값이 거의 다 다른 열이 들어가면 기본 분할 기준(gain)으로는 C4.5 트리가 잎 하나로 줄어든다 — 새 C4.5 노드의 기본값을 어떻게 할까? → A: 새 노드는 gain ratio (Recommended)
- Q2: 입력 노드가 299개를 넘으면 신경망 학습이 예외로 멈춘다(배열 300 고정) — 어떻게 할까? → A: 한도 없앰 (Recommended)
- Q3: 신경망 실행이 실패해도 성공처럼 보이고 결과 표에서야 'Data was not prepared.'가 나온다 — 실패를 바로 알릴까? → A: 실행 오류로 알림 (Recommended)
- Q4: rev 2에 결과 행 수 기록(C4.5·신경망), 진행 창 X로 중지(N-2), C4.5 출력 노드 교체 시 재실행(N-3)을 넣을까? → A: rev 2에 4개 모두 (Recommended)
- Q5: 733의 근본 원인인 파일 노드 임시 메타 행 수도 고칠까? → A: 후속 SPEC (Recommended)
- Q6: 신경망 결과에 C4.5처럼 `Estimate_Value` 열을 둘까? → A: 레거시 유지, 사용 안내만 (Recommended)
- Q7: 감사 F-1(서버 실행이 진행 창보다 먼저 끝나면 X로도 창을 닫을 수 없음)을 머지 전에 어떻게 할까? → A: rev 3로 지금 고침 (Recommended)

## Result

검증 기준: head `422dc77`, 기준선 `cd0fa6a`(rev 2부터 AC-5·AC-6은 브랜치에 머지한 로컬 main `5da5a7a` 기준). rev 1 커밋: `ca3653a` 골격, `a9bf4b8` 실패하는 테스트, `c47743b` C4.5 선택 위치·gain ratio 기본값(학습 입력 콤보도 위치로, `DataArcName` 삭제), `158f429` 신경망 층 배열 = 최대 층 노드 수+1, `b9347f1` 같은 arc 테스트는 학습 모드로 고유값 계산, `3b96d09` 신경망 Run이 서버 결과를 돌려줌; `083af76` main 머지. rev 2: `695975f` SPEC, `6fc5356` 골격, `40dc290` 실패하는 테스트, `bbe4b6b` C4.5 결과 행 수 기록, `32d4731` 신경망 결과 행 수 기록, `75d8cd1` 진행 창 X → 중지 요청, `3884988` C4.5 기준값 덮어쓰기 삭제. rev 3: `4ab3065` SPEC, `81ec2c8` 골격, `b2522aa` 실패하는 테스트, `422dc77` 끝난 실행의 진행 창은 X로 닫힘(`closeHandler`, `stopOnClose` 삭제).

- AC-1: met — `XMMNodeC45DLGSelectionTest` 5개 통과(수정 전 4개 레드).
- AC-2: met — `NeuralNetworkInvariantTest`의 노드 300개 넘는 One of N 학습·테스트 통과(수정 전 `ArrayIndexOutOfBoundsException: Index 300`).
- AC-3: met — 같은 arc 테스트 통과(수정 전 `NegativeArraySizeException: -1`).
- AC-4: met — `XMMNodeNeuralNetworkRunStatusTest` 실행 상태 2개 통과(수정 전 1개 레드).
- AC-5: met — characterization 16개 클래스 39개 통과, `main..HEAD` 골든 변경 0.
- AC-6: met — `build --rerun-tasks` exit 0(core 1, server 192, client 194, 실패 0), `main..HEAD` main 파일 5개, 작업 트리 깨끗함, `moai trailer-check` ok.
- AC-7: met — 화면 확인(2026-12-24, WSLg): 1차(rev 1 `083af76`) (1)~(3) Pass, 결과 표에 열이 합쳐진 행 → rev 2. 2차(rev 2 `3884988`, 새 앱 홈) (1)~(5) 모두 Pass. 3차(rev 3 `422dc77`) (5) Pass. 사용자 질문 "학습 결과를 어디서 보나, `Estimate_Value`가 없음"은 레거시 설계(출력 열이 추정값, 진행 창 오차 목록과 가중치 파일)로 답했습니다(Interview Q6).
- AC-8: met — `C45ResultRowCountTest` 2개(트리·규칙) 통과(수정 전 `expected 732 but was 733`).
- AC-9: met — 신경망 결과 행 수 테스트 통과(수정 전 732 vs 733).
- AC-10: met — X로 닫으면 중지 1번 요청. rev 3에서 테스트가 `closeHandler(() -> true, …)`로 옮겨졌고(`stopOnClose`는 삭제), 중지 1번·닫기 0번을 확인합니다.
- AC-11: met — grep `4`(수정 전 `7`).
- AC-12: met — 닫기 판단 2개 통과(수정 전 2개 레드).
- 변이: rev 1 6개 잡힘(연결부 3개는 화면 확인 몫), rev 2 4개 잡힘, rev 3 2개 잡힘. 감사 변이 중 `Run`의 리스너 연결·`return 0` 복원·학습 모드 고정은 headless 테스트가 닿지 않아 살아남음(상위 Plan 18).
- 감사: full `083af76` PASS(비차단 6), delta `083af76..3884988` PASS(비차단 6, F-1 → rev 3), delta `3884988..422dc77` PASS(비차단 4).
