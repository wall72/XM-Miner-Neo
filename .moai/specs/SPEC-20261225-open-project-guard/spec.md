---
id: SPEC-20261225-open-project-guard
title: "C12b: 프로젝트 파일 역직렬화 허용 목록"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:b0491c437a305148ff65ad2478a754dc51439931aa75c232bc8e9615b3b939a8"}
parent: SPEC-20261222-java21-gradle-migration
---

# C12b: 프로젝트 파일 역직렬화 허용 목록

## Intent

상위 Plan 10(C12)의 둘째 단계입니다. 프로젝트 파일(`.xmf`)과 파일 X노드의 임시 info 파일을 검증 없이 `readObject`로 읽어, 출처를 모르는 파일을 열면 위험합니다. 허용한 클래스만 읽고, 거절해도 현재 작업이 상하지 않게 합니다.

- 조사 결과, Run한 뒤 저장한 파일에는 진행 창 같은 화면 객체가 들어 있습니다(노드 8종의 `m_dialog`). 그런 옛 파일은 계속 열고, 새로 저장할 때는 화면 객체를 쓰지 않습니다.
- `xm-server`의 역직렬화 지점 2곳은 호출하는 곳이 없는 죽은 코드라 지웁니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일은 상위 Plan 18에 적습니다.

## Non-goals

- 저장 형식 교체
- 역직렬화에 성공한 그래프의 내용 검증(조작한 null 필드 등)
- `writeProject`의 원자적 쓰기, DB 암호화(C13)
- JVM 전역 `jdk.serialFilter`

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 프로젝트 파일을 열면, 클라이언트는 이름으로 나열한 클래스와 기본형 배열만 허용하는 `ObjectInputFilter`를 그 스트림에 걸어야 한다(shall).
- REQ-2 (REQ-1, REQ-5): IF 필터가 거절하거나, 읽기가 실패하거나, 읽은 값이 `XMGraph`가 아니면(`null` 포함), THEN 클라이언트는 안내를 띄우고 현재 그래프와 저장 경로를 바꾸지 않아야 한다(shall).
- REQ-3: 필터는 depth 100, references 1,000,000, 배열 길이 100,000, 64MiB 중 하나를 넘는 스트림을 거절해야 한다(shall).
- REQ-4: When 프로젝트를 저장하면, 클라이언트는 `java.awt.Window` 하위 객체를 쓰지 않아야 한다(shall). · failure: none — 쓰기 실패는 기존 동작
- REQ-5: When 변경 전 판이 저장한 프로젝트를 열면, 클라이언트는 같은 노드·연결·설정을 복원해야 한다(shall).
- REQ-6: 직렬화 형식이 바뀌지 않도록, 노드 8개와 저장본에 들어가는 대화상자 6개 클래스는 변경 전 값의 `serialVersionUID`를 선언해야 한다(shall).
- REQ-7: When 임시 info 파일을 되읽으면, 클라이언트는 info 타입과 그 배열, `String[]`만 허용해야 한다(shall).
- REQ-8 (REQ-7): IF 그 읽기가 거절·실패하거나 `null`이면, THEN 클라이언트는 메모리의 info를 유지해야 한다(shall).
- REQ-9: `xm-server`와 `xm-core`의 main 코드는 `ObjectInputStream`을 쓰지 않아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `0d61b04`입니다. 테스트는 실제 앱 홈을 쓰지 않습니다. 새 테스트는 수정 전 결과를 기록합니다.

- AC-1 (REQ-1): 허용 목록 · verify: `$G :xm-client:test --tests '*ProjectStreamFilterTest'` → exit 0(`java.net.URL`·`HashMap`·`UIDefaults`·`UndoManager`가 든 스트림은 거절, 목록의 모든 이름은 허용)
- AC-2 (REQ-2): 거절 때 보존 · verify: `$G :xm-client:test --tests '*OpenProjectFailureTest'` → exit 0(거절 파일과 `null` 파일 뒤 그래프·경로·파일 바이트 불변)
- AC-3 (REQ-3): 한도 · verify: `$G :xm-client:test --tests '*ProjectStreamFilterTest'` → exit 0(네 한도를 각각 넘기면 거절)
- AC-4 (REQ-4): 새 저장본 · verify: `$G :xm-client:test --tests '*ProjectSaveContentTest'` → exit 0(`m_dialog` 자리에 직렬화 가능한 `JDialog` 대역을 넣어 저장해도 필터가 그 클래스를 보지 않음; 8개 필드가 `transient`)
- AC-5 (REQ-5, REQ-6): 옛 저장본 · verify: `$G :xm-client:test --tests '*SavedProjectCompatTest'` → exit 0(기존 픽스처가 같은 노드·연결·설정으로 열림; 14개 클래스의 UID가 변경 전 값; 진행 창이 든 변경 전 픽스처를 읽을 때 필터 거절 없음)
- AC-6 (REQ-7, REQ-8): 임시 파일 · verify: `$G :xm-client:test --tests '*XMXNodeFileTempPathTest' --tests '*ModifyPanelTempPathTest' --tests '*TempInfoFilterTest'` → exit 0
- AC-7 (REQ-9): 서버·core · verify: `git grep -n -a ObjectInputStream -- xm-server/src/main xm-core/src/main; test $? -eq 1` → exit 0
- AC-8 (REQ-1, REQ-7): 클라이언트의 생성 지점 · verify: `git grep -n -a 'new ObjectInputStream' -- xm-client/src/main | wc -l` → `1`
- AC-9 (REQ-5): 전체 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles gradle | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-10 (REQ-2, REQ-4, REQ-5): 사용자가 화면을 확인합니다 · verify: 변경 전 판에서 Run한 뒤 저장한 프로젝트를 `$G :xm-client:run -PminerDir=<scratch>`로 열기, 다시 저장해 열기, 깨진 파일 열기

