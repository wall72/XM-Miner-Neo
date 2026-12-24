---
id: SPEC-20261224-legacy-progress-tree-ui
title: "레거시 UI 결함 수정: 잘리는 진행 창과 뜨지 않는 C4.5 결정 트리"
status: approved
revision: 2
created: 2026-12-24
approval: {by: user, at: 2026-12-24, basis: "Interview Q3: 진행 창은 rev 2, 모델 결함은 별도 SPEC (Recommended)", digest: "sha256:862c14a7bf808c93ac05259528b036b921f7c5ad4e9d104013dc2453056aa930"}
parent: SPEC-20261222-java21-gradle-migration
---

# 레거시 UI 결함 수정: 잘리는 진행 창과 뜨지 않는 C4.5 결정 트리

## Intent

C8a 화면 확인(WSLg)에서 REST와 관계없는 레거시 Swing 결함 두 개가 나왔습니다. 사용자는 C8a를 닫고 C8b 앞에 별도 SPEC으로 고치기로 했습니다("머지·닫고 UI SPEC 따로 (Recommended)").

- **진행 창이 잘림**: V노드 통계 진행 창에 진행 막대 윗부분만 보이고 Stop 버튼이 보이지 않습니다. 콘텐츠 레이아웃은 정상입니다(선호 크기 320×80, BorderLayout은 NORTH를 먼저 채우므로 높이가 30px만 모자라도 Stop이 사라짐). 같은 방식의 진행 창 11개 중 8개는 `setResizable(false)`이고, 잘림이 보고된 창은 크기 조절이 되는 3개 쪽입니다. JDK 21 X11 peer는 크기 조절 여부에 따라 경로가 다릅니다(`XDecoratedPeer.java:664-676`). 이 설명은 가설이며 화면 확인(AC-6)으로만 판정됩니다.
- **C4.5 "Show Tree" 창이 뜨지 않음**: 재현으로 확인한 레거시 결함입니다(기준선 `88c55ce`부터, C1~C8a는 관련 로직을 바꾸지 않음).
  - 이번 세션에서 Run하지 않은 경우: 팝업의 `SetCORBA()`가 빈 서버 객체를 만들고 프로젝트·모델 이름과 경로가 비어 있어, `ForViewTree`가 실패를 삼키고 `GetTreeSize`가 NPE를 냅니다(`XMBMNodeC45.java:558-589`).
  - 트리가 잎 하나인 경우: `XMCTreeView.Show`가 index -1에 씁니다(`XMCTreeView.java:147`, AIOOBE).
  - 두 경우 모두 클라이언트 `XMMNodeC45.java:494`에서 EDT 예외로 끝나 창을 띄우지 못합니다.
  - 그 밖에 트리 보기는 늘 마지막 줄을 빠뜨립니다(`GetStringSize()`가 `m_iIndex-1`, `XMCTreeView.java:71-74`). C3 골든 `c45/tree.txt`(70줄)가 이 상태를 고정하고 있으며, 사용자 답에 따라 함께 고칩니다(Interview Q2).

## Docs

- README와 NOTICE는 바꾸지 않습니다.

## Non-goals

- 연관 규칙 결과 0개: 행 기반 모드(`DB_TYPE 1`)에서는 행마다 거래 하나라 규칙이 나오지 않는 레거시 동작입니다. 열 기반 모드(TID 필드 지정)를 써야 하며, 상위 Plan 18에 사용 안내로 기록합니다.
- 진행 창 레이아웃 재설계, WSLg 창 위치
- REST 전환(C8b·C10), 규칙 100개를 넘을 때의 NPE, 트리를 볼 때 C4.5 표를 다시 쓰는 부수 효과, 14열 데이터에서 잎 하나 트리가 나오는 이유

## Requirements

