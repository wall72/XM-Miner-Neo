---
id: SPEC-20261223-oracle19c-only
title: "DB X노드 Oracle 19c 전용(ojdbc17), MS-SQL 제거, 자격 증명·값 출력 제거, 바인딩과 식별자 대조"
status: completed
revision: 2
created: 2026-12-23
approval: {by: user, at: 2026-12-23, basis: "개정 2판: 세 가지 모두 지금 (Recommended)", digest: "sha256:01c748c3bdf49daf190aab0d1355fc6c8d9f8231b76fb75856b7b0dfe85f6b3e"}
parent: SPEC-20261222-java21-gradle-migration
---

# DB X노드 Oracle 19c 전용(ojdbc17), MS-SQL 제거, 자격 증명·값 출력 제거, 바인딩과 식별자 대조

## Intent

상위 SPEC Plan 7(C6)과 Plan 13·14의 DB X노드 후속 작업입니다.

- 빌드에 JDBC 드라이버가 없어서 DB X노드는 지금 `Class.forName`에서 실패합니다(`CXMDBConn.java:23`). `com.oracle.database.jdbc:ojdbc17:23.26.4.0.0`(상위 D-6)을 넣습니다.
- MS-SQL(jTDS) 지원은 사용자 결정으로 없앱니다(상위 Interview Q7). 서버 `CXMMSSQL.java`, `CXMDataDBModule`의 `ms_*` 메서드, 클라이언트 로그인 콤보·분기·트리 노드 이름에 퍼져 있습니다.
- `CXMDBConn.java:27`이 드라이버·URL·로그인 ID·비밀번호를 한 줄로 표준 출력에 찍습니다. Oracle URL은 자격 증명을 담을 수도 있습니다. 추출 값과 SQL도 찍힙니다(`CXMDataDBModule.java:601,620`, `XMBXNodeDB.java:89,115,263`).
- `CXMORASQL`은 테이블·제약 이름을 SQL 문자열에 이어 붙입니다(`:21,32-33,41-42,61`, `:83,95`).
- `CXMConvertType.java:63-82`의 KSC5601 재변환은 Thin 드라이버가 이미 유니코드를 돌려주므로 AL32UTF8 DB에서 한글을 깨고, `sys.props$`를 못 읽으면 NPE로 끝납니다.
- 추출 중 NULL 값은 `CXMDataDBModule.java:619`에서 NPE가 나고 `:632`가 삼켜서, 일부만 추출되고도 성공으로 보입니다.
- 로그인 실패는 `DBLogin_Dialog.java:209-211`이 삼켜서 화면에 아무 표시가 없습니다.

실제 Oracle 19c가 없으므로(상위 Interview Q14) 테스트는 JDK `java.lang.reflect.Proxy`로 만든 가짜 JDBC로 계약(바인딩, 출력 없음, 대조, NULL)만 고정합니다.

## Docs

- README의 DB 지원 줄을 Oracle 19c(ojdbc17)로 고치고 MS-SQL을 지웁니다(C5 Docs가 C6에 넘긴 일).
- `NOTICE`에 ojdbc17 고지 한 줄을 넣고, `licenses/FUTC-ojdbc.txt`에 jar 안 `META-INF/license.txt`(Oracle Free Distribution, Hosting, and Use Terms and Conditions v1.0, 2022-06-28) 전문을 바꾸지 않고 둡니다(Interview Q1, D-9).

## Non-goals

- 메타 `Login_info` 형식(`드라이버^URL^ID^비밀번호`)과 평문 저장: C13에서 암호화합니다. C6은 형식을 바꾸지 않습니다.
- 클라이언트가 만든 SQL 문장을 서버가 그대로 실행하는 구조: C11 REST 전환에서 서버가 SQL을 만들게 합니다(D-5).
- 프로젝트 이름으로 경로를 만드는 곳의 검증: C8·C11에서 다룹니다.
- DATE 서식, LONG/LOB 열, 이름이 같은 열, `;`·줄바꿈이 든 값
- 대화상자의 기존 한글 문구 영문화(C5b D-2)
- `xm-core`의 `datatype.meta`(MS 타입 포함): C3 골든 입력이라 그대로 둡니다.
- 호출되지 않는 `CXMDataDBManager`·`CXMDBInfoManager`·`CXMCharOrBytePlus`의 정리: 컴파일될 만큼만 고칩니다(D-4).
- 실제 Oracle 19c에서의 확인: 사전 뷰 SQL, `ROWNUM` 페이징, 드라이버 오류 문구는 확인하지 못한 것으로 남깁니다.

