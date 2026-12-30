---
id: SPEC-20261230-ui-language-data-nodes
title: "데이터 노드·표·차트 창의 화면 언어 통일"
status: completed
branch: spec/ui-language-data-nodes-20261231
revision: 1
created: 2026-12-30
approval: {by: user, at: 2026-12-31, basis: "승인 (Recommended)", digest: "sha256:77082a22c63ae0edc055b4cd2595ec6bb4e931ed440006e25fcc7ebe4f001733"}
---

# 데이터 노드·표·차트 창의 화면 언어 통일

## Intent

데이터 노드 5종(D), 데이터 보기 노드(V)와 그 표·차트·통계·진행 창에는 언어와 관계없이 한글과 영문이 섞여 있습니다. 예를 들어 한글 모드에서도 표 창 메뉴가 File, Print, Close입니다. 이 창들의 문구를 실행 언어로 통일합니다. 2단계의 뒷부분(2b)입니다.

## Docs

`--args=ko`이면 데이터 노드와 표·차트·통계 창이 한글로, 그 밖에는 영문으로 보입니다. 차트 우클릭 메뉴의 속성 편집(Properties) 항목은 없어집니다.

## Interview

- Q1: 한글 모드의 용어 범위는? → A: 약어·고유명만 영문으로 둡니다. URL, ID, KB, X·Y, PNG·SVG·PDF도 약어로 둡니다.
- Q2: 번역 대상은? → A: 화면에 보이는 것 전부. 데이터 값, 컬럼 타입명, 저장·내보내기 파일 내용, 콘솔 로그는 그대로 둡니다.
- Q3: 차트의 'Properties...' 메뉴는? → A: 라이브러리에 한국어가 없으므로 메뉴 항목을 끕니다.

## Decisions

- D-1: 문구는 `XMText`에 `dnode.*`, `vnode.*`, `lib.*`, `chart.*` 키로 둡니다. 지금 영문인 문자열은 En 번들에 글자 그대로 옮깁니다.
- D-2: `serialVersionUID`가 없는 직렬화 클래스는 메서드 본문만 바꿉니다. static 필드를 `XMText`로 초기화하지 않고, private가 아닌 멤버를 더하지 않습니다.
- D-3: 값으로 쓰는 문자열(차트 종류, `<NONE>`, `Chart 1`, `and`/`or`, `true`/`false`, 타입명)은 그대로 두고, 필요하면 렌더러에서 표시만 번역합니다.
- D-4: 통계 표의 화면 머리글은 번역하고 CSV 저장 머리줄은 영문 그대로 둡니다.
- D-5: 차트 우클릭 메뉴는 `Locale.setDefault` 없이 `ChartPanel`의 문구 자원을 바꿔 선택 언어로 보입니다. 속성 편집 항목은 두 언어 모두 끕니다.

## Non-goals

- M 노드 창과 서버가 보내는 문구(3단계). 표 창(`XMDialogTable`)은 M 노드도 쓰므로 그 메뉴는 함께 바뀝니다.
- 검색 조건 문법(`and`/`or`)의 번역
- 인쇄 창의 언어

## Requirements

