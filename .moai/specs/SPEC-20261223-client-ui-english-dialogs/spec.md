---
id: SPEC-20261223-client-ui-english-dialogs
title: "기본 UI 영문, 노드 대화상자 연결 확인과 크기, 임시 파일·저장·경로 후속 수정, 화면 확인"
status: completed
revision: 3
created: 2026-12-23
approval: {by: user, at: 2026-12-23, basis: "개정 3판: 창 제목 7줄 모두 (Recommended), 보류 유지, 4번 통과 (Recommended)", digest: "sha256:bf93d2d4ad8ac9a496ef6baffd033385ecb051e160e2d435b78855e7a2ca0ee2"}
parent: SPEC-20261222-java21-gradle-migration
---

# 기본 UI 영문, 노드 대화상자 연결 확인과 크기, 임시 파일·저장·경로 후속 수정, 화면 확인

## Intent

C5 화면 확인에서 남은 문제를 고칩니다.

- 앱을 인자 없이 실행하면 한국어 모드로 뜹니다. 레거시 스크린샷처럼 영문으로 뜨게 합니다.
- 앞 노드와 연결되지 않은 노드 6개는 대화상자를 열 때 NPE가 납니다. 예외는 콘솔에만 찍혀서 화면에는 아무것도 뜨지 않습니다. 1차 화면 확인 뒤 분할·회귀·C4.5·V노드와 샘플링·분할 실행의 연결 안내도 같은 영문 문구로 맞춥니다(Interview Q5).
- 대화상자 5개는 고정 크기가 `pack()`으로 정한 크기를 덮어써서 내용이 잘립니다.

C5 재감사에서 나온 작은 후속 작업도 함께 고칩니다.

- 작업 디렉터리에 쓰는 임시 파일
- 선택 경로의 null 처리
- 저장 스트림을 닫지 않는 문제와 실패 때 상태 복원
- POSIX 백슬래시 경로
- 상대 `-PminerDir`

마지막으로 사용자가 화면을 확인합니다. C5에서 미룬 노드 대화상자와 차트 9종 확인이 여기에 들어갑니다.

## Docs

README 실행 절에 다음을 적습니다.

- 기본 언어는 영문이고, 한국어는 `--args=1`로 띄웁니다.
- Linux에서는 한글 폰트가 필요합니다(예: `fonts-nanum`).
- 상대 `-PminerDir`는 저장소 루트를 기준으로 풉니다.

## Non-goals

- 하드코딩된 한글 문자열 약 398줄의 영문화: 사용자 결정으로 보류합니다(Interview Q1).
- 다국어 데이터 인코딩 결함: 별도 하위 SPEC(C5c)에서 다룹니다(Interview Q2). 대상은 `CXMDataFileReader.java:69-89`의 바이트 인덱스 `substring`, CP949 입력, 미리보기 `PointAccessFileReader.java:42,58`, `writeBytes` 사이트입니다.
- WSLg에서 창이 왼쪽 위에 뜨는 문제: 창 관리자 동작이므로 Windows에서 판정합니다.
- 메뉴로 언어를 바꿔도 이미 만든 메뉴 글자는 그대로인 레거시 동작, `XMDialogVNode.java:1303`의 static 영문 번들
- `.moai/project.yaml`의 `build_command`: 별도 `/moai project` 단계에서 갱신합니다.
- 파일 X노드 설정 화면의 예외 3개(`HeaderSelectPanel.java:488` 선택 없음 index -1, `ModifyPanel.java:468` 배열 범위 초과, `CXMDataFileReader.java:53` 줄 수 0의 음수 배열): C5c에서 다룹니다(Interview Q7).
- 연결 규칙(파일 X노드 → V노드 → 처리·모델 노드, `XMGraph.java:350`): 레거시 설계이므로 바꾸지 않습니다.

## Requirements