## Requirements

- REQ-1: `xm-server`와 `xm-client`의 런타임 클래스패스와 `xm-client`의 `installDist` 배포본은 `com.oracle.database.jdbc:ojdbc17:23.26.4.0.0`을 담아야 한다(shall).
- REQ-2: DB X노드는 MS-SQL 클래스·분기·드라이버 이름·URL 형식·UI 항목 없이 Oracle 드라이버로만 접속해야 한다(shall).
- REQ-3 (REQ-2): IF 접속 URL이 `jdbc:oracle:thin:@`로 시작하지 않으면, THEN `CXMDBConn`은 접속을 시도하지 않고 영문 메시지 예외를 던져야 한다(shall).
- REQ-4: When DB 로그인 대화상자의 접속이 실패하면, 대화상자는 열린 채로 자격 증명과 URL이 없는 영문 오류 메시지를 보여야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-5: DB X노드는 로그인 ID, 비밀번호, 접속 URL, 추출한 값, SQL 문, JDBC 드라이버 예외 메시지를 표준 출력·표준 오류에 쓰지 않아야 한다(shall). 드라이버 오류는 오류 코드와 SQLState만 남긴다.
- REQ-6: `CXMORASQL`의 데이터 사전 질의는 테이블·제약 이름과 행 번호를 `PreparedStatement` 바인딩으로 넘기고, 테이블 목록은 `USER_TABLES`·`USER_VIEWS`에서 읽어야 한다(shall).
- REQ-7: When 서버 DB 모듈이 이름을 직접 받는 메서드(`getColumnAll`, `getColumnList`, `getFKTable`, `sqlGenView`, `sqlQuery`, `sqlGenPreview`)가 테이블·열 이름을 SQL에 넣으면, 그 이름은 같은 접속의 메타데이터 목록에 정확히 있어야 한다(shall).
- REQ-8 (REQ-7): IF 이름이 목록에 없으면, THEN 서버 DB 모듈은 SQL을 실행하지 않고 영문 메시지 예외를 던져야 한다(shall).
- REQ-9: DB X노드의 미리보기와 추출은 JDBC `getString` 값을 문자 집합 변환 없이 써야 한다(shall).
- REQ-10: When 추출 중 NULL 열 값을 만나면, DB X노드는 그 칸을 빈 값으로 쓰고 다음 행을 계속 추출해야 한다(shall).
- REQ-11 (REQ-10): IF 추출 중 NULL이 아닌 다른 예외가 나거나 `CXMDBExtractRunner`의 데이터·인덱스 쓰기가 실패하면, THEN DB X노드의 실행은 성공을 돌려주지 않고 실패(-1)를 돌려줘야 한다(shall).
- REQ-12: `README.md`는 DB 지원을 Oracle 19c(ojdbc17)로 적고 MS-SQL을 언급하지 않아야 하며, `NOTICE`와 `licenses/`는 ojdbc17 라이선스 고지를 담아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `b32ea3cbf8ded70b1d328fb3c21a60b3f383497d`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 `@TempDir`와 가짜 JDBC만 쓰고, 실제 앱 홈과 실제 DB는 쓰지 않습니다. 자격 증명 대신 테스트 전용 센티널 문자열을 씁니다.

