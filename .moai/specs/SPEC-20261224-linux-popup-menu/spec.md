---
id: SPEC-20261224-linux-popup-menu
title: "Linux에서 그래프 패널 오른쪽 클릭 메뉴가 뜨지 않는 결함 수정"
status: completed
revision: 1
created: 2026-12-24
approval: {by: user, at: 2026-12-24, basis: "승인 (Recommended)", digest: "sha256:22907f05503248afd9418c05b5151b0589e895dbb256fa648d8228ac44a73ebe"}
parent: SPEC-20261222-java21-gradle-migration
---

# Linux에서 그래프 패널 오른쪽 클릭 메뉴가 뜨지 않는 결함 수정

## Intent

C8a 화면 확인(AC-8)에서 "오른쪽 클릭 메뉴가 전혀 안 됨"이 보고됐습니다. 그래서 노드의 Properties·Rename·Run·Show Tree·Show Result를 쓸 수 없고, 연관 규칙 결과와 C4.5 트리를 확인하지 못했습니다.

원인은 레거시 코드입니다. `XMMinerFrame.graphPanel_mouseReleased`(`XMMinerFrame.java:2196`)는 마우스를 놓을 때 `e.isPopupTrigger()`가 true일 때만 메뉴를 띄웁니다. Windows는 놓을 때 팝업 트리거를 알리지만 Linux(X11, WSLg)는 누를 때 알리므로, Linux에서는 놓을 때 값이 늘 false이고 메뉴가 뜨지 않습니다. C8a와는 관계없습니다(이 파일의 마지막 변경은 C5b `24057be`).

마우스를 놓을 때, 팝업 트리거이거나 오른쪽 버튼이면 메뉴를 띄우도록 고칩니다. 그 밖의 클릭 동작(선택, 끌기, 노드 추가, 연결, 두 번 클릭 편집)은 바꾸지 않습니다.

## Docs

- README와 NOTICE는 바꾸지 않습니다.

## Non-goals

- 메뉴 항목과 메뉴 문구, 노드 대화상자 내용
- 표 셀 편집기(`JComponentCellEditor`)의 이벤트 전달
- C8a AC-8 후속 확인 자체(이 SPEC이 머지된 뒤 C8a SPEC에서 기록)

## Requirements

- REQ-1: When 그래프 패널에서 마우스 버튼을 놓을 때 그 이벤트가 팝업 트리거이거나 오른쪽 버튼이면, 클라이언트는 놓은 위치의 노드·화살표·빈 곳에 맞는 오른쪽 클릭 메뉴를 띄워야 한다(shall). · failure: none — 메뉴를 띄우는 것은 Swing 호출이라 실패 경로가 없음
- REQ-2: 왼쪽 버튼을 놓을 때의 동작(선택, 끌기, 노드 추가, 연결)은 수정 전과 같아야 한다(shall).
- REQ-3: When 오른쪽 버튼을 놓아 메뉴를 띄우면, 클라이언트는 끌기·연결 상태를 남기지 않아야 한다(shall). · failure: none — 상태 필드를 되돌리는 것뿐임

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `c4a8634dd5e166182126c3cb8df75c36338d166a`입니다.

