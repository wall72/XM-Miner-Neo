---
id: SPEC-20261230-ui-language-file-db
title: "File/DB 노드 창의 화면 언어 통일"
status: completed
branch: spec/ui-language-file-db-20261231
revision: 1
created: 2026-12-30
approval: {by: user, at: 2026-12-31, basis: "승인 (Recommended)", digest: "sha256:d9d41e9bcb5a7d377e3ba2db0d46c09b5cba3d6805f6ac7c5a34fd5abc3964ed"}
---

# File/DB 노드 창의 화면 언어 통일

## Intent

1단계(`SPEC-20261230-ui-language`) 뒤에도 File·DB 노드의 창에는 언어와 관계없이 한글과 영문이 섞여 있습니다. 이 창들의 문구를 실행 언어로 통일합니다. 2단계를 둘로 나눈 앞부분(2a)입니다.

## Docs

`--args=ko`이면 File·DB 노드의 창, 안내 창, 진행 창이 한글로, 그 밖에는 영문으로 보입니다. 서버가 보내는 문구 일부는 3단계까지 그대로 남습니다.

## Interview

- Q1: 한글 모드의 용어 범위는? → A: 약어·고유명만 영문으로 둡니다.
- Q2: 번역 대상은? → A: 화면에 보이는 것 전부. 데이터 값, 컬럼 타입명, 저장·내보내기 파일 내용, 콘솔 로그는 그대로 둡니다.
- Q3: 2단계를 나눌까? → A: 2a(File/DB)와 2b(D·V 노드, 표·차트)로 나눕니다.
- Q4: URL, ID, KB, X·Y, PNG·SVG·PDF는? → A: 약어로 유지합니다.
- Q5: 차트의 'Properties...' 메뉴는? → A: 메뉴 항목을 끕니다(2b에서 적용).

## Decisions

- D-1: 문구는 `XMText`에 `file.*`, `db.*` 키로 둡니다. 지금 영문인 문자열은 En 번들에 글자 그대로 옮깁니다.
- D-2: `XMXNodeFile`, `XMXNodeDB`처럼 `serialVersionUID`가 없는 직렬화 클래스는 메서드 본문만 바꿉니다. static 필드를 `XMText`로 초기화하지 않고, private가 아닌 메서드·필드·생성자를 더하지 않습니다.
- D-3: 파일·폴더 판정은 표시 문자열에서 분리합니다(`putClientProperty`). 서버가 주는 값(`folder`, `NONE`)과 내부 반환값(`OK`, `CANCEL`, `HEADERFILE`, `DELIMITER`)은 바꾸지 않습니다.
- D-4: 창 제목의 버전 표기는 번들 밖에서 붙입니다.
- D-5: 서버가 보내는 문구와 그 클라이언트 복제본(`PREVIEW_NOT_STARTED_MESSAGE`)은 3단계에서 함께 다룹니다.

## Non-goals

- D·V 노드 창과 표·차트·통계 창(2b), M 노드 창과 서버 문구(3단계)
- `CXMDialog`가 받은 메시지를 무시하는 기존 동작의 수정
- 컬럼 타입명과 데이터 값의 번역

## Requirements