- AC-1 (REQ-1): ojdbc17이 클래스패스와 배포본에 있고 등록된다 · verify: `$G :xm-server:dependencies --configuration runtimeClasspath | grep -c 'com.oracle.database.jdbc:ojdbc17:23.26.4.0.0'` → `1` 이상(`:xm-client`도 같음); `$G :xm-server:test --tests '*OracleDriverRegistrationTest'` → exit 0(`DriverManager.getDriver("jdbc:oracle:thin:@//127.0.0.1:1521/X")`의 클래스가 `oracle.jdbc.`로 시작, 네트워크 접속 없음; 수정 전 레드 `No suitable driver`); `$G :xm-client:installDist` 뒤 `ls xm-client/build/install/xm-client/lib/ | grep -c '^ojdbc17-23.26.4.0.0.jar$'` → `1`
- AC-2 (REQ-2): MS-SQL 흔적이 없다 · verify: `test ! -e xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb/CXMMSSQL.java`; `git grep -n -a -i -E 'jtds|sqlserver|CXMMSSQL|Employee_Cursor|(^|[^A-Za-z])ms_[A-Za-z]+\(|MS-SQL' HEAD -- xm-server/src/main xm-client/src/main README.md; test $? -eq 1`; `git grep -n -a -F 'oracle.jdbc.driver.OracleDriver' HEAD -- xm-server/src/main xm-client/src/main; test $? -eq 1`
- AC-3 (REQ-3, REQ-5): 접속은 Oracle URL만 받고 자격 증명을 찍지 않는다 · verify: `$G :xm-server:test --tests '*DBConnTest' --tests '*DBDriverMessageTest'` → exit 0(가짜 `SQLException` 메시지에 센티널을 넣은 실패 경로에서 캡처한 stdout·stderr에 그 메시지가 없고 오류 코드는 남음, 개정 2판 수정 전 레드 기록; 센티널 ID·비밀번호·URL로 가짜 접속기를 쓸 때와 가짜 `SQLException` 실패 경로에서 캡처한 stdout·stderr에 센티널 없음, 비Oracle URL은 접속 시도 0회와 영문 예외; 수정 전 레드 `CXMDBConn.java:27` 출력 기록); `git grep -n -a -iE 'print.*(password|passwd|loginID|url)' HEAD -- xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodedb; test $? -eq 1`
- AC-4 (REQ-4): 로그인 실패가 보인다 · verify: `$G :xm-client:test --tests '*DBLoginActionTest'` → exit 0(동작이 같은 이음새를 테스트 커밋에 넣어, 실패하면 센티널이 없는 영문 메시지를 돌려주고 `Login_info`를 저장하지 않으며, 성공하면 `[Login_info]` 한 줄이 4칸 `^` 형식 그대로; 수정 전 어서션 레드 기록)
- AC-5 (REQ-5, REQ-10, REQ-11): 추출이 값을 찍지 않고 NULL을 빈 칸으로 쓴다 · verify: `$G :xm-server:test --tests '*DBExtractTest'` → exit 0(가짜 결과 집합에 센티널 값과 NULL; 캡처 출력에 센티널 값·SQL 없음, `.data`에 모든 행, NULL은 빈 칸, NULL이 아닌 예외면 -1, `CXMDBExtractRunner`의 쓰기 실패면 -1; 개정 2판 케이스의 수정 전 레드 기록)
- AC-6 (REQ-6): 사전 질의가 바인딩을 쓴다 · verify: `$G :xm-server:test --tests '*CXMORASQLBindTest'` → exit 0(실행 SQL에 `?`가 있고 리터럴 이름이 없으며 바인딩 값이 기대와 같음, 테이블 목록 SQL이 `USER_TABLES`·`USER_VIEWS`, 테이블 전체 보기(`ora_sqlGenSection`)의 행 번호가 바인딩 값; 수정 전 레드 기록); `git grep -n -a -E "'\"\s*\+|\+\s*\"'" HEAD -- xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb/CXMORASQL.java; test $? -eq 1`
- AC-7 (REQ-7, REQ-8): 목록에 없는 이름은 실행되지 않는다 · verify: `$G :xm-server:test --tests '*DBIdentifierCheckTest'` → exit 0(작은따옴표를 넣은 이름, `;`를 넣은 이름, 대소문자만 다른 이름은 SQL 실행 0회와 영문 예외, 목록에 있는 이름은 통과; 수정 전 레드 기록)
- AC-8 (REQ-9): 값을 다시 변환하지 않는다 · verify: `$G :xm-server:test --tests '*DBCharsetPassThroughTest'` → exit 0(`NLS_CHARACTERSET`이 AL32UTF8일 때, KO16MSWIN949일 때, 질의가 실패할 때 모두 미리보기 값이 `홍길동`; 수정 전 레드 기록)
- AC-9 (REQ-12): 문서와 고지 · verify: `grep -cF 'Oracle 19c' README.md` → `1` 이상, `grep -ciE 'MS-SQL|SQL Server' README.md` → `0`, `grep -cF 'ojdbc17' NOTICE` → `1` 이상, `licenses/FUTC-ojdbc.txt`가 jar 안 `META-INF/license.txt`와 바이트가 같음(`unzip -p <ojdbc17 jar> META-INF/license.txt | cmp - licenses/FUTC-ojdbc.txt` → exit 0), `NOTICE`가 이 파일을 가리킴
- AC-10 (REQ-1, REQ-2, REQ-5): 전체 빌드가 통과하고 골든 파일이 그대로다 · verify: `$G build --rerun-tasks` → exit 0, `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core/src/main/resources | wc -l` → `0`, `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`, 상위 AC-4 grep → exit 1
- AC-11 (REQ-2, REQ-4, REQ-5): 사용자가 화면을 확인한다 · verify: `$G :xm-client:run -PminerDir=<S>/check`로 DB Extract 노드와 V노드를 잇고 Edit를 연다. 사용자가 다음 항목의 통과 여부를 알려 주고, 그 답과 로그 검사를 Result에 기록한다 — (1) 드라이버 줄이 Oracle 고정 표시, (2) New를 누르면 URL 틀이 `jdbc:oracle:thin:@//127.0.0.1:1521/ORCL`, (3) 열려 있지 않은 포트(`jdbc:oracle:thin:@//127.0.0.1:1/X`)와 테스트용 ID·비밀번호로 OK를 누르면 영문 오류가 뜨고 대화상자가 남음, (4) 실행 로그에 그 ID·비밀번호·URL이 없음(`grep -c` → `0`), (5) 취소하면 닫힘. 테이블 목록 이후 단계는 실제 DB가 없어 확인하지 못한 것으로 적는다.

