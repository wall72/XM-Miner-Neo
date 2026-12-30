---
id: SPEC-20261230-ui-language
title: "실행 언어에 따른 화면 표시와 언어 인자 개선"
status: completed
revision: 1
created: 2026-12-30
approval: {by: user, at: 2026-12-30, basis: "승인 (Recommended)", digest: "sha256:e333914878827cb8ab0ff710fb9cd7385c6429a3ab46f1eb26940ade48d2f85c"}
---

# 실행 언어에 따른 화면 표시와 언어 인자 개선

## Intent

영문 모드에도 한글이, 한글 모드에도 영문이 섞여 나오고, 언어 인자 `--args=1`은 뜻이 드러나지 않습니다. 인자를 `en`·`ko`로 바꾸고 화면 문구를 선택한 언어로 통일합니다. 세 단계로 나누며 이 SPEC은 1단계(언어 인자, 공통 문구 구조, 메인 화면)입니다.

## Docs

`./gradlew :xm-client:run --args=ko`(배포본 `bin/xm-client ko`)로 한글 화면을, 인자 없이 또는 `en`으로 영문 화면을 띄웁니다. 숫자 인자 `0`·`1`은 없어집니다. 1단계 뒤에도 노드 설정 창의 문구는 2·3단계까지 섞여 있습니다.

## Interview

2026-12-30 사용자 선택:

- Q1: 실행 인자의 숫자 값은? → A: `en`·`ko`만 받고 `0`·`1`은 없앱니다.
- Q2: 한글 모드의 용어 범위는? → A: 약어·고유명(C4.5, DB, SQL, CSV, Oracle, XM-Miner)만 영문으로 두고 노드·기법 이름까지 번역합니다.
- Q3: 번역 대상은? → A: 화면에 보이는 것 전부(서버가 보낸 문구 포함). 데이터 값, 저장 파일 내용, 콘솔 로그는 그대로 둡니다.
- Q4: 진행 방식은? → A: 3단계로 나누고 단계마다 화면을 확인합니다.

## Decisions

- D-1: `SPEC-20261223-client-ui-english-dialogs`의 "영문 모드에서도 대화상자의 한글 라벨은 번역하지 않는다"를 이 작업이 대체합니다.
- D-2: 인자는 소문자 `en`·`ko`만 받고 첫 번째 인자만 봅니다. 그 밖의 값은 사용법을 출력하고 영문으로 실행합니다.
- D-3: 한글 모드의 창 제목은 한글로 둡니다. WSLg에서 깨지면 화면 확인 때 다시 묻습니다.
- D-4: 메뉴의 기존 용어를 노드 이름으로 씁니다(Sampling은 "데이터 추출").
- D-5: 시작 화면 로고와 배너 이미지는 고유 표기로 보고 바꾸지 않습니다.
- D-6: 문구는 새 클래스 `XMText`와 `ListResourceBundle`에 둡니다. 직렬화되는 클래스에는 필드·메서드·static 초기화를 더하지 않습니다.

## Non-goals

- File/DB·D 노드·V 노드 창(2단계), M 노드 창과 서버 문구(3단계)
- 실행 중 언어 전환
- 데이터 값, 컬럼 타입명, 저장·내보내기 파일 내용, 콘솔 로그의 번역

## Requirements

