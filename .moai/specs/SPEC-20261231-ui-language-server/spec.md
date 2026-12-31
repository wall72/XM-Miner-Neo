---
id: SPEC-20261231-ui-language-server
title: "서버가 만드는 화면 문구의 언어 통일"
status: completed
branch: spec/ui-language-server-20261231
revision: 1
created: 2026-12-31
approval: {by: user, at: 2026-12-31, basis: "승인 (Recommended)", digest: "sha256:dc1bafea0b5f91b1e11dd5130c5459b89dd56a7bc6aac547e6bcda9e17f6f821"}
---

# 서버가 만드는 화면 문구의 언어 통일

## Intent

클라이언트 창은 실행 언어를 따르지만, 내장 서버가 만드는 문구(DB 오류 사유, 진행 설명, 파일 날짜의 "오전/오후", DB 빈 값 표시)와 일부 클라이언트 안내는 언어와 관계없이 영문이나 한글로 나옵니다. 이 문구도 실행 언어를 따르게 합니다. 3단계의 뒷부분(3b)이며 언어 통일의 마지막 작업입니다.

## Docs

`--args=ko`이면 서버가 만드는 안내도 한글로, 그 밖에는 영문으로 보입니다. DB 표에서 값이 빈 칸은 `(값 없음)` 또는 `(no value)`로 보입니다. 결과 테이블에 저장되는 문구는 영문 그대로입니다.

## Interview

- Q1: 서버 문구의 언어 전달 방식은? → A: 클라이언트가 요청마다 언어를 보내고 서버가 그 언어로 만듭니다.
- Q2: 결과 테이블에 저장되는 문구(`Default class`, `is unknown` 등)는? → A: 영문 그대로 둡니다.
- Q3: DB의 NULL 칸 표시는? → A: `(값 없음)`·`(no value)`로 바꿉니다.
- Q4: 약어·고유명은? → A: 영문으로 둡니다.

## Decisions

- D-1: 요청 헤더는 `X-XM-Language`(값 `ko`·`en`)입니다. 헤더가 없거나 다른 값이면 영문입니다. 헤더 값은 응답이나 로그에 되돌려 쓰지 않습니다.
- D-2: 서버 문구는 `xm-server`의 `ServerText`, `ServerText_En`, `ServerText_Ko`에 둡니다. 요청 스레드에서 설정하고 요청이 끝나면 지우며, 실행 스레드에는 시작할 때 값을 넘깁니다.
- D-3: 기존 서버 테스트가 비교하는 `DbNodeController` 상수는 영문 그대로 두고 던질 때만 `ServerText`를 씁니다. 상수와 En 값이 같아야 합니다.
- D-4: 클라이언트가 만드는 호출 실패 문구와 미리보기 순서 안내는 `XMText`로 옮깁니다.
- D-5: 문구는 치환 자리로 시작하지 않고, 서버 문구에 요청 값을 새로 넣지 않습니다.

## Non-goals

- 결과 테이블에 저장되는 문구의 번역
- 화면에 닿지 않는 서버 예외와 콘솔 로그
- `xm-core` 변경

## Requirements