## Scope

- write: 이 SPEC, 상위 SPEC의 Plan 7·13·14·18 줄, `gradle/libs.versions.toml`(ojdbc 버전과 라이브러리 줄), `xm-server/build.gradle.kts`(`runtimeOnly` 한 줄), `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb/{CXMDBExtractRunner,CXMDBConn,CXMSQLManager,CXMORASQL,CXMMSSQL,CXMDataDBModule,XMBXNodeDB,CXMConvertType,CXMDataDBManager,CXMDBInfoManager}.java`(`CXMMSSQL`은 삭제), `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/{DBLogin_Dialog,DBExt_Client_Module,XMDialogXNodeDB,p_Tree}.java`, `README.md`, `NOTICE`, `licenses/FUTC-ojdbc.txt`(새 파일), `xm-server/src/test/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb/**`, `xm-client/src/test/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/**`
- read-only: `xm-core/**`, `XMXNodeDB.java`, `XMXNode.java`, `XMMinerFrame.java`, `XmTestProject.java`, 골든 파일, `xmfiles/**`, 루트 `build.gradle.kts`, `xm-client/build.gradle.kts`
- forbidden: `settings.gradle.kts`, `xm-core/build.gradle.kts`, `gradle/wrapper/**`, `.moai/project.yaml`, `.claude/**`
- 테스트와 AC는 실제 앱 홈과 실제 DB를 쓰지 않습니다. 보고서·로그·SPEC에 자격 증명 값을 적지 않습니다.

## Plan