## Scope

- write: 이 SPEC, 상위 SPEC Plan 10·12·15·18 줄, `xm-client/src/main/java/xmminer/xmclient/**`, `xm-client/src/main/resources/xmminer/xmclient/**`(목록 파일), `xm-client/src/test/**`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile/{XMBXNodeFile.java,filex/CXMColumnInfoManager.java}`
- read-only: `xm-server/src/test/resources/golden/**`, `xmfiles/**`, 기존 `saved-by-c11d.xmf`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 SPEC Plan 10·12 보정을 문서 커밋으로 넣습니다.
2. 변경 전 기준선: 진행 창이 든 픽스처(가짜 AWT peer로 만든 테스트 데이터)와 14개 클래스의 UID 고정값 테스트.
3. 필터 도우미와 허용 목록 리소스(데이터와 옛 화면 클래스를 나눠 적음). 거절하면 클래스 이름을 한 줄 로그로 남깁니다.
4. 프로젝트 열기에 적용하고 `null`·타입 검사를 넣습니다.
5. 임시 info 되읽기에 적용합니다.
6. 대화상자 6개와 노드 8개의 UID를 고정하고, `m_dialog`·`optionPane`(계산·질의 노드의 `dcs`·`ddq` 포함)을 `transient`로 바꿉니다.
7. 서버의 죽은 읽기·쓰기 메서드를 지웁니다.
8. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- UID 값이 틀리면 옛 저장본이 열리지 않습니다.
- 실제 실행이 만든 저장본에 목록 밖 클래스가 있으면 정상 파일이 거절됩니다. 목록은 headless의 가짜 화면으로 조사했으므로 화면 확인(AC-10)으로 메웁니다.
- 옛 화면 클래스를 허용하므로, 악의적으로 만든 파일이 앱을 멈추게 할 여지는 남습니다.
- JDK를 올리면 Swing 직렬화 호환은 보장되지 않습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 화면 객체가 든 옛 파일은 계속 열고, 새 저장본에는 넣지 않는다 | 사용자 답(Interview Q1) | 화면 클래스 목록 삭제 |
| D-2 | 정확한 이름 목록과 스트림별 필터. 패키지 통째 허용은 하지 않는다 | 리더 결정 | 패턴으로 바꿈 |
| D-3 | 서버의 역직렬화는 필터 대신 죽은 메서드를 지운다 | 리더 결정 | 되살리고 필터 |
| D-4 | 한도 값은 REQ-3. 가짜 AWT peer는 테스트에 넣지 않는다 | 리더 결정 | 값 조정 |

## Interview

- Q1: 화면 객체가 저장된 옛 파일의 허용 목록은 어떻게 할까? → A: 계속 열기 (Recommended)

## Result

- 구현 head `9a17ac1`(base `0d61b04`). 커밋: 기준선 9d544be, 레드 b6856b9, 수정 e2fc6ae, 서버 죽은 코드 8908e70, 테스트·공백 f952bd3·d0e7bed, `Error` 처리 275b611·2d7525c, `SystemColor` 61fad52·9a17ac1.
- 레드 증거: b6856b9 26개 중 16개, 275b611 17개 중 1개, 61fad52 25개 중 2개 실패(감사 재현).
- 검사: 9a17ac1에서 감사의 `build --rerun-tasks` exit 0(client 430, server 404, core 1, 실패·건너뜀 0), AC-7 일치 없음, AC-8 1, golden·xmfiles·gradle diff 0, `moai trailer-check` ok.
- 감사: 8ab9c0b..d0e7bed, d0e7bed..2d7525c, 2d7525c..9a17ac1 모두 차단 없음.
- SPEC과 다른 점: 허용 목록은 134개(조사 132개에 `java.awt.LightweightDispatcher`, 화면 확인에서 거절된 `java.awt.SystemColor`를 더함). 열기와 임시 파일 되읽기는 `StackOverflowError`·`OutOfMemoryError`도 실패로 처리.
- AC 검사의 한계: 진행 창 픽스처는 headless에서 끝까지 읽지 못해 클래스 기술자를 대조함. AC-6의 앞 두 테스트는 경로만, AC-8은 생성 지점 수만 봄.
- AC-10 화면 확인: 변경 전 판에서 만든 `old.xmf`가 첫 시도에서 `Refused class: java.awt.SystemColor`로 거절됨. 9a17ac1에서 B 1~5에 대한 사용자 답 "all pass 했어".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
- AC-10: met