- REQ-1: 크기 조절이 되던 진행 창 3개(`XMDialogDialogVNode`, `XMDialogProgress`, `NeuralProBar`)는 `pack()` 전에 `setResizable(false)`로 크기를 고정해야 한다(shall).
- REQ-2: When 프로젝트·모델 이름이 주어지면, C4.5 서버의 트리 보기는 같은 객체에서 Run하지 않았어도 `<minerdir>/xmminer/user/<project>/data/<model>.tree`를 읽어 줄 수와 줄을 돌려줘야 한다(shall).
- REQ-3 (REQ-2): IF 트리 파일을 읽지 못하면, THEN 서버는 비어 있는 트리 보기로 NPE를 내지 않고 실패를 호출자에게 예외로 알려야 한다(shall).
- REQ-4: 트리 보기는 뿌리가 잎 하나인 트리를 들여쓰기 0의 한 줄로 보여 주고, 만들어진 줄을 마지막 줄까지 모두 돌려줘야 한다(shall).
- REQ-5: When 사용자가 "Show Tree"를 고르면, 클라이언트는 서버 객체에 프로젝트·모델 이름을 넘긴 뒤 트리를 읽어 창을 띄워야 한다(shall).
- REQ-6 (REQ-5): IF 트리를 읽지 못하면, THEN 클라이언트는 EDT 예외 대신 영문 안내 `The decision tree could not be read.`를 보여야 한다(shall).
- REQ-7: When 진행 창 11개 중 하나가 열리면, 클라이언트는 콘텐츠 영역이 콘텐츠의 선호 크기보다 작을 때 창 크기를 늘려 진행 막대와 Stop·취소 버튼이 모두 보이게 해야 한다(shall). · failure: none — 창 크기를 다시 정하는 Swing 호출뿐임

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `cd0fa6a1d7d36e40c4962b52af3197c4f367e2a6`입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1): 진행 창 크기 고정 · verify: `$G :xm-client:test --tests '*ProgressDialogSizeTest'` → exit 0(진행 창 11개가 `pack()` 전에 `setResizable(false)`를 부름; 수정 전 3개 레드 기록)
- AC-2 (REQ-2, REQ-3): 새 객체로 트리 읽기 · verify: `$G :xm-server:test --tests '*C45CharacterizationTest'` → exit 0(Run 뒤 새 `XMBMNodeC45`에 이름만 주고 읽은 줄 수·줄이 Run 객체와 같음; 없는 모델 이름은 NPE가 아닌 예외; 수정 전 레드 기록)
- AC-3 (REQ-4): 잎 하나 트리와 마지막 줄 · verify: 같은 명령 exit 0(잎 하나 트리는 `GetTreeSize()==1`, `GetIndentNum(0)==0`); `git diff -U0 <base> -- xm-server/src/test/resources/golden/c45/tree.txt | /usr/bin/grep -a -c '^+[0-9]'` → `1`이고 머리 줄이 `## tree view (71)`
- AC-4 (REQ-5, REQ-6): Show Tree · verify: `$G :xm-client:test --tests '*XMMNodeC45ShowTreeTest'` → exit 0(트리를 읽기 전에 이름 두 개가 전달됨; 골든 형태 줄로 뿌리 자식 수가 맞음; 읽기가 던지면 안내 hook이 위 문구로 한 번 불리고 예외가 밖으로 나오지 않음; 수정 전 레드 기록)
- AC-5 (REQ-1, REQ-4, REQ-5): 범위와 전체 빌드 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-client/src/main xm-server/src/main | wc -l` → `15`(rev 1의 6개 + 크기 고정 진행 창 8개 + 도우미 1개); `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-7 (REQ-7): 열린 뒤 크기 보정 · verify: `$G :xm-client:test --tests '*ProgressDialogSizeTest' --tests '*DialogFitTest'` → exit 0(보정 도우미가 콘텐츠 영역이 작으면 콘텐츠 선호 크기 + inset으로 키우고 충분하면 그대로 둠; 진행 창 11개가 모두 도우미를 설치함; 수정 전 레드 기록)
- AC-6 (REQ-1, REQ-5, REQ-6, REQ-7): 사용자가 화면을 확인한다 · verify: 새 스크래치 앱 홈에서 `$G :xm-client:run -PminerDir=<S>/h`. 사용자가 알려 준 통과 여부를 Result에 기록한다 — (1) V노드 통계 진행 창(`adult.csv`)에 진행 막대와 Stop이 다 보이고 Stop으로 취소됨, (2) 빈도 차트 진행 창도 같음, (3) C4.5 실행 뒤 Show Tree 창이 뜸, (4) 앱을 다시 시작해 같은 프로젝트를 열고 Show Tree 창이 뜸, (5) 노드 Run 진행 창·C4.5 실행 진행 창·신경망 학습 진행 창에 진행 막대와 취소 버튼이 다 보임.