1. 이 SPEC과 상위 Plan 보정을 문서 커밋으로 넣습니다.
2. 실패하는 테스트를 커밋합니다: `FakeJdbc`(JDK `Proxy`로 `Connection`·`PreparedStatement`·`Statement`·`ResultSet`·메타데이터를 만들고 실행 SQL과 바인딩 값을 기록), AC-1·AC-3~AC-8의 테스트, 동작이 같은 이음새(`CXMDBConn`의 접속기 주입, `DBLogin_Dialog`의 접속·저장 정적 메서드). 각 레드를 기록합니다.
3. 카탈로그와 `xm-server`에 `runtimeOnly` ojdbc17을 넣습니다(Maven Central에서 받아야 함). `xm-client`는 `xm-server` 의존으로 따라옵니다.
4. `CXMDBConn`: `:27` 출력과 `printStackTrace`를 지우고, URL 접두사를 확인하고, 늘 `CXMORASQL`을 쓰고, `Class.forName`은 빼거나 `oracle.jdbc.OracleDriver`로 바꿉니다. 저장된 `Login_info[0]` 드라이버 이름은 무시합니다(D-3).
5. MS-SQL 제거: 서버 `CXMMSSQL` 삭제, `ms_*`와 MS용 `getFKTable`·`getFKColumn`, `XMBXNodeDB`의 else 분기, `CXMDataDBManager` 분기; 클라이언트 `ms_*`, 로그인 콤보와 `M*` 저장 줄, `XMDialogXNodeDB` 분기, `p_Tree.java:57`.
6. `CXMORASQL`을 `?` SQL로 바꾸고 `CXMDataDBModule`에 `PreparedStatement` 실행 도우미를 둡니다. 테이블 목록은 `USER_TABLES`·`USER_VIEWS`로 바꿉니다.
7. 이름 대조: 테이블 목록과 `ResultSetMetaData`·`DatabaseMetaData` 열 목록으로 대조합니다.
8. `CXMConvertType`의 문자 집합 변환과 `getCharSet`·`sys.props$` 질의를 없앱니다.
9. 추출: NULL은 빈 칸, 삼키던 예외는 -1, `CXMDataDBModule.java:601,620`과 `XMBXNodeDB.java:89,115,263` 출력을 지웁니다.
10. 로그인 대화상자: 드라이버 줄을 `Oracle` 고정 표시로, New의 URL 틀을 서비스 이름 형식으로, 실패는 영문 `JOptionPane`으로 보입니다.
11. README를 고치고, `NOTICE`에 `Oracle JDBC Driver (com.oracle.database.jdbc:ojdbc17:23.26.4.0.0), unmodified — Oracle Free Use Terms and Conditions; see licenses/FUTC-ojdbc.txt` 줄을 넣고, `licenses/FUTC-ojdbc.txt`는 Gradle 캐시의 jar에서 `META-INF/license.txt`를 그대로 꺼내 둡니다.
12. AC-1~AC-10을 실행하고 Result를 적은 뒤, 사용자에게 AC-11 체크리스트를 드립니다. 남은 후속 작업은 상위 Plan 18에 적습니다.
13. (개정 2판, 전체 감사 뒤) 실패하는 테스트를 먼저 커밋합니다: `DBDriverMessageTest`(드라이버 예외 메시지가 출력되지 않음), `DBExtractTest`에 `CXMDBExtractRunner` 쓰기 실패 → -1, `CXMORASQLBindTest`에 테이블 전체 보기의 행 번호 바인딩.
14. `CXMDataDBModule`·`XMBXNodeDB`의 드라이버 `getMessage()` 출력(약 20곳)을 오류 코드·SQLState만 남기게 바꾸고, 클라이언트로 가는 `JavaException`에도 드라이버 메시지를 넣지 않습니다. `CXMDBExtractRunner.java:94-97`은 예외를 삼키지 않고 실패를 돌려주며, `CXMDataDBModule.java:506`이 그 값을 확인합니다.

## Risks