- REQ-1: File 노드의 창(파일 선택, 미리보기, 컬럼 설정, 안내, 진행)은 선택한 언어의 문구만 보여야 한다(shall). 서버가 보낸 문구는 제외합니다.
- REQ-2: DB 노드의 창(로그인, 추출, 안내, 진행)은 선택한 언어의 문구만 보여야 한다(shall). 서버가 보낸 문구는 제외합니다.
- REQ-3: When 파일 목록에서 항목을 고르면, 창은 언어와 관계없이 파일에는 미리보기·업로드를 허용하고 폴더에는 막아야 한다(shall). · failure: none — 선택이 없으면 지금 동작을 유지
- REQ-4: 언어를 바꿔도 컬럼 타입명, 내부 반환값, 저장 파일 내용은 그대로여야 한다(shall).
- REQ-5: 한글 모드에서 고정 크기 컴포넌트의 글자는 잘리지 않아야 한다(shall).
- REQ-6: 기존 저장 프로젝트는 그대로 열려야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `X`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-1, REQ-2): En·Ko 키가 같고, En에 한글이 없고, Ko의 영문뿐인 값은 허용 약어뿐 · verify: `$G :xm-client:test --tests '*XMTextTest'` → exit 0
- AC-2 (REQ-3): 두 언어에서 파일 행은 미리보기·업로드가 되고 폴더 행은 안 됨 · verify: `$G :xm-client:test --tests '*DirectoryTableModelTest' --tests '*FileSelectPanelTest' --tests '*XNodeFileLanguageTest'` → exit 0
- AC-3 (REQ-1, REQ-4, REQ-5): headless에서 만들 수 있는 패널의 라벨·버튼·머리글이 선택 언어이고, 타입명은 그대로이며, 선호 폭이 글자 폭 이상 · verify: `$G :xm-client:test --tests '*XNodeFileLanguageTest'` → exit 0
- AC-4 (REQ-2): DB 안내 문구가 선택 언어이고 기존 영문 문구는 그대로 · verify: `$G :xm-client:test --tests '*XNodeDB*Test' --tests '*DBLoginActionTest'` → exit 0
- AC-5 (REQ-1, REQ-2): File·DB 노드 코드에 한글 리터럴이 남지 않음(서버 문구 복제본 제외 대상은 `rest/`에 있음) · verify: `/usr/bin/grep -rnaP '"[^"]*[가-힣][^"]*"' X | /usr/bin/grep -avP ':\d+:\s*(//|\*|/\*)|System\.(out|err)\.print'` → 0줄
- AC-6 (REQ-1, REQ-2): 영문 제목·안내 리터럴이 남지 않음 · verify: `/usr/bin/grep -rnaP '"(File Extract|File Extraction|File Extractor|File Select|Data Preview|DB Extract|DB Extractor|DB Extracting|DB Login|Connect to DataBase|Could not )' X` → 0줄
- AC-7 (REQ-6): 직렬화 UID가 유지되고 옛 저장본이 열림 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest' --tests '*XNode*LanguageTest'` → exit 0
- AC-8 (REQ-1, REQ-2, REQ-4): 전체 통과, 서버·계약·core 무변경 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code ee02e4e -- xm-server xm-api xm-core` → exit 0
- AC-9 (REQ-1, REQ-2, REQ-3, REQ-5): 사용자가 두 언어로 File 창, 미리보기, 컬럼 설정, DB 로그인 창, 진행 창을 확인(DB 추출은 Oracle 접속이 있을 때만) · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `xm-client/src/main/java/xmminer/xmclient/XMText_En.java`, `xm-client/src/main/java/xmminer/xmclient/XMText_Ko.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/**`, `xm-client/src/main/java/xmminer/xmclient/rest/RemoteXNodeFile.java`, `xm-client/src/main/java/xmminer/xmclient/rest/RemoteXNodeDB.java`, `xm-client/src/test/**`
- read-only: `xm-server/**`, `xm-api/**`, `xm-core/**`, `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다. UID 기준값은 `ee02e4e` 빌드의 `serialver`로 먼저 확인합니다.

1. 언어 테스트(`XNodeFileLanguageTest`, `XNodeDBLanguageTest`)를 더하고 `XMTextTest` 허용 약어를 늘립니다.
2. `DirectoryTableModel`·`FileSelectPanel`의 파일 판정을 표시 문자열에서 분리합니다.
3. 파일 목록·선택·미리보기 창을 옮깁니다.
4. 컬럼·헤더 설정 창을 옮깁니다.
5. 파일 노드 안내·진행 창을 옮기고 `CXMDialogErrorTextTest`를 맞춥니다.
6. DB 창을 옮깁니다. `DBLogin_Dialog`의 static 문구는 호출 시점에 읽게 바꿉니다. `jButton4~7`은 화면에 보이는지 확인하고, 보이면 기호로 바꿉니다.
7. 잘림을 고치고, 전체 빌드, 감사, 화면 확인, Result.

## Risks

- 영문 모드에도 서버 탭 수정 날짜의 "오전/오후"와 미리보기 순서 오류 문구가 한글로 남습니다(D-5).
- DB 추출·로그인 실패의 사유는 서버가 준 영문이 붙습니다(D-5).
- 고정 크기 창(`pack` + 크기 변경 불가)은 headless로 잘림을 다 확인할 수 없습니다(AC-9).

## Result

검증 대상은 `56072d2`입니다. 이 절을 쓰면서 `56072d2`의 테스트 XML 결과(`*/build/test-results/test/`)에서 개수를 확인했고, AC-5·AC-6의 grep과 AC-8의 `git diff`를 다시 실행했습니다.

- AC-1: met — `XMTextTest` 9건 통과, 실패 0
- AC-2: met — 26건 통과, 실패 0
- AC-3: met — `XNodeFileLanguageTest` 11건 통과, 실패 0
- AC-4: met — 41건 통과, 실패 0
- AC-5: met — grep 0줄
- AC-6: met — grep 0줄
- AC-7: met — 32건 통과, 실패 0. `serialver` 3개 값이 기준과 일치(구현 에이전트 실행)
- AC-8: met — 부모 세션에서 `./gradlew build --rerun-tasks` exit 0. XML 결과는 1145건 통과, 실패·건너뜀 0(`xm-client` 625, `xm-server` 509, `xm-core` 11). `git diff --exit-code ee02e4e -- xm-server xm-api xm-core` exit 0
- AC-9: met — 2026-12-31 사용자 화면 확인. 파일 선택 창·미리보기, 파일·폴더 판정, 컬럼·헤더 설정 창, 진행 창, DB 로그인 창은 pass. DB 추출 창(▲/▼, 빈 테이블 열 머리글)은 Oracle 접속이 없어 확인하지 않았습니다. 함께 보고된 Data 노드 보기 창의 영문 메뉴(File, Print, Close)는 2b 대상입니다.

구현 중에 정한 것:

- DB 창에서 `jButton4`~`jButton7`로 보이던 좁은 버튼은 ▲/▼로 바꿨습니다.
- 원래 한글만 있던 문구의 영문은 새로 작성했습니다.
- DB 로그인 창은 라벨 폭을 69px에서 80px로 늘리고, New 버튼의 고정 크기를 없애고, 드라이버 값 칸을 240px에서 200px로 줄였습니다. 이 배치는 자동 테스트가 없어 화면 확인이 필요합니다.
- `ModifyPanel`의 주석 블록 안 한 줄에 `//`를 더했습니다.

