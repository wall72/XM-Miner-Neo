---
id: SPEC-20261230-file-extractor-fixes
title: "File Extractor 기능 개선"
status: approved
revision: 1
created: 2026-12-30
approval: {by: user, at: 2026-12-30, basis: "승인 (Recommended)", digest: "sha256:2eed800732f0401bc92f1d551ad9c2246db929028c22475b3a3ddc6d41a06bb9"}
---

# File Extractor 기능 개선

## Intent

파일 노드가 CSV의 `"`를 값의 일부로 다루고, 설정 창의 여러 조작이 동작하지 않거나 값을 잃습니다. 따옴표 규칙을 더하고 설정 창 결함을 고칩니다.

## Docs

`"`로 감싼 컬럼명과 값은 `"`를 벗겨 읽습니다. 따옴표 안의 구분 문자는 자르지 않고 `""`는 `"` 한 글자입니다. 예: `"a,b",c`는 `a,b`와 `c`입니다. 결과를 CSV로 내보낼 때는 필요한 값만 다시 감쌉니다.

## Non-goals

- 여러 줄에 걸친 따옴표 필드
- 연관·순차 규칙이 쉼표가 든 값을 다루는 일(후속)
- 헤더 파일 형식 변경(DATE가 INTEGER로 저장되는 기존 동작, `^`·`]`가 깨지는 기존 동작)
- 다이얼로그 한글 문구의 번역

## Requirements

- REQ-1: 파일 노드는 구분 문자로 나눈 필드 전체를 감싼 `"`를 벗겨 읽어야 한다(shall).
- REQ-2 (REQ-1): IF `"`의 짝이 맞지 않거나 필드 일부만 감싸면, THEN 파일 노드는 글자를 그대로 두어야 한다(shall).
- REQ-3: 컬럼명·미리보기·행 수·추출은 같은 분리 규칙(따옴표 안의 구분 문자 유지, `""`→`"`)을 써야 한다(shall).
- REQ-4: 표와 통계의 CSV 내보내기는 구분 문자·`"`·개행이 든 값만 `"`로 감싸야 한다(shall).
- REQ-5: 파일 노드 Properties 창은 [구분 기호] 라디오를 현재 값이 보이는 읽기 전용으로 두어야 한다(shall).
- REQ-6: 파일 노드 Properties 창은 [누락데이터 표시]의 화면 값을 그대로 노드 설정에 유지해야 한다(shall).
- REQ-7: When 헤더파일 이름을 지정해 확인하면, 구분 기호 창은 그 헤더의 컬럼 정보를 적용해야 한다(shall).
- REQ-8 (REQ-7): IF 헤더 파일 읽기가 실패하면, THEN 구분 기호 창은 오류를 알리고 이전 설정을 유지해야 한다(shall).
- REQ-9: 지정한 커멘트 줄은 컬럼명 줄 유무와 관계없이 원본 파일의 줄 번호 기준으로 데이터에서 제외돼야 한다(shall).
- REQ-10: When 구분 기호 창에서 미리보기를 누르면, 창은 설정한 컬럼명 아래에 데이터 행만 보여야 한다(shall).
- REQ-11 (REQ-10): IF 파일의 데이터가 10행보다 적으면, THEN 창은 있는 행만 예외 없이 보여야 한다(shall).
- REQ-12: 값 목록이 빈 ENUMERATION 컬럼은 추출하면서 데이터에서 값을 모아야 한다(shall).
- REQ-13: 컬럼 정보 창의 취소·X 닫기·되돌리기는 창을 연 시점의 설정을 복원해야 한다(shall).
- REQ-14: 컬럼 정보 창은 화면에 보이는 Enumeration 편집 결과를 빈칸 자리표시자 없이 그대로 저장해야 한다(shall).
- REQ-15: When '다른 파일 참고'로 헤더 파일을 고르면, 컬럼 정보 창은 그 컬럼명·타입·Enumeration을 가져와야 한다(shall).
- REQ-16 (REQ-15): IF 컬럼 수가 다르거나 읽기가 실패하면, THEN 창은 오류를 알리고 아무것도 바꾸지 않아야 한다(shall).
- REQ-17: 사용 안 함 컬럼이 있는 추출 결과는 사용 컬럼 값이 그대로 읽혀야 한다(shall).

## Acceptance