- 실제 Oracle 19c가 없습니다. 사전 뷰 SQL, `ROWNUM` 페이징, DATE·LONG·LOB 동작, 드라이버 오류 문구는 가짜 JDBC로 검증할 수 없고 확인하지 못한 것으로 남습니다.
- 가짜 JDBC 테스트는 계약만 고정하고 SQL 문법은 고정하지 않습니다.
- 드라이버 예외 메시지에 호스트나 URL이 섞일 수 있고 URL에 자격 증명을 넣는 형식도 있으므로, 화면 오류(REQ-4)는 예외 메시지를 그대로 보이지 않습니다.
- ojdbc17이 런타임에 들어오면 `DriverManager`가 서비스 로더로 등록합니다. 테스트가 실제 접속을 시도하지 않도록 접속기 이음새를 씁니다.
- ojdbc17과 그 의존성을 받으려면 네트워크가 필요합니다(상위 Risks, D-6).
- FUTC 재배포 조건: 수정하지 않은 jar, 라이선스 사본 동봉, 고지 표시 유지, 사용자에게 jar 사용 추가 요금 없음, 수출통제 준수, 역공학 금지. 웹 원문(2021-06-09판)과 jar 안 문서(2022-06-28 v1.0)의 문구가 조금 다르며, 배포에는 jar 안 문서를 씁니다. 법률 자문이 아니며, 앱 자체 라이선스와의 양립은 확인하지 않았습니다.
- ojdbc17 jar의 manifest `Class-Path: oraclepki.jar`는 Oracle Wallet용이며 배포본에 없습니다. 지갑 접속은 이번 범위 밖입니다.
- 클라이언트가 만든 SQL을 서버가 실행하는 구조와 메타 비밀번호 평문 저장은 C11·C13까지 남습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 접속 URL은 `jdbc:oracle:thin:@`로 시작하는 SID·서비스 이름·기술자 형식을 모두 받고, 기본 틀은 서비스 이름 형식이다 | 사용자 답(Interview Q2) | SID 기본으로 되돌린다 |
| D-2 | 드라이버 줄은 `Oracle` 고정 표시로 바꾼다 | 사용자 답(Interview Q3) | 콤보를 되살린다 |
| D-3 | 서버는 저장된 드라이버 이름을 무시하고 늘 Oracle로 접속한다 | 리더 결정: 예전 jTDS·Oracle 이름이 저장된 프로젝트도 열리게 함 | 이름이 다르면 오류로 한다 |
| D-4 | 호출되지 않는 클래스 3개는 컴파일될 만큼만 고친다 | 리더 결정: 범위 밖 정리는 하지 않음 | 지운다 |
| D-5 | 이름 대조는 서버가 이름을 직접 받는 메서드에만 넣고, SQL 문장 생성은 C11로 미룬다 | 리더 결정: 클라이언트 SQL 구조는 REST 전환 때 바꿈 | C6에서 서버가 SQL을 만든다 |
| D-6 | KSC5601 재변환과 `sys.props$` 질의를 없앤다 | 리더 결정: Thin 드라이버가 유니코드를 돌려줌 | 변환을 되살린다 |
| D-7 | 테스트는 JDK `Proxy` 가짜 JDBC로 한다 | 리더 결정: Docker 없음, 새 테스트 의존성 없음, 오프라인 실행 | H2를 넣는다 |
| D-8 | NULL은 빈 칸으로 쓰고 계속하며, 그 밖의 예외는 실패로 돌려준다 | 사용자 답(Interview Q4) | 문자열 `NULL`로 쓴다 |
| D-10 | 전체 감사의 비차단 지적 3개(runner 반환값, 드라이버 메시지 출력, 전체 보기 페이징 테스트)를 C6에서 고친다 | 사용자 답(Interview Q5) | 후속 작업으로 미룬다 |
| D-9 | ojdbc17은 배포본에 넣고, jar 안 FUTC v1.0 전문을 `licenses/FUTC-ojdbc.txt`로 함께 배포한다 | 사용자 답(Interview Q1), 조사 결과(POM `<licenses>`가 FUTC, jar `META-INF/license.txt`가 "redistributing unmodified Programs"를 허용하고 "include a copy of this license"를 요구, 2026-12-23 확인) | 배포본에서 빼고 README에 직접 두는 방법을 적는다 |

## Interview

- Q1: ojdbc17을 배포본(`installDist`의 `lib/`)에 넣을까? → A: 포함, 라이선스 확인 뒤 고지 (Recommended)
- Q2: DB 로그인이 받을 접속 URL 형식은? → A: 모두 받고 기본은 서비스 이름 (Recommended)
- Q3: MS-SQL을 없앤 뒤 로그인 대화상자의 드라이버 줄은? → A: Oracle 고정 표시 (Recommended)
- Q4: 추출 중 NULL 값은? → A: 빈 값으로 쓰고 계속 (Recommended)
- Q5: 전체 감사 지적 3개(runner 반환값, 드라이버 메시지 출력, 전체 보기 페이징 테스트)를 머지 전에 고칠까? → A: 세 가지 모두 지금 (Recommended)

## Result

