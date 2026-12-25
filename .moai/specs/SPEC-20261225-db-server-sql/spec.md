---
id: SPEC-20261225-db-server-sql
title: "C11c: DB X노드의 SQL을 서버가 생성"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:5c9ef90b4454512d9d2e278e108c1f37a680b4b6ed0371b98b64db5dcc8e37de"}
parent: SPEC-20261222-java21-gradle-migration
---

# C11c: DB X노드의 SQL을 서버가 생성

## Intent

상위 Plan 9의 C11 가운데 셋째 단계입니다. DB X노드의 SQL은 서버가 테이블·열 목록에서 만들고, 실패·중지를 성공으로 돌려주지 않습니다.

- 지금은 클라이언트가 만든 SQL 문자열을 서버가 그대로 실행하고, 저장된 메타 `sql`도 검증 없이 실행합니다.
- 추출 SQL은 FK가 없는 테이블이 뒤에 오면 앞의 조인 조건을 지웁니다(`DBExt_Client_Module.ora_realSqlGen`). 곱집합을 뽑고도 성공합니다.
- Stop, 설정 없는 Run, 메타 생성 실패가 성공으로 끝납니다.
- 호출은 프로세스 안 그대로이고 REST 전환은 C11d입니다. 레거시 `xm-server`의 `xmgraph/xmxnode/xmxnodedb`를 고칩니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일은 상위 Plan 18에 적습니다.

## Non-goals

- REST 전환(C11d), 비밀번호 암호화(C13)
- WHERE 조건 화면, SQL 직접 편집
- Run마다 접속을 닫지 않는 문제, `;` 구분 형식 변경, DATE·LOB 서식
- 실패·중지 뒤 V노드에 남는 지난 데이터, 다시 연 프로젝트의 `SetSchema`가 대화상자에 기대는 문제
- 실제 Oracle 확인, `xm-core/**`와 `xmlib/**` 수정

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: DB X노드 클라이언트는 SQL 문장을 만들지 않고 선택한 열 목록과 테이블 목록만 서버에 넘겨야 한다(shall).
- REQ-2: 서버의 DB X노드 공개 메서드는 SQL 문장을 인자로 받지 않아야 한다(shall). 호출되지 않는 `CXMDataDBManager`, `CXMDBInfoManager`와 `ColumnOnlyOne` 경로는 지웁니다.
- REQ-3: When 서버가 열·테이블 목록을 받으면, 서버는 모든 이름을 큰따옴표로 감싸고 열마다 다른 별칭을 붙인 SELECT를 한 생성기로 만들어 화면 표시·미리보기·행 수·추출에 써야 한다(shall).
- REQ-4 (REQ-3): IF 목록이 비었거나, 이름이 C6 규칙에 맞지 않거나 접속의 목록에 없거나, 열의 테이블이 테이블 목록에 없으면, THEN 서버는 SQL을 실행하지 않고 영문 예외를 던져야 한다(shall).
- REQ-5: When 테이블이 둘 이상이면, 생성기는 선택 순서와 무관하게 선택 테이블 사이 FK의 모든 열 쌍을 조인 조건에 넣되 자기 자신을 가리키는 FK는 빼야 한다(shall).
- REQ-6 (REQ-5): IF FK로 모든 테이블이 이어지지 않거나 같은 두 테이블 사이에 FK가 둘 이상이면, THEN 서버는 SQL을 실행하지 않고 영문 예외를 던져야 한다(shall).
- REQ-7: When 노드 Run을 시작하면, 서버는 저장된 `sql` 키를 무시하고 저장된 `colList`·`tabList`로 SQL을 다시 만들어야 한다(shall).
- REQ-8 (REQ-7): IF 설정이 없거나, 접속·검증·행 수 조회·추출·파일 쓰기가 실패하면, THEN 노드 Run은 이번 실행 스레드가 끝나며 낸 값만 써서 ERROR를 돌려줘야 한다(shall).
- REQ-9: When 진행 창에서 Cancel을 누르거나 창을 닫으면, 그 실행은 진행 중인 조회를 `Statement.cancel`로 끊고 추출 파일 변환 없이 "실행 안 함"으로 끝나야 한다(shall). · failure: none — 시작 전에 누른 중지도 서버가 기억함
- REQ-10: When 추출이 끝나면, 서버는 실제 추출 행 수를 arc 메타 `NUMBER_OF_ROWS`에 써야 한다(shall).
- REQ-11 (REQ-10): IF 추출 파일의 행 수가 결과 집합에서 읽은 행 수와 다르면(값에 `;`나 줄바꿈이 있는 행 포함), THEN 서버는 실행을 실패로 돌려줘야 한다(shall).
- REQ-12: IF 목록 조회·미리보기·SQL 생성·메타 생성(지원하지 않는 열 타입 포함)이 실패하면, THEN DB X노드 창은 영문 오류를 보이고 설정을 저장하지 않으며 "변경됨"으로 처리하지 않아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `c791925`, `<S>`는 `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb`, `<C>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodedb`입니다. 테스트는 `@TempDir`와 가짜 JDBC만 쓰고 실제 앱 홈을 쓰지 않습니다. 새 테스트는 수정 전 레드를 기록합니다.