명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`입니다. 새 테스트는 수정 전 실패를 기록합니다.

- AC-1 (REQ-1, REQ-2, REQ-3): 분리 규칙 · verify: `$G :xm-core:test --tests '*CsvLineTest'` → exit 0
- AC-2 (REQ-3): 컬럼명·미리보기·행 수·추출 일치 · verify: `$G :xm-server:test --tests '*CXMDataFileReaderTest' --tests '*FileNodeTempRowCountTest' --tests '*ParsePrecountTest'` → exit 0
- AC-3 (REQ-4): 내보낸 CSV를 다시 읽으면 같은 값 · verify: `$G :xm-server:test --tests '*TableEndpointTest' :xm-client:test --tests '*CsvExportLineTest'` → exit 0
- AC-4 (REQ-5, REQ-6): 라디오 읽기 전용, 누락 기호 저장·재오픈 유지 · verify: `$G :xm-client:test --tests '*ModifyPanelSettingsTest'` → exit 0
- AC-5 (REQ-7, REQ-8): 헤더 적용·실패 알림·재오픈 확인 · verify: `$G :xm-server:test --tests '*FileNodeHeaderFileTest' :xm-client:test --tests '*HeaderSelectPanelTest'` → exit 0
- AC-6 (REQ-9, REQ-10, REQ-11): 커멘트 줄·미리보기 · verify: `$G :xm-server:test --tests '*XMBXNodeFileGetRowsTest' :xm-client:test --tests '*HeaderSelectPanelTest'` → exit 0
- AC-7 (REQ-12): 빈 목록 자동 수집, 전부 빈 값이어도 행 보존, 재실행에 이전 목록 없음 · verify: `$G :xm-server:test --tests '*FileNodeEnumerationTest'` → exit 0
- AC-8 (REQ-13, REQ-14): 취소·X·되돌리기·무선택 적용·이름 변경 · verify: `$G :xm-client:test --tests '*HeaderSetPanelTest'` → exit 0
- AC-9 (REQ-15, REQ-16): 다른 파일 참고 · verify: `$G :xm-server:test --tests '*FileNodeEndpointTest' :xm-client:test --tests '*HeaderSetPanelTest'` → exit 0
- AC-10 (REQ-17): 미사용 컬럼 · verify: `$G :xm-server:test --tests '*ColumnSelect*Test'` → exit 0
- AC-11 (REQ-1, REQ-3): 전체 통과, 골든 파일 변화는 따옴표 제거뿐 · verify: `$G build --rerun-tasks` → exit 0, `git diff 4b543d2 -- xm-server/src/test/resources/golden`, `moai trailer-check main..HEAD` ok
- AC-12 (REQ-5, REQ-6, REQ-7, REQ-9, REQ-10, REQ-13, REQ-15): 사용자가 화면을 확인합니다 · verify: `./gradlew :xm-client:run -PminerDir=<임시 폴더>` 뒤 사용자 답

## Scope

- write: 이 SPEC, `README.md`, `xm-core/**`의 `xmfileio/CsvLine`과 테스트, `xm-server/src/**`, `xm-api/src/main/java/xmminer/xmapi/ApiPaths.java`, `xm-client/src/**`
- read-only: `xmfiles/**`
- forbidden: `gradle/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈

## Plan

단계마다 실패 테스트를 먼저 커밋합니다. 경로: S=서버 `xmxnodefile`, C=클라이언트 `xmxnodefile`.

1. 공용 분리기 `CsvLine`(split·quote).
2. 읽기·열 수 계산·`ParsePrecount`·`ExtractRunner`에 같은 규칙. 헤더 파일의 감싼 `"`도 벗깁니다. 한 커밋.
3. CSV 내보내기 세 곳(`XMBCORBATable`, `XMDialogTable`, `XMDialogVNodeStatistics`).
4. 빈 Enumeration(`CXMColumnInfoManager`, `XMBXNodeFile`).
5. 커멘트 줄·컬럼명 줄(서버와 두 패널).
6. `readHeaderFile`(노드 상태 불변, `FilePathPolicy` 검사, 컬럼 수 상한 `MAX_COUNT`)과 실패 전달.
7. 구분 기호 창(미리보기, 재오픈, 표에서 줄 지정).
8. Properties 창(라디오, 누락데이터).
9. 컬럼 정보 창(복원, X 닫기, Enumeration 편집, 백그라운드 filler 제거).
10. 다른 파일 참고.
11. 사용 안 함 컬럼 `.cidx`는 테스트로 먼저 재현하고, 재현되면 별도 커밋으로 고칩니다.
12. README, 전체 빌드, 감사, 화면 확인, Result.

## Risks

- 따옴표가 있는 원본은 컬럼명이 바뀝니다. 저장한 프로젝트의 아래 노드가 `"age"`를 기억하면 재추출 뒤 다시 설정해야 합니다.
- 테스트와 골든 파일 다수가 따옴표가 든 이름을 씁니다. 타입 지정 이름이 안 맞으면 조용히 STRING이 되므로 먼저 고칩니다.
- 쉼표가 든 값이 이제 규칙 마이닝까지 갑니다(`,`로 나누는 코드가 있음).
- 새 읽기 경로와 `ParsePrecount` 변경은 신뢰 경계라 감사에서 따로 봅니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | '다른 파일 참고'는 헤더 파일에서 가져오고 컬럼 수가 같을 때만 적용 | 사용자 답(Q1) | 버튼 비활성화 |
| D-2 | 빈 Enumeration은 데이터에서 자동 수집 | 사용자 답(Q2) | 모두 거부 |
| D-3 | 헤더 파일에는 사용 여부가 없어 가져온 컬럼은 모두 '사용' | 형식을 바꾸지 않음 | 헤더 형식에 사용 여부 추가 |
| D-4 | SPEC-20261223-file-data-encoding REQ-4("원본 문자 그대로")를 따옴표에 한해 바꿈 | 요청 | 따옴표 처리 제거 |
| D-5 | 내보내기는 필요할 때만 감쌈 | 벗긴 값의 열 밀림 방지 | 감싸지 않음 |
| D-6 | 헤더 모드로 바꾸면 컬럼명 줄은 지우고 커멘트 줄은 유지해 보임 | 데이터 파일의 머리 줄 보호 | 둘 다 초기화 |
| D-7 | 되돌리기 기준은 창을 연 시점 | 취소와 같게 | 마지막 적용 상태 |

## Interview

- Q1: '다른 파일 참고'의 동작은? → A: 헤더 파일에서 가져오기 (Recommended)
- Q2: 빈 Enumeration 목록은? → A: 데이터에서 자동 수집 (Recommended)
- Q3: 이 SPEC(revision 1, sha256:2eed800732f0401bc92f1d551ad9c2246db929028c22475b3a3ddc6d41a06bb9)을 승인할까? → A: 승인 (Recommended)
