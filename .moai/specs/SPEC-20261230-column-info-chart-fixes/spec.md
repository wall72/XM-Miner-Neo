---
id: SPEC-20261230-column-info-chart-fixes
title: "컬럼 정보 창·DATE 색인·차트 창 결함 수정"
status: completed
revision: 2
created: 2026-12-30
approval: {by: user, at: 2026-12-30, basis: "Date 가 설정된 경우에만 아래 Date Pattern 이 Enable 하도록 수정해", digest: "sha256:ac8032ad312b821955a02385ae3285ce8090efaf4a9a0affcb4ffed10b41f818"}
---

# 컬럼 정보 창·DATE 색인·차트 창 결함 수정

## Intent

컬럼 정보 창이 저장한 날짜 패턴을 덮어쓰고, 방향키로 행을 옮기거나 '사용 안 함' 행을 고를 때 화면이 선택한 행과 어긋납니다. DATE 컬럼이 2개 이상이면 추출 색인이 틀리고, 데이터 노드의 차트 창은 차트의 일부만 보입니다. 이 다섯 가지를 고칩니다.

## Docs

DATE 컬럼이 2개 이상인 파일을 이전 판에서 추출했다면 파일 노드를 다시 실행해야 합니다. 차트는 창 크기를 따라 커지고 줄어듭니다.

## Non-goals

- 쉼표가 든 값이 연관·순차 규칙에 미치는 영향
- `Crtical change` 안내 개선
- 샘플 CSV 복사
- 프로젝트 저장의 안전성
- 잘못 입력한 날짜 패턴의 검증
- 표의 타입 칸을 직접 고쳤을 때 오른쪽 타입 콤보를 다시 맞추는 일
- 여러 행을 고른 상태의 라디오 표시
- 이미 추출한 색인 파일의 자동 복구
- 차트 창 크기 입력값의 저장

## Requirements

- REQ-1: When 컬럼 정보 창을 열거나 되돌리면, 창은 노드에 저장된 날짜 패턴을 날짜 칸에 보여야 한다(shall).
- REQ-2 (REQ-1): IF 저장된 패턴이 권장 목록에 없으면, THEN 창은 '사용자 편집'을 선택하고 그 패턴을 입력란에 보여야 한다(shall).
- REQ-3: 컬럼 정보 창은 날짜 칸을 바꾸지 않고 확인하면 저장된 패턴을 그대로 유지해야 한다(shall).
- REQ-4: 파일 노드의 추출은 모든 DATE 컬럼의 색인 길이를 데이터에 쓴 바이트 수와 같게 기록해야 한다(shall).
- REQ-5: When 마우스나 키보드로 선택 행이 바뀌면, 컬럼 정보 창의 수정 영역·Enumeration 목록·데이터 샘플 열 선택은 선택한 행을 가리켜야 한다(shall).
- REQ-6 (REQ-5): IF 선택한 행이 없거나 둘 이상이면, THEN 창은 Enumeration 목록 편집을 막아야 한다(shall).
- REQ-7: 컬럼 정보 창의 '사용'·'사용안함' 라디오는 선택한 한 행의 사용 여부(표에서 직접 바꾼 값 포함)를 보여야 한다(shall).
- REQ-8: When 차트 창 크기가 바뀌면, 차트 창은 차트를 창 크기에 맞춰 키우고 줄여야 한다(shall).
- REQ-9 (REQ-8): IF 쌓인 차트의 최소 높이 합이 보이는 높이보다 크면, THEN 차트 창은 세로 스크롤로 모든 차트를 보여야 한다(shall).
- REQ-10: When 차트나 도수 차트의 보기를 누르면, 차트 창은 화면 작업 영역을 넘지 않는 범위에서 Window Width·Height 입력값의 크기로 열려야 한다(shall).
- REQ-11 (REQ-10): IF 입력값이 숫자가 아니거나 0 이하이면, THEN 차트 창은 화면 작업 영역 안의 기본 크기로 열려야 한다(shall).
- REQ-12: 차트와 도수 차트의 Window Width·Height 입력란은 기본값으로 1100·900을 보여야 한다(shall).
- REQ-13: 컬럼 정보 창은 선택한 행이 있고 모두 DATE 타입일 때에만 날짜 패턴 칸을 사용할 수 있게 해야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-1, REQ-2, REQ-3): 목록에 있는 패턴과 없는 패턴이 열기·되돌리기 뒤에 보이고, 그대로 확인하면 유지 · verify: `$G :xm-client:test --tests '*HeaderSetPanelTest'` → exit 0
- AC-2 (REQ-4): `yyyy-MM-dd HH:mm` DATE 두 컬럼(빈 값 행 포함)과 뒤따르는 STRING 컬럼이 그대로 읽힘 · verify: `$G :xm-server:test --tests '*FileNodeDateIndexTest'` → exit 0
- AC-3 (REQ-5, REQ-6, REQ-7): 마우스 처리를 부르지 않고 선택만 바꿔도 화면이 따라가고, 목록 추가는 선택한 행에 적용 · verify: `$G :xm-client:test --tests '*HeaderSetPanelTest'` → exit 0
- AC-4 (REQ-8, REQ-9): 보이는 높이가 충분할 때와 부족할 때 차트 묶음의 크기 추종 판정 · verify: `$G :xm-client:test --tests '*XMDialogChartTest'` → exit 0
- AC-5 (REQ-10, REQ-11, REQ-12): 창 크기 계산(입력값, 화면 초과, 잘못된 값, 기본값 상수) · verify: `$G :xm-client:test --tests '*XMDialogChartTest'` → exit 0
- AC-6 (REQ-4): 전체 통과, 골든 파일 변화 없음 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code 7b31924 -- xm-server/src/test/resources/golden` → exit 0
- AC-7 (REQ-1, REQ-5, REQ-7, REQ-8, REQ-10, REQ-12): 사용자가 화면을 확인합니다(패턴 유지, 방향키 이동, 라디오, 차트 창 크기 조절, 원형 차트 두 개, 입력값 적용) · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>` 뒤 사용자 답
- AC-8 (REQ-13): 선택 없음·다른 타입·DATE·여러 행·표에서 타입 변경·되돌리기에서 날짜 칸의 사용 가능 여부 · verify: `$G :xm-client:test --tests '*HeaderSetPanelTest'` → exit 0