- REQ-1: D 노드의 안내·설정·진행 창은 선택한 언어의 문구만 보여야 한다(shall). 서버가 보낸 문구는 제외합니다.
- REQ-2: V 노드 창과 표·차트·통계 창(메뉴 포함)은 선택한 언어의 문구만 보여야 한다(shall). 서버가 보낸 문구는 제외합니다.
- REQ-3: When 차트를 우클릭하면, 메뉴와 하위 메뉴는 선택한 언어로 보이고 속성 편집 항목은 없어야 한다(shall). · failure: none — 메뉴 문구가 빠지면 AC-4가 실패합니다
- REQ-4: 언어를 바꿔도 값으로 쓰는 문자열, 조건식, 저장·내보내기 파일 내용은 그대로여야 한다(shall).
- REQ-5: 한글 모드와 영문 모드에서 고정 크기 컴포넌트의 글자는 잘리지 않아야 한다(shall).
- REQ-6: 기존 저장 프로젝트는 그대로 열려야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `C`는 `xm-client/src/main/java/xmminer/xmclient`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-1, REQ-2): En·Ko 키가 같고, En에 한글이 없고, Ko의 영문뿐인 값은 허용 약어뿐 · verify: `$G :xm-client:test --tests '*XMTextTest'` → exit 0
- AC-2 (REQ-1): D 노드 안내와 표 머리글이 선택 언어 · verify: `$G :xm-client:test --tests '*DNodeLanguageTest' --tests '*XMNodeConnectionGuardTest' --tests '*ColumnSelectRunTest'` → exit 0
- AC-3 (REQ-2, REQ-4): 콤보·셀 표시는 선택 언어이고 모델 값은 그대로이며, 통계 머리글은 번역되고 CSV 머리줄은 영문 · verify: `$G :xm-client:test --tests '*VNodeLanguageTest' --tests '*CsvExportLineTest' --tests '*XMChartFactoryTest'` → exit 0
- AC-4 (REQ-3): JVM locale이 ko여도 영문 모드 차트 메뉴는 영문, 한글 모드는 한글이며 속성 편집 항목이 없고 `Locale.getDefault()`는 그대로 · verify: `$G :xm-client:test --tests '*ChartMenuLanguageTest'` → exit 0
- AC-5 (REQ-1, REQ-2): 대상 코드에 한글 리터럴이 남지 않음 · verify: `/usr/bin/grep -rnaP '"[^"]*[가-힣][^"]*"' C/xmgraph/xmdnode C/xmlib C/xmgraph/XM*.java | /usr/bin/grep -avP ':\d+:\s*(//|\*|/\*)|System\.(out|err)\.print'` → 0줄
- AC-6 (REQ-1, REQ-2): 표·차트·통계 창의 메뉴 문구 하드코딩이 남지 않음 · verify: `/usr/bin/grep -rnaE 'setText\("(File|Print|Print\.\.\.|Close)"' C/xmlib C/xmgraph/xmdnode C/xmgraph/XM*.java` → 0줄
- AC-7 (REQ-6): 직렬화 UID가 유지되고 옛 저장본이 열림 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest'` → exit 0
- AC-8 (REQ-1, REQ-2, REQ-4): 전체 통과, 서버·계약·core 무변경 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code ee02e4e -- xm-server xm-api xm-core` → exit 0
- AC-9 (REQ-1, REQ-2, REQ-3, REQ-5): 사용자가 두 언어로 D 노드 5종 창, V 노드의 탭, 표·차트·통계·진행 창, 차트 우클릭 메뉴를 확인 · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-client/src/main/java/xmminer/xmclient/XMText_En.java`, `xm-client/src/main/java/xmminer/xmclient/XMText_Ko.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmdnode/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/*.java`, `xm-client/src/main/java/xmminer/xmclient/xmlib/**`, `xm-client/src/test/**`
- read-only: `xm-server/**`, `xm-api/**`, `xm-core/**`, `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다.

1. `DNodeLanguageTest`, `VNodeLanguageTest`, `ChartMenuLanguageTest`를 더합니다.
2. D 노드 안내 문구와 창 제목을 옮깁니다.
3. D 노드 설정 창, 표 머리글, 진행 창을 옮깁니다.
4. V 노드 창을 옮기고 `XMDialogVNode_Res_En/Ko`를 `XMText`로 합칩니다.
5. 통계·표·차트·진행 창을 옮깁니다.
6. 차트 우클릭 메뉴의 문구 자원을 바꾸고 속성 편집 항목을 끕니다.
7. 잘림을 고치고, 전체 빌드, 감사, 화면 확인, Result.

## Risks

- 빈도 차트 진행 창의 설명 등 서버가 보내는 값은 그대로 남습니다(3단계).
- `pack`하고 크기를 바꿀 수 없는 창은 headless로 잘림을 다 확인할 수 없습니다(AC-9).

## Result

- AC-1: met — 구현 에이전트가 `c2a1e0b`에서 verify 명령 exit 0. 이후 `343725b`까지의 코드 변경은 들여쓰기 공백 4줄입니다.
- AC-2: met — 구현 에이전트가 `c2a1e0b`에서 verify 명령 exit 0.
- AC-3: met — 구현 에이전트가 `c2a1e0b`에서 verify 명령 exit 0.
- AC-4: met — 구현 에이전트가 `c2a1e0b`에서 verify 명령 exit 0.
- AC-5: met — 구현 에이전트가 `c2a1e0b`에서 exit 0. `343725b`에서 다시 실행해 0줄.
- AC-6: met — 원래 명령은 3단계 대상인 `TreeDLG.java`의 3줄에 걸렸습니다. 2026-12-31 사용자가 '검색 범위 좁히기'를 골라 명령을 고쳤고, 좁힌 명령은 `343725b`에서 0줄.
- AC-7: met — 구현 에이전트가 `c2a1e0b`에서 verify 명령 exit 0.
- AC-8: met — 부모 세션이 `343725b`에서 `build --rerun-tasks` exit 0, `git diff --exit-code ee02e4e -- xm-server xm-api xm-core` exit 0. XML 결과의 테스트 수는 xm-client 638개, 전체 1,158개(xm-client 638, xm-server 509, xm-core 11)이고 실패·오류·건너뜀은 0입니다.
- AC-9: met — 2026-12-31 사용자 화면 확인, 요청한 6개 항목 모두 pass. 사용자가 '컬럼 생성'(Column Compute) 노드와 Episode Rule이 화면에 없다고 알렸고, 별도 SPEC으로 나중에 진행하기로 했습니다. 확인 결과 두 메뉴 항목은 정의만 있고 메뉴·노드 바에 붙어 있지 않으며, 원본 기준선(`88c55ce`)에서도 같습니다. 따라서 캔버스에 놓을 수 있는 데이터 노드는 4종(데이터 분할, 데이터 추출, 데이터 선택, 컬럼 선택)입니다. 이 SPEC의 "5종"은 내부에서만 쓰는 `XMDNodeCalculate`를 포함한 수입니다.

### 구현 중 정한 것

- `XMDialogVNode`는 static `res`를 없애면서 base와 같은 `serialVersionUID`를 명시했습니다.
- 차트 우클릭 메뉴의 'Properties...' 항목을 껐습니다.
- 한글 문구의 '챠트'를 '차트'로 바꾸고 '테이터' 오타를 고쳤습니다.
- 서버 객체 안내의 한글 문구에서 CORBA 표현을 뺐습니다. 영문 문구는 D-1에 따라 그대로입니다.
- 보안 검토 지적에 따라 `notice.cannotGetSchema` 한글 문구를 '스키마를 가져올 수 없습니다: %s'로 바꿔 치환 자리가 맨 앞에 오지 않게 했습니다.

### 남은 것

- 조작한 프로젝트 파일의 노드 이름에 줄바꿈이 있으면 HTML로 해석될 수 있습니다(기존 경로).
- `TreeDLG`의 메뉴는 3단계에서 옮깁니다.
- `XmApiClientTest.unresponsiveSocketIsUnavailableWithinRequestTimeout`이 전체 실행 한 번에서 시간 초과로 실패했고 재실행에서는 통과했습니다.
- `moai check affected`는 실행하지 않았습니다(not_run).

### 독립 감사

`3272a4d`(base `2e12ba2`)에서 차단 결함 없음, 비차단 4건. 감사의 `build --rerun-tasks`는 첫 실행에서 `C45NodeDialogCancelTest.aDotModelNameWritesNothing`이 내장 서버 기동 실패로 1건 실패했고, 두 번째 실행에서 exit 0이었습니다. 원인은 확인하지 못했습니다.

- 차트 저장 실패 알림의 본문 "I/O error occurred."는 JFreeChart 고정 문구라 한글 모드에서도 영문입니다.
- V 노드 창에 렌더러를 연결하는 코드는 테스트가 지키지 않습니다.
- 새 테스트의 수정 전 실패 출력은 이 절에 옮기지 않았습니다.