- REQ-1: When 클라이언트가 서버를 호출하면, 클라이언트는 실행 언어를 요청 헤더로 보내야 한다(shall). · failure: none — 헤더가 없으면 REQ-3
- REQ-2: When 요청의 언어가 `ko`이면, 서버는 화면에 보이는 문구를 한글로 만들어야 한다(shall).
- REQ-3 (REQ-2): IF 헤더가 없거나 `ko`가 아니면, THEN 서버는 영문 문구를 만들어야 한다(shall).
- REQ-4: When 요청이 실행 스레드를 시작하면, 그 스레드의 진행 설명과 오류 문구는 요청의 언어를 따라야 한다(shall). · failure: none — 값을 넘기지 않으면 AC-2가 실패합니다
- REQ-5: 한 요청의 언어는 다음 요청에 남지 않아야 한다(shall).
- REQ-6: 클라이언트가 만드는 호출 실패 문구와 미리보기 순서 안내는 선택한 언어로 보여야 한다(shall).
- REQ-7: 결과 테이블, 저장 파일 내용, 콘솔 로그는 바뀌지 않아야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `C`는 `xm-client/src/main/java/xmminer/xmclient`, `S`는 `xm-server/src/main/java`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-2, REQ-3): `ServerText`의 En·Ko 키가 같고, En에 한글이 없고, 치환 자리로 시작하지 않으며, `DbNodeController` 상수와 En 값이 일치 · verify: `$G :xm-server:test --tests '*ServerTextTest'` → exit 0
- AC-2 (REQ-2, REQ-3, REQ-4, REQ-5): `ko` 헤더면 DB 오류, 실행 오류, 진행 설명, 날짜, NULL 칸이 한글이고, 헤더가 없거나 다른 값이면 영문이며, 실행 스레드에서 유지되고 다음 요청에 남지 않음 · verify: `$G :xm-server:test --tests '*ServerLanguageEndpointTest'` → exit 0
- AC-3 (REQ-1, REQ-6): 클라이언트가 요청마다 헤더를 보내고, 미리보기 안내와 호출 실패 문구가 선택 언어 · verify: `$G :xm-client:test --tests '*XmApiClientTest' --tests '*RemoteXNodeFileEquivalenceTest' --tests '*XNodeDB*' --tests '*HeaderSelectPanelTest' --tests '*DialogPreviewServerLinesTest'` → exit 0
- AC-4 (REQ-2): 서버의 화면 문구 하드코딩이 남지 않음 · verify: `/usr/bin/grep -rnaP '(new (DbFailedException|JavaException)\(\s*"|setProgress\([^,]+,\s*"[^"]|\.append\(" (오전|오후) "|columnValue = "[^"]|return "DB error|(query|guarded)\([^"]*"Could not|failure = "Could)' S` → 0줄
- AC-5 (REQ-2, REQ-3): 서버의 화면용 한글 리터럴은 `ServerText_Ko`에만 있음 · verify: `/usr/bin/grep -rnaP '"[^"]*[가-힣][^"]*"' S --exclude='ServerText_Ko.java' | /usr/bin/grep -avP ':\d+:\s*(//|\*|/\*)|System\.(out|err)\.print|FaultDataException\(|\{\s*//'` → 0줄
- AC-6 (REQ-6): 클라이언트의 한글 리터럴은 Ko 번들에만 있음 · verify: `/usr/bin/grep -rnaP '"[^"]*[가-힣][^"]*"' C --exclude='XMText_Ko.java' --exclude='XMMinerFrame_Res_Ko.java' | /usr/bin/grep -avP ':\d+:\s*(//|\*|/\*)|System\.(out|err)\.print'` → 0줄
- AC-7 (REQ-7): 전체 통과, 기존 골든과 core 무변경 · verify: `$G build --rerun-tasks` → exit 0, `git diff --exit-code f97cd56 -- xm-core xm-server/src/test/resources` → exit 0
- AC-8 (REQ-2, REQ-6): 사용자가 두 언어로 파일 날짜, 진행 설명, 미리보기를 확인(DB 오류·NULL 칸은 Oracle 접속이 있을 때만) · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>`와 `--args=ko`를 더한 실행 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-api/src/main/java/xmminer/xmapi/ApiHeaders.java`, `xm-server/src/main/java/**`, `xm-server/src/test/java/**`, `xm-client/src/main/java/xmminer/xmclient/XMText*.java`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/HeaderSelectPanel.java`, `xm-client/src/test/**`
- read-only: `xm-core/**`, `xmfiles/**`, `xm-server/src/test/resources/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다.

1. `ServerTextTest`, `ServerLanguageEndpointTest`를 더하고 `XmApiClientTest`, `RemoteXNodeFileEquivalenceTest`를 늘립니다.
2. 헤더 계약을 더합니다(`ApiHeaders`, `XMText`, `XmApiClient`).
3. `ServerText` 번들을 만들고 `LocalAccessFilter`에서 설정·해제하며 `HandleCalls`의 실행 스레드에 넘깁니다.
4. DB 문구를 옮깁니다(`DbNodeController`, `XMBXNodeDB`, `CXMDataDBModule`, `CXMDBConn`, `CXMExtractQuery`).
5. 진행 설명과 파일 날짜를 옮깁니다(`XMBCORBAFTable`, `XMBMNodeRegression`, `CXMDirectoryManager`).
6. 클라이언트의 남은 문구를 옮깁니다(`RemoteXNodeFile`, `HeaderSelectPanel`).
7. README, 전체 빌드, 감사, 화면 확인, Result.

## Risks

- 서버 코드를 바꾸는 첫 언어 작업입니다. 기본값이 영문이라 기존 테스트는 그대로여야 하지만, 지금 한글인 날짜와 NULL 문구는 헤더 없이 부르면 영문으로 바뀝니다.
- DB 문구는 Oracle이 없으면 화면에서 확인할 수 없습니다(AC-8).

## Result

검증 대상은 `dc6a572`입니다.

- AC-1: met — 구현 에이전트가 `dc6a572`에서 `ServerTextTest` 실행, exit 0.
- AC-2: met — 구현 에이전트가 `dc6a572`에서 `ServerLanguageEndpointTest` 실행, exit 0.
- AC-3: met — 구현 에이전트가 `dc6a572`에서 클라이언트 테스트 명령 실행, exit 0.
- AC-4: met — 구현 에이전트가 `dc6a572`에서 검색, 0줄.
- AC-5: met — 구현 에이전트가 `dc6a572`에서 검색, 0줄.
- AC-6: met — 구현 에이전트가 `dc6a572`에서 검색, 0줄.
- AC-7: met — 구현 에이전트가 `dc6a572`에서 `build --rerun-tasks` exit 0, `git diff --exit-code f97cd56 -- xm-core xm-server/src/test/resources` exit 0. 테스트 결과 XML 합계는 1191개(`xm-client` 657, `xm-core` 11, `xm-server` 523), 실패·오류·건너뜀 0입니다.
- AC-8: met — 2026-12-31 사용자가 두 언어 화면을 확인해 pass. DB 노드(오류 문구, 빈 값)는 Oracle이 없어 확인하지 못했습니다(AC에서 접속이 있을 때만).

구현 중 고친 것과 남는 한계입니다.

- 처음 구현에서는 `ko` 모드의 콘솔 로그가 한글이 되어 REQ-7에 어긋났습니다. 서버 로그는 `ff1eb2b`에서 `ServerText.english`로 고쳤고(테스트 `consoleLogsStayEnglishForKoreanRequests`), 클라이언트의 호출 실패 문구는 `dc6a572`에서 고쳤습니다. `XmApiException`의 `getMessage()`·`toString()`은 콘솔용 영문, `getLocalizedMessage()`는 창 문구입니다(테스트 `callFailureMessagesFollowTheSelectedLanguage`, `aKoreanDatabaseFailureKeepsTheConsoleEnglish`, `aCallFailureIsKoreanOnScreenAndEnglishOnTheConsole`).
- REQ-7에서 base(`f97cd56`)와 똑같지 않은 것: (1) 서버의 DB 실패 문구는 요청 언어 하나로만 오므로, `ko` 모드의 `XmApiException` 콘솔 문구는 서버의 DB 사유 대신 `Request failed with HTTP 409`입니다. 창에는 서버 문구가 보입니다. (2) 미리보기 순서 안내(`FaultDataException.message`)는 창과 `toString()`이 같은 값을 씁니다. base는 언어와 관계없이 한글이었고 지금은 선택 언어라, `ko` 모드는 base와 같고 영문 모드는 영문입니다.
- `HeaderSelectPanel`의 `fillContents`와 `selectedLine` 실패 창은 `getLocalizedMessage()`를 쓰지만 전용 테스트는 없습니다.
- `xm-core`의 회귀 계산 진행 설명(`xm-core/src/main/java/xmminer/xmlib/xmstat/XMRegression.java`의 42, 52, 62, 72, 82, 92행, `Calculating ... X'X` 등)은 한글 모드에서도 영문입니다.
- 진행 설명 테스트가 화면 값을 직접 단언하는 것은 완료 문구(`완료!`·`Finished!`)뿐입니다. 서버의 Preparing·Calculating·Estimating 문구는 단언하지 않았습니다.
- `RemoteXNodeFileEquivalenceTest.sample()`은 레거시 결과의 한글 한 문장(`작동 순서를 제대로 따라 주세요.`)을 선택 언어 문구로 바꾼 뒤 비교합니다.
- `moai check affected`: not_run.

독립 감사(base `f97cd56`): `b4bf191`에서 차단 1건(B-1, 클라이언트 콘솔 로그가 ko에서 한글)을 `dc6a572`에서 고쳤고, `1db5583` 재감사에서 차단 0건과 AC-1~AC-7 통과를 확인했습니다. 위 REQ-7의 남은 차이 두 건은 제품 코드에서 콘솔에 찍는 경로를 찾지 못해 비차단으로 판단했습니다. 감사 뒤 `DbNodeException.java`의 주석 한 줄만 고쳤습니다.