문서 정리: `XMDialogXNodeDB`의 주석 두 줄에서 "영문 오류"라는 설명을 고쳤습니다(주석만 변경). README의 DB 비밀번호 설명에 한글 화면의 버튼 이름 `신규`를 더했습니다.

남은 것:

- `CXMDialog.getInputStringDialog`와 `msgDialog`가 받은 메시지를 무시해 업로드 질문이 표시되지 않습니다. 기존 결함이고 고치지 않았습니다.
- `moai check affected`는 실행하지 않았습니다(`not_run`).

독립 감사(`68634c5`, base `ee02e4e`): 차단 1건(한글 모드의 빈 DB 결과 열 머리글 `data`, REQ-2). `65c945c`에서 `db.col.data`로 옮기고 "구분자를 을" 오타를 함께 고쳤습니다. 수리 뒤 `build --rerun-tasks` exit 0(`xm-client` 627건, 전체 1147건, 실패 0), AC-5·AC-6 grep 0줄. 이 열 머리글은 창을 headless에서 만들 수 없어 소스 검사와 문구 값만 확인합니다.

비차단으로 남긴 것:

- `DBLogin_Dialog`의 `serialVersionUID`가 바뀌었습니다. 저장 그래프에 담기지 않는 창입니다.
- DB 데이터 뷰의 NULL 값은 서버가 주는 "값이 없어요!!!"로 보입니다(3단계).
- 언어 테스트의 소스 검사는 일부 리터럴 형태를 잡지 못합니다.