- AC-1 (REQ-1): 클라이언트에 SQL 생성 코드가 없음 · verify: `git grep -n -a -E '"SELECT |Select Distinct|" FROM |"where |ora_realSqlGen' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodedb; test $? -eq 1` → exit 0
- AC-2 (REQ-2): SQL 인자 메서드 제거 · verify: `git grep -n -a -E 'ColumnOnlyOne|sqlGenPreview\([^)]*String sql|CXMDataDBManager|CXMDBInfoManager' HEAD -- xm-server/src/main xm-client/src/main; test $? -eq 1` → exit 0
- AC-3 (REQ-3, REQ-4): 인용·별칭·거절 · verify: `$G :xm-server:test --tests '*ExtractQueryTest' --tests '*DBIdentifierCheckTest'` → exit 0(같은 이름의 열, `FROM_DATE` 열, 거절 이름은 실행 0회)
- AC-4 (REQ-5, REQ-6): 조인 · verify: `$G :xm-server:test --tests '*ExtractJoinTest'` → exit 0(EMP→DEPT와 DEPT→EMP가 같은 조인, 복합 FK, 자기 참조 제외, 끊긴 조합·다중 FK 거절)
- AC-5 (REQ-7): 저장 SQL 무시 · verify: `$G :xm-server:test --tests '*DBExtractTest'` → exit 0(메타 `sql`의 표식 SQL 실행 0회, 다시 만든 SQL로 성공)
- AC-6 (REQ-8, REQ-9): 실패와 중지 · verify: `$G :xm-server:test --tests '*DBExtractTest'` 와 `$G :xm-client:test --tests '*XNodeDBRunTest'` → exit 0(미설정·접속 실패·추출 예외·늦게 시작한 실행은 ERROR; 시작 전·행 사이·조회 중 Stop과 창 X는 실행 안 함이고 arc 파일 불변)
- AC-7 (REQ-10, REQ-11): 행 수 · verify: `$G :xm-server:test --tests '*DBExtractTest'` → exit 0(행 수 갱신; 값에 `;`·줄바꿈이 있으면 실패)
- AC-8 (REQ-12): 저장 실패 · verify: `$G :xm-client:test --tests '*XNodeDBSaveTest'` → exit 0(실패 때 메타 불변, `error` 저장 없음)
- AC-9 (REQ-1, REQ-2): 전체 빌드 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-core xmfiles xm-server/src/test/resources/golden | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-10 (REQ-8, REQ-12): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<scratch>` 에서 닿지 않는 DB 접속의 오류 안내와, 설정 안 한 DB X노드 Run이 성공으로 표시되지 않음. 접속에 성공한 뒤의 화면은 실제 DB가 없어 확인하지 못합니다.

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `<S>/**`, `<C>/{DBExt_Client_Module,XMDialogXNodeDB,XMXNodeDB,XNodeDBDialogPrgBar,DBLogin_Dialog}.java`, `xm-server/src/test/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb/**`, `xm-client/src/test/java/xmminer/xmclient/**`
- read-only: `xm-core/**`, `xmlib/**`, `p_Tree.java`, 골든 파일, `xmfiles/**`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일되는 골격(`CXMExtractQuery`)과 실패하는 테스트를 커밋하고 레드를 기록합니다.
3. 생성기·검증·FK 조인(REQ-3~6). 제약 이름이 든 FK 질의를 새로 두고 화면의 FK 표시는 그대로 둡니다.
4. 서버 API를 목록 입력으로 바꾸고 Run·메타가 생성기를 쓰게 합니다. 클라이언트 SQL 생성을 지웁니다(REQ-1, REQ-2, REQ-7). 컴파일 때문에 한 커밋이 될 수 있습니다.
5. 서버의 Stop·행 수·결과(REQ-9~11). 중지 표시는 실행 스레드를 띄우기 전에 초기화합니다.
6. 클라이언트의 Run 반환값, 스레드 생존 기준 진행 루프, 창 닫기(REQ-8, REQ-9).
7. 저장·조회 실패 표시(REQ-12).
8. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- 가짜 JDBC는 호출 계약만 확인합니다. Oracle 19c가 생성 SQL을 받는지, `cancel`이 조회를 실제로 끊는지는 확인하지 못합니다.
- 지금까지 성공하던 설정(곱집합, FK 없는 조합, 뷰 여러 개)이 거절되거나 결과가 달라집니다. 뷰에는 FK가 없습니다.
- 다른 스키마를 가리키는 FK는 `USER_*` 사전에 보이지 않아 끊긴 조합이 됩니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | FK로 이어지지 않는 조합은 거절한다 | 사용자 답(Interview Q1) | 곱집합 허용 |
| D-2 | 두 테이블 사이 FK가 여러 개면 거절한다 | 사용자 답(Interview Q2) | 모두 AND |
| D-3 | 자기 참조 FK는 조인에서 뺀다 | 사용자 답(Interview Q3) | 조건에 넣음 |
| D-4 | 저장 SQL 무시, `;`·줄바꿈 행은 실패, `Statement.cancel`, 레거시 수정과 클래스 2개 삭제 | 사용자 답(Interview Q4) | 항목별로 되돌림 |
| D-5 | 큰따옴표 인용은 새 생성기에만 적용하고 `sql` 키는 더 쓰지 않는다 | 리더 결정 | 레거시 문자열로 되돌림 |

## Interview

- Q1: FK로 이어지지 않는 테이블 조합은 어떻게 할까? → A: 실행 거절 (Recommended)
- Q2: 같은 두 테이블 사이에 FK가 둘 이상이면? → A: 실행 거절 (Recommended)
- Q3: 자기 참조 FK는? → A: 조인에서 제외 (Recommended)
- Q4: 저장 SQL 다시 생성, `;`·줄바꿈 실패, `Statement.cancel`, 레거시 수정·클래스 삭제를 적용할까? → A: 권장값 적용 (Recommended)

## Result

- 구현 head `af4fc71`(base `c791925`). 커밋: 레드 75dc0c6, 구현 50bf3c7, 감사 수정 eb1aea5·cd5dfff(다른 스키마 FK, 남는 미리보기 행), dd58ed6·af4fc71(마지막 페이지 "다음" 회귀).
- 레드 증거: 75dc0c6에서 서버 40개 중 32개, 클라이언트 11개 중 10개가 어서션 실패(감사 재현). eb1aea5에서 새 테스트 5개, dd58ed6에서 1개 실패. 구현 변이 11개 모두 테스트가 잡음(50bf3c7).
- 검사: af4fc71에서 감사의 `build --rerun-tasks` exit 0(테스트 730개, 실패·건너뜀 0). AC-1·AC-2 grep 일치 없음, AC-9 금지 경로 diff 0, `moai trailer-check` ok.
- SPEC과 다른 점: REQ-9는 "변환 없이 실행 안 함"이지만 추출 파일 변환을 시작한 뒤의 Stop은 무시하고 SUCCESS로 끝남(중간에 끊으면 arc가 반쯤 바뀜). 사용자에게 알렸고 화면 확인 답이 왔음. 그 밖에 출력 데이터 노드 없는 Run은 ERROR, SQL은 "SQL문 보기" 탭을 열 때 생성, 테이블 목록을 못 읽으면 창을 열지 않음, `tabList` 중복은 합침, lib 메타에 없는 열 타입은 쓰기 전에 거절.
- 감사: e0fe452..50bf3c7 차단 1건(B1), 50bf3c7..cd5dfff 차단 1건(D1), cd5dfff..af4fc71 차단 없음.
- AC-10 화면 확인: 안내한 1~6에 대한 사용자 답 "all pass 했어". 접속 성공 뒤의 화면과 실제 Oracle 19c는 확인하지 못함.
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