## Scope

- write: 이 SPEC, 상위 SPEC Plan 18 줄, `xm-client/src/main/java/xmminer/xmclient/xmgraph/XMDialogDialogVNode.java`, `xm-client/src/main/java/xmminer/xmclient/xmlib/XMDialogProgress.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeneuralnetwork/NeuralProBar.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodec45/XMMNodeC45.java`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodec45/XMBMNodeC45.java`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodec45/treegen/XMCTreeView.java`, `xm-server/src/test/resources/golden/c45/tree.txt`, `xm-server/src/test/java/xmminer/xmserver/characterization/C45CharacterizationTest.java`, `xm-client/src/test/java/xmminer/xmclient/**`, 진행 창 소스 11개(rev 2: 크기 고정 8개 포함 — `XMDialogGraphElement.java`, `XMDialogMNodeRegression.java`, `XNodeDBDialogPrgBar.java`, `XMDialogXNodeFile.java`, `xmdnode/{xmdnodesampling,xmdnodecalculate,xmdnodepartitioning,xmdnodedataquery}/DNodeDialogPrgBar.java`), 새 도우미 `xm-client/src/main/java/xmminer/xmclient/xmlib/XMDialogFit.java`
- read-only: 그 밖의 클라이언트·서버 소스(`TreeDLG.java`, `XMCTree.java`, `XMCData.java` 포함), 그 밖의 골든 파일, 빌드 스크립트
- forbidden: `gradle/wrapper/**`, `.moai/project.yaml`, `.claude/**`, `gradle/libs.versions.toml`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`

## Plan

1. 이 SPEC을 문서 커밋으로 넣습니다.
2. 실패하는 테스트(서버 트리 2개, 클라이언트 Show Tree, 진행 창 크기)를 따로 커밋하고 레드를 기록합니다. 클라이언트 테스트가 컴파일되도록 필요한 정적 도우미와 안내 hook의 골격은 먼저 넣습니다(동작 그대로).
3. `XMBMNodeC45.ForViewTree`가 트리 경로를 `minerdir`로 만들고 실패를 삼키지 않게 합니다.
4. `XMCTreeView`: 뿌리가 잎이면 index 0에 쓰고, `GetStringSize()`가 만든 줄 수를 그대로 돌려줍니다. 골든을 다시 만들고 차이가 한 줄인지 검토합니다.
5. `XMMNodeC45` Show Tree: 이름을 넘기고, 트리 조립을 정적 도우미로 빼며, 예외면 안내 hook을 부릅니다.
6. 진행 창 3개의 `jbInit`에 `setResizable(false)`를 넣습니다.
7. AC-1~AC-5를 실행하고 변이를 기록합니다.
8. 사용자 화면 확인(AC-6)을 요청하고 Result와 상위 Plan 18을 적습니다.

## Risks

- REQ-1의 효과는 가설에 기대고 있습니다. headless 테스트는 호출이 있는지만 고정하고, WSLg에서의 효과는 AC-6으로만 판정됩니다. 효과가 없으면 창이 열린 뒤 다시 `pack()`하는 방법을 후속으로 다룹니다.
- 그 3개 창은 사용자가 크기를 바꿀 수 없게 됩니다.
- C3 골든 `c45/tree.txt`가 의도적으로 한 줄 바뀝니다.
- 잎 하나 트리를 테스트에서 만드는 방법(`MINOBS`를 크게 줌)은 아직 확인하지 않았습니다. 안 되면 테스트 픽스처로 잎 트리 파일을 직접 저장하고 Result에 적습니다.
- `ForViewTree`는 볼 때마다 C4.5 표를 다시 씁니다(레거시, 범위 밖).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 크기 조절이 되는 진행 창 3개를 모두 `setResizable(false)`로 고정한다 | 사용자 답(Interview Q1), 형제 진행 창 8개와 같은 방식 | 해당 줄 제거 |
| D-2 | 트리 경로는 메타의 `PROJECT_PASS`가 아니라 `minerdir`로 만든다 | 리더 결정: `XMBMNodeC45.java:470`이 메타에도 같은 값을 씀, 앱 홈을 옮겨도 동작 | `m_sProjectPass` 사용으로 되돌림 |
| D-3 | 트리 보기의 마지막 줄 누락을 고치고 골든을 71줄로 바꾼다 | 사용자 답(Interview Q2) | 골든과 `GetStringSize` 되돌림 |
| D-4 | 클라이언트 안내 문구는 영문이고 바꿔 끼울 수 있는 hook으로 테스트한다 | 리더 결정: C5b 영문 UI, `connectionNotice`와 같은 방식 | 문구와 hook 제거 |
| D-6 | 진행 창 11개에 창이 열린 뒤(`windowOpened`) 콘텐츠 영역을 콘텐츠 선호 크기에 맞춰 키우는 공용 도우미를 설치한다 | 사용자 답(Interview Q3); 화면 확인에서 크기 고정 창(노드 Run, C4.5 실행)도 잘림 — REQ-1만으로는 부족 | 도우미 설치 줄 제거 |
| D-5 | 연관 규칙 0개는 레거시 동작으로 두고 상위 Plan 18에 사용 안내로 기록한다 | 리더 결정: 행 기반 모드에서는 행마다 거래 하나 | 안내 문구를 넣는 후속 SPEC |

## Interview

- Q1: WSLg에서 잘릴 수 있는 크기 조절 진행 창 3개(V노드 통계, 빈도 차트·일반 실행, 신경망 학습)를 어디까지 고칠까? → A: 3개 모두 고정 크기 (Recommended)
- Q2: C4.5 트리 보기에서 늘 마지막 줄이 빠지는 옛 결함(C3 골든에 고정됨)을 같이 고칠까? → A: 같이 고침 (Recommended)
- Q3: 화면 확인에서 크기 고정 진행 창(노드 Run, C4.5 실행)도 잘리고, 모델 노드 레거시 결함(C4.5 학습에서 트리가 안 생김, 출력 노드 선택이 유지되지 않음, 신경망 결과 'Data not prepared')이 나왔다 — 어떻게 할까? → A: 진행 창은 rev 2, 모델 결함은 별도 SPEC (Recommended)

## Result

검증 기준: head `6012592`, 기준선 `cd0fa6a`. rev 1 커밋: `d51415b` Show Tree 트리 조립을 정적 도우미로 빼고 안내 hook 골격(동작 그대로), `4fe25c6` 실패하는 테스트, `d798edc` `ForViewTree`가 minerdir 경로로 읽고 실패하면 `IllegalStateException`, `f49c265` 잎 하나 트리 index 0·`GetStringSize()` 정정·골든 71줄, `99e40f0` Show Tree가 이름을 넘기고 실패하면 `treeReadNotice` 안내, `799305f` 진행 창 3개 `setResizable(false)`. 진행 창 수 정정: 코드에는 같은 방식의 진행 창이 11개(크기 고정 8 + 이번 3)입니다. 계획 때 센 `xmdnodecolumnselect/DNodeDialogPrgBar`는 없습니다. Intent는 rev 1 Result에서, AC-1·Non-goals·Scope·D-1은 rev 2에서 "11개·8개"로 바로잡았습니다. rev 2 커밋: `cf51202` SPEC rev 2, `5059360` `XMDialogFit` 골격(동작 없음), `fe64d9d` 실패하는 테스트(18개 레드), `645e98c` `XMDialogFit` 구현(열린 뒤·한 번 더·콘텐츠 크기가 바뀔 때 모자란 방향만 선호+inset으로 키움, 줄이지 않음, 화면에서 자름, 시도 3번까지), `18887fa` 진행 창 11개 `jbInit()`에 설치(각 +2줄). 감사 비차단 지적 반영: `966592d` 시도 판단·inset이 틀린 경계 테스트, `6012592` `install()`이 `shouldFit`으로 판단.

- AC-1: met — `ProgressDialogSizeTest` 11개 통과(수정 전 3개 레드: `XMDialogDialogVNode`, `XMDialogProgress`, `NeuralProBar`).
- AC-2: met — `C45CharacterizationTest` 5개 통과(수정 전 3개 레드: 새 객체 NPE, 없는 모델 NPE, 잎 하나 AIOOBE). 수정 전 stderr의 `prj/data/c45m.tree` 상대 경로로 빈 `m_sProjectPass`가 원인임을 확인.
- AC-3: met — 잎 하나 트리는 `MINOBS=100000`으로 실제 Run에서 만들었고(픽스처 파일 쓰지 않음) `GetTreeSize()==1`; 골든 차이는 머리 줄 `(70)`→`(71)`과 `1 [age > 33.0:   >50K  (12.0/4.66)]` 한 줄(grep `1`).
- AC-4: met — `XMMNodeC45ShowTreeTest` 4개 통과(수정 전 2개 레드).
- AC-5: met — `build --rerun-tasks` exit 0(core 1, server 187, client 184, 실패 0; rev 1 때 client 156), main 변경 15개, 작업 트리 깨끗함, `moai trailer-check` ok.
- AC-6: pending — 1차 화면 확인(rev 1 코드 `799305f`, 2026-12-24): (1) V노드 통계 진행 창 Pass, (2) 빈도 차트 Pass, Show Tree는 재시작 뒤에도 창이 뜸(트리는 C4.5 학습에서 생기지 않아 비어 있음 — 모델 결함 SPEC으로 넘김), 신경망 진행 창 Pass. 노드 Run 진행 창과 C4.5 실행 진행 창은 크기가 이미 고정인데도 잘려 취소 버튼이 보이지 않음 → rev 2(REQ-7, D-6). rev 2 구현 뒤 다시 확인합니다.
- AC-6: met — 2차 화면 확인(rev 2 코드 `18887fa`, 배포본 `-Dxm.dialogfit.debug=true`, 2026-12-24): V노드 통계·빈도 차트·노드 Run·C4.5 실행·신경망 학습 진행 창 5개 모두 Pass(진행 막대와 취소 버튼이 다 보임). 진단 줄로 원인 확인: WSLg에서 열린 직후 콘텐츠 영역이 `324x23`(선호 `320x80`), inset `59,38,38,38` → `400x177`로 키운 뒤 `324x80`. C4.5 트리 없음·출력 노드 선택 초기화·신경망 결과 'Data not prepared'는 `SPEC-20261224-model-node-defects`가 다룹니다.
- AC-7: met — `*ProgressDialogSizeTest` 23개, `*DialogFitTest` 16개 통과(수정 전 18개 레드, 감사 반영 테스트는 2개 레드).
- 변이 7개(진행 창 고정 제거, 경로 되돌림, `GetStringSize` 되돌림, 잎 index 되돌림, 서버 예외 삼킴, 이름 전달 제거, 클라이언트 catch 좁힘) 모두 잡힘. rev 2 변이: 키우지 않음·줄임·inset 무시·설치 줄 삭제·디버그 늘 출력·showing 검사 제거·시도 상한 제거·높이 `<`→`<=` 모두 잡힘. 너비 `<`→`<=`는 살아남음(상위 Plan 18).
- 동작 변화: `ForViewTree`는 실패하면 1을 돌려주는 대신 예외를 던집니다(호출하는 곳은 `XMBMNodeC45` 안의 세 메서드뿐, REST 코드에서는 부르지 않음).