- AC-1 (REQ-1, REQ-2, REQ-3): 메뉴 판정 · verify: `$G :xm-client:test --tests '*GraphPanelPopupTest'` → exit 0(오른쪽 버튼 놓기·팝업 트리거 놓기는 메뉴 요청, 왼쪽 버튼 놓기는 아님, 오른쪽 버튼으로 메뉴를 띄운 뒤 끌기 상태가 남지 않음; 수정 전 레드 기록)
- AC-2 (REQ-2): 범위 · verify: `git diff --name-only <base>..HEAD -- xm-client/src/main/java | wc -l` → `1`(`XMMinerFrame.java`만); `$G build --rerun-tasks` → exit 0; `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-3 (REQ-1): 사용자가 화면을 확인한다 · verify: `$G :xm-client:run -PminerDir=/tmp/claude-1000/c8w/ac8/h`에서 노드·화살표·빈 곳의 오른쪽 클릭 메뉴가 뜨고, 사용자가 결과를 알려 주면 Result에 기록한다(C8a AC-8 후속 확인과 함께 함).

## Scope

- write: 이 SPEC, 상위 SPEC Plan 18 줄, `xm-client/src/main/java/xmminer/xmclient/XMMinerFrame.java`, `xm-client/src/test/java/xmminer/xmclient/**`
- read-only: 그 밖의 모든 소스, 골든 파일, `xmfiles/**`
- forbidden: `gradle/wrapper/**`, `.moai/project.yaml`, `.claude/**`, `gradle/libs.versions.toml`

## Plan

1. 이 SPEC을 문서 커밋으로 넣습니다.
2. 판정을 테스트할 수 있게 `XMMinerFrame`에 패키지 범위의 정적 판정 메서드를 두고(동작은 그대로), 실패하는 테스트를 따로 커밋하고 레드를 기록합니다.
3. 판정에 오른쪽 버튼을 더하고, 메뉴를 띄운 뒤 끌기·연결 상태를 되돌립니다.
4. AC-1·AC-2를 실행하고 사용자 화면 확인(AC-3)을 요청합니다.

## Risks

- 팝업 트리거가 누를 때와 놓을 때 모두 오는 플랫폼에서는 놓을 때 한 번만 띄우므로 메뉴가 두 번 뜨지 않습니다. 누를 때는 지금처럼 메뉴를 띄우지 않습니다.
- 오른쪽 버튼을 누르면 지금처럼 `graphPanel_lMousePressed`가 불려 노드가 선택됩니다. 메뉴 대상 노드를 정하는 데 필요한 동작이라 유지합니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 놓을 때 `e.isPopupTrigger() || SwingUtilities.isRightMouseButton(e)`이면 메뉴를 띄운다 | 사용자 답(Interview Q1); Linux는 누를 때 팝업 트리거를 알림 | 누를 때도 판정한다 |

## Interview

- Q1: Linux에서 오른쪽 클릭 메뉴가 뜨지 않는 레거시 결함(`XMMinerFrame.java:2196`)을 어떻게 할까? → A: 작은 SPEC으로 지금 고침 (Recommended)

## Result

검증 기준: head `32f4b73`, 기준선 `c4a8634`. 커밋: `008f25a` 판정 메서드 `isPopupRelease`와 상태 정리 `endGraphClick()` 골격(동작 그대로), `3b44ddc` 실패하는 테스트, `32f4b73` 수정.

- AC-1: met — `GraphPanelPopupTest` 6개 통과(수정 전 3개 레드: 오른쪽 버튼 놓기 판정, 오른쪽 버튼으로 메뉴가 뜸, 팝업 트리거로 메뉴를 띄운 뒤 `m_bClickDown`이 남음). 변이 3개(오른쪽 버튼 조건 제거, 왼쪽 버튼에도 메뉴, 상태 정리 제거) 모두 잡힘.
- AC-2: met — 클라이언트 main 변경 1개(`XMMinerFrame.java`), `build --rerun-tasks` exit 0(core 1, server 184, client 141, 실패 0), 작업 트리 깨끗함, `moai trailer-check` ok.
- AC-3: met — 사용자 화면 확인(2026-12-24): 노드·화살표·빈 곳 오른쪽 클릭 메뉴가 뜸, Data 노드가 아닌 노드의 Rename Pass. C4.5 메뉴가 실행 방식에 따라 "Show Tree" 또는 "Show Rule"을 보이는 것은 레거시 설계(`XMMNodeC45.java:725-760`). 감사(head `edd858f`) PASS, 비차단 6건(추가·연결 도구가 오른쪽 클릭으로 SELECT로 풀림, 오른쪽 더블클릭이 Edit를 엶(레거시와 같음), 화살표 메뉴·왼쪽 놓기 생략·트리거 단독을 고정하는 테스트 없음, 테스트의 `Unsafe.allocateInstance`) — 상위 Plan 18에 기록.
- 상태 정리: 메뉴를 띄운 뒤 왼쪽 버튼을 놓을 때와 같게 `m_drawAction`을 SELECT로, 커서를 기본으로, `m_bClickDown`·`m_bRoamFirst`를 false로 되돌립니다. `m_clickNode`·`m_clickArc`는 메뉴 항목이 쓰므로 남깁니다. 동작 변화: 노드 추가 도구를 고른 채 오른쪽 클릭하면 도구가 SELECT로 풀립니다.
- 테스트는 headless에서 `XMMinerFrame` 생성자를 부를 수 없어 `Unsafe.allocateInstance`로 객체를 만들고 실제 `graphPanel_mouseReleased`를 부릅니다(`@cc:careful`).