- REQ-1: When 첫 번째 인자가 없거나 `en`이면, 클라이언트는 영문 화면으로 실행해야 한다(shall). · failure: none — 잘못된 값은 REQ-3
- REQ-2: When 첫 번째 인자가 `ko`이면, 클라이언트는 한글 화면으로 실행해야 한다(shall). · failure: none — 잘못된 값은 REQ-3
- REQ-3 (REQ-1, REQ-2): IF 첫 번째 인자가 `en`도 `ko`도 아니면, THEN 클라이언트는 사용법을 표준 오류에 출력하고 영문으로 실행해야 한다(shall).
- REQ-4: 메인 화면(메뉴, 툴팁, 상태줄, 정보 창, 시작 실패 창, 저장·덮어쓰기 안내)은 선택한 언어의 문구만 보여야 한다(shall).
- REQ-5: Swing 기본 대화상자의 버튼과 라벨은 OS locale이 아니라 선택한 언어를 따라야 한다(shall).
- REQ-6: 캔버스의 기본 노드 이름과 우클릭 메뉴, 노드 공통 안내 문구는 선택한 언어를 따라야 한다(shall).
- REQ-7: 사용자가 바꾼 노드 이름은 언어와 관계없이 유지되어야 한다(shall).
- REQ-8: When 다른 언어에서 저장한 프로젝트의 인공신경망 설정 창을 열면, 창은 저장된 입력·출력 노드를 다시 선택해야 한다(shall).
- REQ-9 (REQ-8): IF 저장된 이름에 맞는 노드가 없으면, THEN 창은 지금처럼 첫 번째 노드를 선택해야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `C`는 `xm-client/src/main/java/xmminer/xmclient`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-1, REQ-2, REQ-3): 인자 없음·`en`은 영문, `ko`는 한글, `0`·`1`·`KO`·`fr`은 사용법 출력 뒤 영문 · verify: `$G :xm-client:test --tests '*XMMinerLanguageTest'` → exit 0
- AC-2 (REQ-5): JVM locale이 ko여도 영문 모드의 `OptionPane` 버튼은 "Yes"이고 한글 모드는 한글이며, L&F를 다시 설정해도 유지 · verify: `$G :xm-client:test --tests '*XMTextTest'` → exit 0
- AC-3 (REQ-4, REQ-6): En·Ko 번들의 키가 같고, En에 한글이 없고, Ko의 영문뿐인 값은 허용 목록뿐 · verify: `$G :xm-client:test --tests '*XMTextTest'` → exit 0
- AC-4 (REQ-6, REQ-7): 13종 노드 이름이 언어를 따르고, 바꾼 이름은 유지되며, 옛 저장본이 열림 · verify: `$G :xm-client:test --tests '*XMNodeLanguageTest' --tests '*SavedProjectCompatTest'` → exit 0
- AC-5 (REQ-8, REQ-9): 영문에서 저장한 인공신경망 입력 선택이 한글에서도 같은 항목이고 그 반대도 같음 · verify: `$G :xm-client:test --tests '*XMNodeLanguageTest'` → exit 0
- AC-6 (REQ-6): 우클릭 메뉴가 언어를 따르고 문구 하드코딩이 남지 않음 · verify: `$G :xm-client:test --tests '*XMNodeLanguageTest'` → exit 0, `/usr/bin/grep -rnaE 'popup[A-Za-z0-9]*\.setText\("' C/xmgraph` → 결과 0줄
- AC-7 (REQ-1, REQ-2): README에 숫자 인자가 없고 `ko` 예시가 있음 · verify: `/usr/bin/grep -cE -- '--args=[01]|xm-client [01]' README.md` → 0, `/usr/bin/grep -c -- '--args=ko' README.md` → 1 이상
- AC-8 (REQ-1, REQ-4, REQ-6): 전체 통과, 서버·계약·core 변경 없음 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code 4306165 -- xm-server xm-api xm-core` → exit 0
- AC-9 (REQ-2, REQ-4, REQ-5, REQ-6): 사용자가 두 언어로 메뉴, 툴팁, 상태줄, 노드 이름, 우클릭 메뉴, 파일 선택 창, 저장 확인 창, 정보 창을 확인 · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-client/src/main/java/**`, `xm-client/src/test/**`
- read-only: `xm-server/**`, `xm-api/**`, `xm-core/**`, `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다.

1. 언어 인자 해석을 `main` 맨 앞으로 옮기고 `en`·`ko`로 바꿉니다(`XMMiner`, `XMMinerLanguageTest`).
2. `XMText`, `XMText_En`, `XMText_Ko`를 만들고 UI 생성 전에 Swing locale을 설정합니다.
3. 시작 실패 창과 앱 홈 예외 문구(`XmRemote`, `XMAppHome`)를 옮깁니다.
4. 한글 번들의 남은 영문과 정보 창을 고칩니다.
5. 노드 이름 13종(`GetText()` 본문만)과 인공신경망 창의 노드 재선택을 고칩니다.
6. 우클릭 메뉴와 `XMNode`·`XMVNode`의 안내 문구를 옮깁니다.
7. README, 전체 빌드, 감사, 화면 확인, Result.

다음 SPEC: 2단계(File/DB·D·V 노드 창), 3단계(M 노드 창·서버 문구). 3단계 전에 서버 문구의 언어 전달 방식을 정합니다.

## Risks

- 노드 클래스 여러 개는 `serialVersionUID`가 없어 구조를 바꾸면 저장본이 열리지 않습니다(D-6, AC-4).
- 창 제목의 한글은 WSLg에서 보이지 않을 수 있습니다(D-3, AC-9).

## Result

AC-1~AC-8의 확인 기준은 `04fc3d6`이고, AC-9는 `71c5c5b`에서 확인했습니다.

- AC-1: met — `XMMinerLanguageTest` 9개, 실패 0
- AC-2: met — `XMTextTest` 9개, 실패 0
- AC-3: met — `XMTextTest` 9개, 실패 0
- AC-4: met — `XMNodeLanguageTest` 11개와 `SavedProjectCompatTest` 16개, 실패 0
- AC-5: met — `XMNodeLanguageTest` 11개, 실패 0
- AC-6: met — `XMNodeLanguageTest` 11개 실패 0, `popup…setText("` 하드코딩 검색 결과 0줄
- AC-7: met — `README.md`의 숫자 인자 검색 0, `--args=ko` 검색 1
- AC-8: met — `./gradlew --no-daemon build --rerun-tasks` exit 0(부모 세션 재실행), `git diff --exit-code 4306165 -- xm-server xm-api xm-core` exit 0, `xm-client` 테스트 XML 합계 607개에 실패·오류·건너뜀 0
- AC-9: met — 2026-12-30 사용자 화면 확인, 요청한 6개 항목(메뉴·툴팁·상태줄, 노드 이름·우클릭 메뉴, 파일 열기 창, 저장 확인 창, 정보 창, 한글 창 제목) 모두 pass

AC-1~AC-7의 verify 명령은 `b061ba0`에서 통과했고, 그 뒤 코드 변경은 `XMXNodeFile.java` 들여쓰기 한 줄입니다. 위 테스트 개수는 `04fc3d6` 커밋 뒤에 생긴 XML 결과에서 읽었고, 검색 두 가지는 `04fc3d6`에서 다시 실행했습니다. 새 테스트는 구현보다 앞선 커밋에 두었습니다. 수정 전 실패 출력은 이 절에 옮기지 않았습니다.

구현 중 정한 것:

- 영문 모드의 Swing locale은 `Locale.ROOT`입니다. `Locale.ENGLISH`로 찾으면 JVM 기본 언어의 묶음으로 넘어갑니다.
- 한글 번들에서 Episode는 "에피소드", XM-Error는 "XM-Miner 오류:"로 씁니다.
- `XMNode`·`XMVNode`의 안내 창 가운데 headless에서 띄울 수 없는 두 창은 소스 검사로만 확인합니다.

남은 것:

- V 노드 대화상자 제목 "Data"와 D·M 노드의 안내 문구는 다음 SPEC에서 옮깁니다.
- `--args=ko`로 앱을 띄우는 자동 검사는 없습니다.

독립 감사(`96cad7d`, base `4306165`): 차단 결함 없음, AC-1~AC-8 재실행 통과, 비차단 8건. 후속에서 다룰 것:

- `XMMNodeNeuralDialog`의 입력 콤보를 바꾸면 노드 표시 이름이 메타 파일 이름으로 전달됩니다. base에도 있던 경로이며 실행해 확인하지는 않았습니다.
- AC-5 테스트는 실제 창의 콤보 리스너를 거치지 않고, 우클릭 메뉴 테스트는 기본 상태 항목만 봅니다.
- 사용자가 노드 이름을 "Data"·"데이터"로 바꾼 입력이 섞이면 다른 언어에서 그 노드가 먼저 선택됩니다.
- 저장 실패 창에 붙는 예외 원문은 언어를 따르지 않습니다.