- REQ-1: `XMMiner.main`은 인자가 없거나 `0`이면 영문, `1`이면 한국어 UI로 시작하고, 노드 편집 대화상자와 실행 진행 창의 제목은 언어와 상관없이 영문으로 띄워야 한다(shall).
- REQ-2: When 사용자가 연관·순차·신경망·회귀·C4.5·샘플링·분할·열 선택·질의 노드나 V노드의 대화상자를 열거나 샘플링·분할 노드를 실행하면, 그 노드는 스키마를 읽기 전에 입력 노드와(출력을 쓰는 노드는 출력 노드도) 연결되어 있는지 확인해야 한다(shall).
- REQ-3 (REQ-2): IF 필요한 연결이 없으면, THEN 노드는 예외 없이 영문 안내 `No input node is connected.`(출력이면 `No output node is connected.`)를 띄우고 변경 없음 상태(실행이면 기존 오류 반환값)를 돌려줘야 한다(shall).
- REQ-4: When V노드나 회귀 노드가 대화상자를 만들지 못하면, 그 노드는 기존 안내 메시지에 더해 원인 예외의 스택을 stderr에 남겨야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-5: C4.5·연관·순차·신경망·회귀 대화상자는 옛 고정 크기 이상으로 뜨고, 내용에 맞춘 `pack()` 크기가 더 크면 그 크기로 떠야 한다(shall).
- REQ-6: `ModifyPanel`과 `HeaderSetPanel`은 임시 파일을 작업 디렉터리가 아니라 앱 홈의 `xmminer/user` 아래에 써야 한다(shall).
- REQ-7: When 파일 X노드의 서버 트리 선택이 비거나 지워지면, `FileSelectPanel`은 예외 없이 현재 상태를 유지해야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-8: When 프로젝트를 저장하면, `XMMinerFrame`은 저장 파일에 수정 안 됨 상태를 남기고 출력 스트림을 닫아야 한다(shall).
- REQ-9 (REQ-8): IF 쓰기가 실패하면, THEN 그래프의 수정 상태는 저장 전 값으로 돌아가야 한다(shall).
- REQ-10: `XMAppHome`은 POSIX 폴더 이름에 든 `\`를 경로 구분자로 바꾸지 않고, 레거시 `Properties.load(InputStream)`이 같은 경로를 읽도록 `environment.properties`를 써야 한다(shall).
- REQ-11: `xm-client`의 `run`은 상대 `-PminerDir`를 저장소 루트 기준의 절대 경로로 넘겨야 한다(shall).
- REQ-12: `README.md`는 기본 영문 UI, 한국어 실행 인자 `--args=1`, Linux 한글 폰트 필요, 상대 `-PminerDir` 기준을 적어야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `64e23ef71223534c3efe1ea96c853ffcaa57fb01`, `<S>`는 저장소 밖 스크래치 폴더입니다.

- AC-1 (REQ-1): 인자에 따라 언어가 정해지고 창 제목은 영문이다 · verify: `$G :xm-client:test --tests '*XMMinerLanguageTest'` → exit 0(수정 전 레드 기록, 인자 없음 → 0, `1` → 1, `0` → 0); `/usr/bin/grep -naE '"데이터 (추출|계산|분할|삭제|저장)\(|"C45 진행상황"'`로 `XMDNodeSampling.java`·`XMDNodeCalculate.java`·`XMDNodePartitioning.java`·`XMDNodeDataQuery.java`·`XMMNodeC45.java`의 주석이 아닌 줄을 셈 → `0`(수정 전 7)
- AC-2 (REQ-2, REQ-3): 연결되지 않은 노드 10개의 대화상자 열기와 샘플링·분할 실행이 NPE 없이 영문 안내 경로로 간다 · verify: `$G :xm-client:test --tests '*XMNodeConnectionGuardTest'` → exit 0, 실행된 테스트 12개 이상이고 각 테스트가 안내 문구와 반환값을 고정(개정 2판에 추가한 노드 4개와 실행 2개의 수정 전 레드 기록); `/usr/bin/grep -naE '(입력|출력) Data Node가 없'`로 `XMDNodeSampling.java`·`XMDNodePartitioning.java`를 셈 → `0`
- AC-3 (REQ-4): 원인 스택이 stderr에 남는다 · verify: `$G :xm-client:test --tests '*XMNodeGuardCauseTest'` → exit 0(수정 전 레드 기록)
- AC-4 (REQ-5): 고정 크기 줄이 없고, 크기 하한은 `atLeastLegacyDialogSize` 테스트가 고정한다 · verify: `/usr/bin/grep -naE 'setSize\(500 *, *4[0-9]0\)'`로 `XMMNodeC45.java`·`XMMNodeAssociationRule.java`·`XMMNodeSequenceRule.java`·`XMMNodeNeuralNetwork.java`·`XMMNodeRegression.java`를 셈 → `0`, 화면에서는 AC-12 (5)
- AC-5 (REQ-6): 임시 파일이 앱 홈 아래에 생긴다 · verify: `$G :xm-client:test --tests '*ModifyPanelTempPathTest'` → exit 0(수정 전 레드 기록), AC-12 확인 뒤 `git status --porcelain --untracked-files=all -- xm-client | wc -l` → `0`
- AC-6 (REQ-7): 선택이 지워져도 예외가 없다 · verify: `$G :xm-client:test --tests '*FileSelectPanelTest'` → exit 0(clearSelection 케이스의 수정 전 레드 기록)
- AC-7 (REQ-8, REQ-9): 저장본은 수정 안 됨 상태이고, 실패하면 상태가 돌아온다 · verify: `$G :xm-client:test --tests '*XMMinerFrameWriteProjectTest'` → exit 0(수정 전 레드 기록), 스트림 닫힘은 감사에서 try-with-resources를 읽어 확인
- AC-8 (REQ-10): 백슬래시 폴더 경로가 왕복하고, 기존 파일을 원자적으로 지킨다 · verify: `$G :xm-client:test --tests '*XMAppHomeTest'` → exit 0(백슬래시 케이스의 수정 전 레드 기록, 깨진 심볼릭 링크 케이스로 `CREATE_NEW` 고정)
- AC-9 (REQ-11): 상대 경로가 저장소 루트 기준이다 · verify: `env -u DISPLAY -u WAYLAND_DISPLAY timeout 180 $G -q :xm-client:run -PminerDir=build/c5b-rel` 뒤(화면이 없어 프레임 단계에서 끝나는 것은 무시) `test -f build/c5b-rel/environment.properties && test ! -e xm-client/build/c5b-rel; echo $?` → `0`, `pgrep -f xmminer.xmclient.XMMiner | wc -l` → `0`
- AC-10 (REQ-12): README가 실행 규칙을 적는다 · verify: `README.md`에서 `--args=1`, `fonts-nanum` 각각 `grep -cF` → `1` 이상, `grep -c 'make.bat' README.md` → `0`
- AC-11 (REQ-1, REQ-5, REQ-6, REQ-8, REQ-10): 전체 빌드가 통과하고 골든 파일이 그대로다 · verify: `$G build --rerun-tasks` → exit 0, `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden | wc -l` → `0`, `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`
- AC-12 (REQ-1, REQ-3, REQ-5): 사용자가 화면을 확인한다 · verify: 사용자가 `$G :xm-client:run -PminerDir=<S>/check`로 앱을 띄워 다음 항목의 통과 여부를 알려 주고, 그 답을 Result에 기록한다 — (1) 인자 없이 띄우면 메뉴와 툴팁이 영문, (2) `--args=1`이면 메뉴가 한국어이고 한글이 깨지지 않음, (3) 연결하지 않은 연관·순차·신경망·회귀·C4.5·샘플링·분할·열 선택·질의 노드와 V노드를 열면 영어 모드에서도 `No input node is connected.`가 뜨고 대화상자는 뜨지 않음, (4) `xmfiles`의 CSV로 파일 X노드 → V노드 → 각 노드 순서로 연결·설정하면(파일 X노드를 처리·모델 노드에 바로 잇는 것은 레거시 규칙상 거부됨) 노드 대화상자 10개가 모두 뜨고 배너와 C4.5 트리 아이콘이 보임, (5) C4.5·연관·순차·신경망·회귀 대화상자가 잘리지 않음, (6) V노드의 차트 9종(PLOT, SCATTER_PLOT, BAR, STACKING_BAR, AREA, HILO, HILO_OPEN_CLOSE, CANDLE, PIE)이 예외 없이 그려짐(STACKING_BAR의 같은 X, 계열 이름 중복 포함)

## Scope

- write: 이 SPEC, 상위 SPEC의 Plan 후속 작업 줄, `README.md`, `xm-client/build.gradle.kts`(`run` 블록), `xm-client/src/main/java/xmminer/xmclient/` 아래의 `{XMMiner,XMMinerFrame,XMAppHome}.java`, `xmgraph/XMVNode.java`, `xmgraph/xmmnode/{xmmnodeassociationrule/XMMNodeAssociationRule,xmmnodesequencerule/XMMNodeSequenceRule,xmmnodeneuralnetwork/XMMNodeNeuralNetwork,xmmnoderegression/XMMNodeRegression,xmmnodec45/XMMNodeC45}.java`, `xmgraph/xmdnode/{xmdnodesampling/XMDNodeSampling,xmdnodecalculate/XMDNodeCalculate,xmdnodepartitioning/XMDNodePartitioning,xmdnodecolumnselect/XMDNodeColumnSelect,xmdnodedataquery/XMDNodeDataQuery}.java`, `xmgraph/xmxnode/xmxnodefile/filexscr/{ModifyPanel,HeaderSetPanel,FileSelectPanel}.java`, `xm-client/src/test/java/xmminer/xmclient/**`
- read-only: `xm-server/**`, `xm-core/**`, 골든 파일, `xmfiles/**`
- forbidden: 루트 `build.gradle.kts`, `settings.gradle.kts`, `gradle/**`, `.moai/project.yaml`, `.claude/**`
- 테스트와 AC는 사용자의 실제 앱 홈을 건드리지 않고 스크래치 경로만 씁니다.

## Plan

1. 이 SPEC과, 상위 SPEC Plan 18의 C5b/C5c 분할과 줄 번호 보정(`FileSelectPanel.java:576`, `:513`, `HeaderSetPanel.java:84`)을 문서 커밋으로 넣습니다.
2. 실패하는 테스트를 커밋합니다: `XMMinerLanguageTest`, `XMNodeConnectionGuardTest`(빈 `XMGraph`에 노드 6개의 `Edit`, 기대는 headless 안내 경로이고 NPE가 아님), `XMNodeGuardCauseTest`, `ModifyPanelTempPathTest`, `FileSelectPanelTest`(clearSelection 케이스와 기존 파일로 다시 열기), `XMMinerFrameWriteProjectTest`, `XMAppHomeTest`(백슬래시 폴더, 깨진 심볼릭 링크).
3. `XMMiner.languageOf(String[])`: 인자가 없으면 0, 그 밖은 지금처럼 `parseInt`(`XMMiner.java:64-68`).
4. 노드 6개의 `Edit`에 연결 확인과 영문 안내를 넣습니다(`XMMNodeAssociationRule.java:114-121`, `XMMNodeSequenceRule.java:111-118`, `XMMNodeNeuralNetwork.java:249-262`, `XMDNodeSampling.java:313-324`, `XMDNodeColumnSelect.java:171-180`, `XMDNodeDataQuery.java:171-180`). 분할 노드는 이미 막고 있어서 손대지 않습니다.
5. `XMVNode.java:190-193`, `XMMNodeRegression.java:279-282`의 catch에 원인 스택 출력을 한 줄씩 넣습니다.
6. 고정 `setSize` 5줄을 지웁니다(`XMMNodeC45.java:279`, `XMMNodeAssociationRule.java:130`, `XMMNodeSequenceRule.java:127`, `XMMNodeNeuralNetwork.java:269`, `XMMNodeRegression.java:269`).
7. `ModifyPanel.java:23-24`와 `HeaderSetPanel.java:84`의 임시 파일 이름을 앱 홈 아래 경로로 바꿉니다. 이름은 레거시와 같게 둡니다.
8. `FileSelectPanel.java:513-514`는 null이면 돌아가고, `:576-577`은 `getSelectionPath()`로 바꾸고 null이면 null을 돌려줍니다.
9. `XMMinerFrame.writeProject(XMGraph, File)`를 뽑아냅니다: 이전 값을 기억하고 `SetModified(false)`, try-with-resources로 쓰기, 실패하면 이전 값으로 되돌린 뒤 다시 던지기. `m_bModified`는 직렬화되는 필드이므로 쓰기 전 순서는 그대로 둡니다.
10. `XMAppHome.java:77-89`: Windows에서만 `\`를 `/`로 바꾸고, POSIX에서는 `\`를 `\\`로 적습니다.
11. `xm-client/build.gradle.kts`의 `run`: `rootProject.file(it).absolutePath`
12. README와 `XMMinerLoadTest.java:15`의 낡은 주석을 고칩니다.
13. AC-1~AC-11을 실행하고 Result를 적은 뒤, 사용자에게 AC-12 체크리스트를 드립니다.
14. (개정 2판, 1차 화면 확인 뒤) `XMNodeConnectionGuardTest`에 분할·회귀·C4.5·V노드의 `Edit`와 샘플링·분할의 `Run` 케이스를 먼저 레드로 커밋합니다.
15. 같은 `connectionNotice` 이음새로 연결 확인을 넣습니다: `XMDNodePartitioning.java:287,296`(Edit)과 `:403,414`(Run), `XMDNodeSampling.java:425,433`(Run), `XMMNodeRegression.java:265` `GetSchema` 앞, `XMMNodeC45.java:276` `GetSchema` 앞, `XMVNode.java:177` 대화상자 생성 앞. 연결은 됐지만 앞 노드를 실행하지 않은 경우의 `Data was not prepared.`는 그대로 둡니다.
16. AC-2·AC-11을 다시 실행하고 Result를 고친 뒤, 사용자에게 AC-12 (3)~(5)를 다시 확인받습니다.
17. (개정 3판, 2차 화면 확인 뒤) 한글 창 제목 7줄을 다른 노드와 같은 형식의 영문으로 바꿉니다: `XMDNodeSampling.java:343` → `Sampling V1.0`, 진행 창 `XMDNodeSampling.java:377` → `Sampling...`, `XMDNodePartitioning.java:347` → `Partitioning...`, `XMDNodeCalculate.java:210` → `Calculating...`, `XMDNodeDataQuery.java:230,234` → `Deleting Data...`, `Saving Data...`, `XMMNodeC45.java:334` → `C45 Learning...`. 주석 줄은 그대로 둡니다. AC-1·AC-11을 다시 실행합니다.

## Risks

- 한국어 모드에서는 새 영문 안내가 한글 화면에 섞여 보입니다. 영문화를 보류한 결과입니다.
- `setSize`를 지우면 Windows에서 창이 레거시보다 조금 커집니다. 테두리만큼 커지는 것이고, 내용 크기는 그대로입니다.
- `ModifyPanel`은 레거시처럼 `XMXNodeFile`과 같은 임시 파일 이름을 씁니다. 두 쪽이 저장하는 내용은 같은 정보입니다.
- 화면 AC는 사용자가 확인해야 합니다. 창 위치는 WSLg에서 판정하지 않습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 인자가 없으면 영문 UI로 시작한다 | 사용자 답(Interview Q1), 레거시 스크린샷이 영문 | 기본값을 1로 되돌린다 |
| D-2 | 한글 깨짐은 시스템 폰트 설치로 풀고, 하드코딩 한글 영문화는 보류한다 | 사용자 답(Interview Q1) | 영문화 SPEC을 만든다 |
| D-3 | 다국어 데이터 인코딩은 C5c로 나눈다 | 사용자 답(Interview Q2), GEARS 한도 | C5b에 합친다 |
| D-4 | 연결 확인 안내는 영문 리터럴로 쓴다 | 사용자 답(Interview Q3) | 리소스 번들 키로 옮긴다 |
| D-5 | `HeaderSetPanel` 임시 파일도 앱 홈으로 옮긴다 | 사용자 답(Interview Q4) | 그 한 줄을 되돌린다 |
| D-6 | `SetModified(false)`는 쓰기 전에 두고, 실패하면 되돌린다 | 리더 결정: `m_bModified`가 직렬화되어 저장본에 남음(`XMGraph.java:35`) | 쓰기 뒤로 옮긴다 |
| D-7 | 상대 `-PminerDir`는 저장소 루트 기준이다 | 리더 결정: 셸 작업 폴더는 Gradle에서 믿을 수 있게 얻을 수 없음 | xm-client 기준으로 되돌린다 |
| D-8 | 숫자가 아닌 실행 인자는 지금처럼 예외로 둔다 | 리더 결정: 레거시 동작 유지 | 0으로 보고 경고한다 |
| D-9 | 연결이 없을 때만 `No input node is connected.`를 띄우고, 연결됐지만 데이터가 없으면 `Data was not prepared.`를 둔다 | 사용자 답(Interview Q5): 두 경우는 사용자가 할 일이 다름 | 모두 한 문구로 합친다 |
| D-10 | REQ-5를 "옛 고정 크기 이상, `pack()`이 더 크면 그 크기"로 고친다 | 사용자 답(Interview Q6), 감사 지적 N-B | 문구를 되돌린다 |
| D-11 | 파일 X노드 설정 화면 예외 3개는 C5c로 넘긴다 | 사용자 답(Interview Q7) | C5b에 넣는다 |
| D-12 | 창 제목 7줄은 영문으로 바꾼다. 제목 표시줄은 WSLg 창 관리자가 그려서 Java 폰트로는 한글이 보이지 않는다 | 사용자 답(Interview Q8) | 한글 제목으로 되돌린다 |
| D-13 | 대화상자 안의 한글 문구는 보류(D-2)대로 두고, 대화상자가 열리면 AC-12 (4)를 통과로 본다 | 사용자 답(Interview Q9) | 영문화 SPEC을 만든다 |

## Interview

- Q1: 한글 깨짐과 C5b 범위를 어떻게 할까? → A: B + A, 영문화는 보류 (Recommended)
- Q2: 다국어 데이터 인코딩 결함을 어디서 고칠까? → A: C5c로 분리 (Recommended)
- Q3: 연결되지 않은 노드를 열 때 띄울 안내 문구는? → A: 영문 리터럴 (Recommended)
- Q4: `HeaderSetPanel`의 임시 파일도 C5b에서 앱 홈 아래로 옮길까? → A: 넣는다 (Recommended)
- Q5: 분할·회귀·C4.5·V노드와 샘플링 실행의 연결 안내 통일을 C5b 범위에 넣을까? → A: 범위 추가 승인 (Recommended)
- Q6: REQ-5 문구를 실제 동작에 맞게 고칠까? → A: 문구 수정 승인 (Recommended)
- Q7: 로그에서 찾은 파일 X노드 설정 화면 예외 3개는 어디서 고칠까? → A: C5c에서 (Recommended)
- Q8: WSLg 제목 표시줄에서 깨지는 한글 창 제목은 어디까지 영문으로 바꿀까? → A: 창 제목 7줄 모두 (Recommended)
- Q9: 대화상자 안 한글 문구는 보류대로 두고, 제목을 고친 뒤 AC-12 (4)를 통과로 볼까? → A: 보류 유지, 4번 통과 (Recommended)

## Result

검증 기준: 브랜치 `spec/client-ui-english-dialogs-20261223`, head `e62cb390716a9f4dc371fc81c81baf0c73e31449`, 기준선 `64e23ef71223534c3efe1ea96c853ffcaa57fb01`, 2026-12-23 구현 에이전트가 AC-1~AC-11을 실행했습니다. 커밋: `15aedae` SPEC, `1c1fff1` 실패하는 테스트와 동작이 같은 이음새(`languageOf`, `writeProject`), `25282dd` 기본 영문, `d325711` 노드 6개 연결 확인·원인 스택 2곳·`setSize` 5줄 삭제, `860cc90` `ModifyPanel`·`HeaderSetPanel` 임시 파일과 `FileSelectPanel` null 처리, `24057be` `writeProject`, `6c97b26` `XMAppHome` 백슬래시와 `run`의 `rootProject.file`, `e62cb39` README와 `XMMinerLoadTest` 주석.

- AC-1: met — `XMMinerLanguageTest` 4개 통과(수정 전 레드: 인자 없음 → 1).
- AC-2: met — `XMNodeConnectionGuardTest` 10개 통과(수정 전 레드: NPE, `XMMNodeAssociationRule.java:121` 등 계획과 같은 줄).
- AC-3: met — `XMNodeGuardCauseTest` 2개 통과(수정 전 레드: stderr에 원인 없음).
- AC-4: met — 고정 `setSize` 줄 0.
- AC-5: met — `ModifyPanelTempPathTest` 2개 통과(수정 전 레드: 작업 디렉터리 경로), `git status -- xm-client` 0(AC-12 뒤 다시 확인).
- AC-6: met — `FileSelectPanelTest` 6개 통과(수정 전 레드: `FileSelectPanel.java:514` NPE).
- AC-7: met — `XMMinerFrameWriteProjectTest` 3개 통과(수정 전 레드: 실패 때 상태가 돌아오지 않음).
- AC-8: met — `XMAppHomeTest` 9개 통과, 건너뜀 0(수정 전 레드: `a\b`가 `a/b`로 바뀜; 깨진 심볼릭 링크 케이스 실행됨).
- AC-9: met — 상대 `build/c5b-rel`이 저장소 루트 아래에 생기고 `xm-client/build/c5b-rel`은 없음, 남은 프로세스 0.
- AC-10: met — README의 `--args=1` 1, `fonts-nanum` 1, `make.bat` 0.
- AC-11: met — `build --rerun-tasks` exit 0(테스트 114개: core 1, server 37, client 76, 실패 0), 골든 diff 0, 작업 트리 깨끗함.
- 개정 2판(2026-12-23, head `ca6f843`): `715b0c1` 실패하는 테스트, `ca6f843` 분할·회귀·C4.5·V노드 연결 확인과 샘플링·분할 실행 안내. AC-2 다시 met — `XMNodeConnectionGuardTest` 29개 통과(테스트 커밋 `715b0c1`은 `connectionNotice`가 없어 컴파일에서 실패함; 구현 에이전트가 커밋하지 않은 이음새만 넣은 상태에서 어서션 레드 9개를 봤다고 보고함 — HeadlessException 7개, 연결 없는 샘플링 Run이 finally `XMDNodeSampling.java:514`에서 던진 NPE 2개 — 그 실행 로그는 커밋에 없고, 감사가 변이 M1·M2·M4로 같은 종류의 레드를 다시 확인함), 두 파일의 한글 연결 문구 0줄. AC-11 다시 met — `build --rerun-tasks` exit 0(core 1, server 37, client 101, 실패 0), 골든 diff 0, 작업 트리 깨끗함. `XMNodeGuardCauseTest`는 입력 V노드를 이어 대화상자 생성 실패 경로를 그대로 검사합니다.
- 개정 3판(2026-12-23, head `509e8b5`): 창 제목 7줄 영문화. AC-1 다시 met — 한글 창 제목 grep 7 → 0, `XMMinerLanguageTest` 4개 통과. AC-11 다시 met — `build --rerun-tasks` exit 0(core 1, server 37, client 101, 실패 0), 골든 diff 0, 작업 트리 깨끗함. `XMDNodeSampling.java:343`은 `git diff --check`가 잡은 공백+탭 들여쓰기를 공백 4칸으로 바꿨습니다.
- AC-12: met — 3차 확인(2026-12-23, head `326b627`, 코드는 `509e8b5`와 같음): Sampling 제목 `Sampling V1.0` pass, 대화상자 10개 모두 열림(영문 모드에서도 내부 레이블은 한글이며 D-13에 따라 영문화 보류 대상). 1·2차 결과와 합쳐 (1)~(6) 모두 통과. 창이 왼쪽 위에 뜨는 것은 Non-goals대로 판정하지 않음. 2차 확인(2026-12-23, head `bb5e905`): (3) pass, (4) partial — 사용자 보고는 "Regression, Data 빼고 모두 한글로 표시됨"(10개가 모두 열렸는지는 다음 확인에서 받음), 내용 한글은(D-13에 따라 보류 대상), Sampling 제목이 깨지고 다른 노드와 형식이 다름(Plan 17), (5) pass. 1차 확인(2026-12-23, head `2bf4ceb`): (1) pass, (2) pass, (3) fail — 분할은 한글 `입력 Data Node가 없습니다 !`, 회귀·V노드는 `Data was not prepared.`, C4.5는 연결 안내 없이 대화상자가 뜨고 영문 모드인데 한글이 보임(개정 2판 Plan 14-15), (4) partial — V노드만 연결됨, 나머지는 `Can't create the edge`(파일 X노드를 처리·모델 노드에 바로 이으면 레거시 규칙 `XMGraph.java:350`이 거부함, V노드를 거쳐 다시 확인), (5) partial — C4.5만 확인(잘리지 않음), 나머지는 (4) 때문에 못 봄, (6) pass. 창이 왼쪽 위에 뜨는 것은 Non-goals대로 판정하지 않음.
- 참고(AC 아님): 화면 스모크 `timeout 60 … :xm-client:run` → 124, Exception 0. `FileSelectPanel.java:464` 호출부에 선택이 없으면 상태를 바꾸지 않는 조건을 더했습니다(REQ-7). `moai check affected main..HEAD`는 프로필에 `checks`가 없어 `not_run`입니다. 실제 앱 홈은 만들지 않았습니다.