## Scope

- write: 이 SPEC, `README.md`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile/filex/ExtractRunner.java`, `xm-server/src/test/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/HeaderSetPanel.java`, `xm-client/src/main/java/xmminer/xmclient/xmlib/XMDialogChart.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/XMDialogVNode.java`, `xm-client/src/test/**`
- read-only: `xm-client/src/main/java/xmminer/xmclient/xmlib/XMChartFactory.java`, `xm-core/**`, `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다.

1. `FileNodeDateIndexTest`로 재현한 뒤, `ExtractRunner`가 변환한 DATE마다 색인 길이를 갱신하고 `datechecked`와 읽히지 않는 루프를 지웁니다. 테스트는 16자 패턴을 씁니다(10자 패턴은 초 값과 길이가 같아 결함이 가려짐).
2. `HeaderSetPanelTest`에 선택만 바꾸는 테스트를 더한 뒤 선택 모델 리스너를 붙입니다. 기존 마우스 처리는 남깁니다.
3. 라디오 테스트를 더한 뒤, 값에 맞는 라디오를 선택하고 표의 사용 여부 변경에도 맞춥니다.
4. 날짜 패턴 테스트를 더한 뒤, 열기와 되돌리기에서 저장된 패턴으로 날짜 칸을 채웁니다.
5. `XMDialogChartTest`를 먼저 쓰고, `XMDialogChart`에 창 크기를 따르는 차트 패널(차트당 최소 480x360)과 창 크기 계산을 두며, `XMDialogVNode`의 두 호출부와 입력란 기본값을 바꿉니다.
6. README에 DATE 재추출 안내를 더합니다.
7. 전체 빌드, 감사, 화면 확인, Result.

## Risks

- 선택 리스너는 표 모델을 바꿀 때(되돌리기, '다른 파일 참고')에도 불립니다. 선택 0행을 처리하지 않으면 잘못된 인덱스를 씁니다.
- 라디오와 표 모델이 서로를 갱신합니다. 같은 값이면 이벤트가 끊기는지 테스트로 확인합니다.
- 차트 패널의 선호 크기를 줄이면 `pack()` 크기가 달라지므로 스크롤 영역의 선호 크기를 함께 정합니다.
- `XMDialogChart`(JDialog)는 headless 테스트에서 만들 수 없어 패널과 계산만 자동 테스트하고, 창 동작은 화면 확인에 맡깁니다.
- 차트 창이 2048x1536보다 크면 JFreeChart가 그림을 늘려 그립니다.
- DATE 2개 이상으로 이미 추출한 데이터는 다시 실행하기 전까지 틀린 채로 남습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 차트가 창 크기를 따르고 기본 창을 키움 | 창만 키우면 창을 줄이거나 작은 화면에서 다시 잘림 | 차트 패널 교체를 되돌림 |
| D-2 | 기본 창 1100x900, 화면 작업 영역으로 자름 | 측정한 `pack()` 크기 1103x889에 가까움 | 기본값 상수 |
| D-3 | 차트당 최소 480x360 | 차트 두 개가 겹쳐도 읽을 수 있는 크기 | 상수 |
| D-4 | 저장된 패턴이 비어 있으면 `yyyy-MM-dd` 선택 | 새 노드의 기본값과 같음 | 한 줄 |
| D-5 | 이전 색인은 복구하지 않고 README로 안내 | 다시 실행하면 고쳐짐 | 해당 없음 |

## Interview

- Q1: 이 SPEC(revision 1, sha256:45992aae208a195550997bb846f8dbe09b773853aef7001bc29ce7a01368024b)을 승인할까? → A: 승인 (Recommended)
- Q2: 화면 확인 결과와 추가 요청 → A: All Pass. "Date 가 설정된 경우에만 아래 Date Pattern 이 Enable 하도록 수정해" (REQ-13 추가, revision 2)

## Result

자동 검사는 `6817473`에서 잰 값입니다. 전체 빌드 `./gradlew --no-daemon -q build --rerun-tasks`는 exit 0, 테스트는 core 11·server 509·client 571개이고 실패·오류·건너뜀은 0입니다. 결과 XML은 각 모듈의 `build/test-results/test/`에 있습니다. 수정 전 실패는 테스트 커밋의 메시지에 적은 기록이며, SYNC에서 다시 돌리지는 않았습니다.

- AC-1: met — `HeaderSetPanelTest` 24개 통과(`aListedDatePatternIsShownAndKept`, `anUnlistedDatePatternIsShownAsTypedAndKept`, `anEmptyDatePatternSelectsTheDefault`, `undoShowsTheOpenedListedPatternAgain`, `undoShowsTheOpenedTypedPatternAgain`). 테스트 커밋 `611589b`(새 테스트 5개 실패) 뒤 수정 커밋 `7b294e3`
- AC-2: met — `FileNodeDateIndexTest` 1개 통과. 테스트 커밋 `7923de2`(실패) 뒤 수정 커밋 `5fef8b4`
- AC-3: met — `HeaderSetPanelTest` 24개 통과. 선택 변경은 테스트 커밋 `a17c552`(새 테스트 3개 실패) 뒤 `d7fb7ee`, 라디오는 `c73ea7a`(새 테스트 3개 실패) 뒤 `ef27209`
- AC-4: met — `XMDialogChartTest` 19개 통과(`chartsGrowAndShrinkWithTheViewport`, `stackedChartsShareTheHeightWhenTheyFit`, `stackedChartsScrollVerticallyWhenOnePixelShort`). 테스트 커밋 `74f3097`(19개 중 17개 실패) 뒤 수정 커밋 `2462966`. `74f3097`은 테스트가 부를 진입점을 당시 동작 그대로 함께 두었고, `2462966`은 `pack()` 크기 테스트가 뷰포트를 보도록 고쳤습니다
- AC-5: met — `XMDialogChartTest` 19개 통과(`windowUsesTheEnteredSize`, `windowIsClampedToTheWorkArea`, `windowFallsBackToTheDefaultSize`, `defaultWindowSizeIs1100By900`). 커밋 순서는 AC-4와 같습니다
- AC-6: met — 위 전체 빌드 exit 0, `git diff --exit-code 7b31924 -- xm-server/src/test/resources/golden` exit 0
- AC-7: met — 사용자 답 "All Pass" (2026-12-30, `5368adc`)
- AC-8: met — 사용자 답 "확인했어. 완료하고 푸시해." (2026-12-30, 켜지는 기준인 '선택한 행이 있고 모두 DATE'를 알린 뒤). 독립 재감사 차단 없음. 테스트 커밋 `1fd43c1`(31개 중 6개 실패) 뒤 수정 커밋 `911fd51`. `911fd51`에서 전체 빌드 exit 0(core 11·server 509·client 578, 실패 0), 골든 파일 변화 없음

### 한계와 남은 것

- 차트 창 너비가 차트 최소 너비 480보다 좁으면 가로 스크롤 막대가 생깁니다. REQ-9에 없는 동작이며, D-3의 최소 크기를 지키려는 것입니다.
- 차트 창은 메인 창이 있는 화면에 놓입니다.
- 작업 영역에서 inset을 빼는 계산은 단위 테스트로만 확인했습니다. WSLg는 inset을 0으로 알려 줍니다.
- `XMDialogVNode`의 버튼 경로(입력란 기본값과 두 호출부)는 소스를 훑는 테스트로만 확인했습니다.
- 표의 타입 칸을 직접 고치면 오른쪽 타입 콤보는 다시 맞추지 않습니다(Non-goals). 재현해 보지는 않았습니다.
- DATE 컬럼이 2개 이상인 데이터를 이미 추출했다면 파일 노드를 다시 실행하기 전까지 틀린 채로 남습니다.