검증 기준: 브랜치 `spec/oracle19c-only-20261223`, head `de4256e83dcddb00cc29694ac58940ea3f2c238c`, 기준선 `b32ea3cbf8ded70b1d328fb3c21a60b3f383497d`, 2026-12-23 구현 에이전트가 AC-1~AC-10을 실행했습니다. 커밋: `70808fd` 실패하는 테스트와 동작이 같은 이음새(`FakeJdbc`, `CXMDBConn` 접속기, 로그인 접속·저장 정적 메서드), `68b22fa` ojdbc17, `e4fcad4` Oracle 전용과 MS-SQL 제거(Plan 4·5를 합침: `XMBXNodeDB`가 드라이버 이름으로 분기해서 나누면 컴파일되지 않음), `91d9ef3` 바인딩, `2c0e1a4` 이름 대조, `15e064d` KSC5601 재변환 제거, `a3e3ba2` NULL·예외, `a0bf18e`·`057ba91` 보안 리뷰 반영, `6c1569c` 로그인 대화상자, `e903fde` README·NOTICE·FUTC, `de4256e` 주석.

- AC-1: met — runtimeClasspath의 ojdbc17 서버 1·클라이언트 1, `OracleDriverRegistrationTest` 통과(수정 전 레드 `No suitable driver`), `installDist`의 `lib/`에 `ojdbc17-23.26.4.0.0.jar` 1. 전이 의존성 없음(manifest의 `Class-Path: oraclepki.jar`는 지갑용이라 넣지 않음).
- AC-2: met — `CXMMSSQL.java` 없음, MS-SQL grep rc 1, `oracle.jdbc.driver.OracleDriver` grep rc 1. AC-2 두 번째 grep은 처음에 `ms_[A-Za-z]+\(`로 적어 범위 밖 C4.5의 `Getms_modelname(`·`Setms_modelname(` 6줄(`XMMNodeC45.java:70,75,395`, `XMMNodeC45DLG.java:1284,1774`, `XMBMNodeC45.java:542`)에 오탐으로 걸렸습니다. 리더가 verify 문구를 `(^|[^A-Za-z])ms_[A-Za-z]+\(`로 고쳤습니다(head 0줄, 기준선 29줄로 수정 전 레드 유지). 승인 다이제스트에 들어가는 결정은 바뀌지 않았습니다.
- AC-3: met — `DBConnTest` 5개 통과(수정 전 레드 4개: `CXMDBConn.java:27` 출력에 센티널, 비Oracle URL에 예외 없음, 저장된 드라이버 이름으로 MS-SQL 선택), 출력 grep rc 1.
- AC-4: met — `DBLoginActionTest` 2개 통과(수정 전 레드: 실패 메시지 빈 문자열).
- AC-5: met — `DBExtractTest` 3개 통과(수정 전 레드 3개: 값·SQL 출력, NULL이 아닌 예외에서 0).
- AC-6: met — `CXMORASQLBindTest` 4개 통과(수정 전 레드: `SELECT * FROM TAB`, 리터럴 `'EMP'`, 행 번호 리터럴), 따옴표 연결 grep rc 1.
- AC-7: met — `DBIdentifierCheckTest` 8개 통과(수정 전 레드 3개 + 보안 리뷰 레드 3개). 보안 리뷰(목록에 있지만 따옴표 없이 쓰면 안전하지 않은 이름)를 반영해, 목록 대조 전에 따옴표 없는 Oracle 식별자(첫 글자 문자, 뒤는 문자·숫자·`_`·`$`·`#`, 소문자 없음, 한글 허용)만 받고, `sqlMaker`·`getRowCount`의 `toUpperCase`를 없앴습니다. 변이 1개(전체 보기의 열 이름 검사 되돌림)를 잡았습니다.
- AC-8: met — `DBCharsetPassThroughTest` 3개 통과(수정 전 레드: `???`, `sys.props$` 질의, null).
- AC-9: met — README `Oracle 19c` 2줄·`MS-SQL|SQL Server` 0줄, NOTICE `ojdbc17` 2줄, `licenses/FUTC-ojdbc.txt`가 jar 안 `META-INF/license.txt`와 `cmp` 0.
- AC-10: met — `build --rerun-tasks` exit 0(테스트: core 1, server 92, client 112, 실패 0), 골든·`xmfiles`·`xm-core` 리소스 diff 0, 작업 트리 깨끗함, 상위 AC-4 grep rc 1.
- AC-11: met — 2026-12-23 사용자 답 "모두 Pass": (1) 드라이버 줄 `Oracle` 고정 표시, (2) New의 URL 틀 `jdbc:oracle:thin:@//127.0.0.1:1521/ORCL`, (3) 닫힌 포트 URL과 테스트용 ID·비밀번호로 영문 오류가 뜨고 대화상자가 남음, (5) 취소하면 닫힘. (4) 실행 로그(2줄)에서 그 테스트 ID·비밀번호·URL과 `jdbc:oracle`의 `grep -c`가 모두 0, 예외 0줄. 남은 한 줄은 새 노드의 메타 파일이 아직 없다는 기존 안내(`CXMMetaDataReader : fileOpen_error=…xnodedb.meta`)입니다. 테이블 목록 이후 단계는 실제 DB가 없어 확인하지 못했습니다.

개정 2판(전체 감사 `268b37f` PASS 뒤 비차단 지적 3개, D-10): head `8aa0936c16c602e75534a8407f43e8473114b2f1`. 커밋: `9c49053` 실패하는 테스트(수정 전 exit 1, 19개 중 11개 어서션 실패: `DBDriverMessageTest` 9/9에서 예외·출력에 센티널 드라이버 메시지, `DBExtractTest` 쓰기 실패 2개 `expected: <-1> but was: <0>`; `fullTableViewBindsRowNumbers`는 이미 맞는 동작을 고정하므로 수정 전에도 통과), `28424a2` runner 쓰기 실패 → -1(`CXMDBExtractRunner`가 -1을 돌려주고 `ora_sqlExeEnd`가 음수면 `JavaException`), `8aa0936` 드라이버 메시지 대신 `DB error (code N, SQLState S)`(`dbError`·`safeMessage`, `createStmtQuery`·`preparedQuery`의 포장과 출력 지점 전부, `CXMDBConn.dbDisConnect`, 호출되지 않는 `CXMDBInfoManager` 포함).

- AC-3: met — `DBConnTest` 5개·`DBDriverMessageTest` 9개 통과, 출력 grep rc 1. `git grep -n -a -E 'print.*getMessage\(\)|printStackTrace' HEAD -- xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodedb` → head 0줄(rc 1), `41faffe` 27줄.
- AC-5: met — `DBExtractTest` 5개 통과.
- AC-6: met — `CXMORASQLBindTest` 5개 통과, 따옴표 연결 grep rc 1. 변이 M1(전체 보기 바인딩을 리터럴로)·M2(`rowSet - 1` → `rowSet`)가 잡힘.
- AC-10: met — `build --rerun-tasks` exit 0(core 1, server 104, client 112, 실패 0), 골든 diff 0, 작업 트리 깨끗함, `git diff --check` 0, `moai trailer-check main..HEAD` ok.
- 증분 감사(`268b37f..095782b`)의 비차단 지적, 후속 작업 후보: 0행 추출이 성공이라는 경계 테스트 없음(`CXMDataDBModule.java:521`), `safeMessage`의 일반 예외 분기와 `CXMDBConn.dbDisConnect` 메시지를 고정하는 테스트 없음(`:46`, `CXMDBConn.java:64`), runner 실패 때 부분 파일이 남고 스트림이 닫히지 않음(`CXMDBExtractRunner.java:33-37,94-98`, 원래 있던 문제, 이제 실행 결과는 -1).
- 변이 7개 모두 잡힘(runner `return 0`, 호출부 검사 제거, `dbError`에 메시지 덧붙임, `createStmtQuery`·`preparedQuery`를 `getMessage()`로 되돌림 포함). 실제 Oracle의 오류 코드·SQLState 값은 가짜 `SQLException`(942, 42000)으로만 확인했습니다.
- 참고(AC 아님): 소문자나 공백이 든 따옴표 식별자로 만든 테이블·열은 이제 거절됩니다(보안 쪽으로 좁힘). 후속 작업 후보: `ora_sqlVerifyCheck`의 공백 없는 `where` 연결, `XMBXNodeDB.ColumnOnlyOnesqlQuery`의 인자 무시, 클라이언트 `XMXNodeDB.Run`의 `printStackTrace`(지금은 안전한 영문 메시지만 찍힘). 실제 Oracle 19c에서는 확인하지 못했습니다.
