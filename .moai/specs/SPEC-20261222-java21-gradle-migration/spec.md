---
id: SPEC-20261222-java21-gradle-migration
title: "레거시 XM-Miner를 Gradle 9.9.4 + Java 21로 이관"
status: completed
revision: 1
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "4개 모두 승인 (Recommended)", digest: "sha256:2cb7facb201602f7f8e94d99fd2939914bf45abd88c2eae38676da3ab39b16bd"}
---

# 레거시 XM-Miner를 Gradle 9.9.4 + Java 21로 이관

## Intent

JDK 1.2.2와 `make.bat`(평범한 `javac`)으로만 빌드되던 XM-Miner(Java 파일 283개, 약 7만 6천 줄, 테스트 없음)를 Gradle Kotlin DSL과 Java 21 빌드로 옮깁니다. 이 SPEC은 하위 SPEC들을 묶는 상위 SPEC이에요. 마이그레이션 후에도 Swing 데스크톱 앱은 그대로 유지합니다. 실제로는 쓰이지 않는 CORBA(VisiBroker) 계층은 Spring Boot REST API로, JCChart는 JFreeChart로 바꾸고, DB는 Oracle 19c만 지원하도록 정리합니다. 사용자는 이 프로젝트를 혼자 개발하는 개발자이고, 결과물은 같은 PC에서 Swing 클라이언트와 Spring Boot 서버를 함께 띄워 쓰는 데스크톱 앱입니다.

## Docs

빌드·실행 방법이 `make.bat`에서 `./gradlew` 명령으로 바뀝니다. README의 빌드 절은 C5(client-resources-run)에서 Gradle 기준으로 다시 씁니다. 이 상위 SPEC 자체가 바꾸는 사용자 문서는 없습니다.

## Non-goals

- 박싱 생성자 경고 251건, `finalize()`(ModifyPanel.java:544), raw type 같은 경고 정리
- JPMS 모듈화, 패키지·클래스 이름 정리("CORBA"가 들어간 이름 포함)
- UI 개편, 알고리즘 수정
- 예전 버전이 저장한 프로젝트 파일(Java 직렬화) 호환
- JCChart와 똑같은 화면 재현(원본 jar가 없어 비교할 수 없음)
- 서버 원격 배포, 인증, TLS(서버는 같은 PC의 127.0.0.1에서만 띄움)
- MS-SQL 지원(제거 대상)

## Requirements

- REQ-1: 각 하위 SPEC은 기존 동작을 바꾸는 커밋보다 그 동작을 고정하는 테스트 커밋을 먼저 쌓아야 한다(shall).
- REQ-2: 각 하위 SPEC은 `spec/<slug>-<yyyymmdd>` 브랜치 하나에서 작업하고 한 번에 머지해야 한다(shall).
- REQ-3: 커밋 메시지와 SPEC·보고서 문서는 한국어로 써야 한다(shall).
- REQ-4: 저장소에 추적되는 파일은 DB 로그인 ID나 비밀번호 값을 담지 않아야 한다(shall).

## Acceptance

- AC-1 (REQ-1): 하위 SPEC마다 테스트 커밋이 동작 변경 커밋보다 앞에 있다. 사람이 순서를 확인하고 각 하위 SPEC의 감사에서 점검한다 · verify: `git log --reverse --format='%h %s' main`
- AC-2 (REQ-2): 하위 SPEC 브랜치의 모든 커밋에 `Moai-Spec` 트레일러가 있다 · verify: `moai trailer-check main..HEAD`
- AC-3 (REQ-3): 하위 SPEC 커밋 메시지 제목이 한글을 포함한다 · verify: `git log --format=%s main | LC_ALL=C.UTF-8 grep -cvP '[\x{AC00}-\x{D7A3}]'`
- AC-4 (REQ-4): 기본 자격 증명 리터럴이 추적 파일에 없다 · verify: `git grep -n -a -E 'XnodeDBMetaDataSave\("(Mlog|Mps|Olog|Ops)", "[^"]+"' HEAD; test $? -eq 1`

## Scope

- write: `.moai/specs/SPEC-20261222-java21-gradle-migration/spec.md`
- read-only: `xmminer/**`, `xmfiles/**`, `make.bat`, `environment.properties`
- forbidden: `.claude/**`

## Plan

하위 SPEC 순서와 선행 관계입니다. 한 번에 하나씩 진행하고, 각 단계에서 알게 된 사실을 반영해 다음 하위 SPEC을 확정합니다.

1. C0 `legacy-baseline`: 기본 자격 증명 6곳을 가리고 레거시 트리를 기준선으로 커밋(선행 없음)
2. C1 `source-utf8`: CP949 `.java` 157개를 UTF-8로 변환(C0 뒤)
3. C2 `gradle-core-server`: Gradle 9.9.4 래퍼, `xm-core`·`xm-server` 모듈, 순환 의존과 CORBA 잔재 제거(C1 뒤)
4. C3 `server-characterization`: `xmfiles/*.csv`로 알고리즘 결과를 골든 파일·불변식으로 고정(C2 뒤)
5. C4 `client-build-jfreechart`: `xm-client` 모듈, JCChart → JFreeChart 1.5.6(C2 뒤)
6. C5 `client-resources-run`: 이미지·메타 리소스 클래스패스 이동, `run`/`installDist`, `make.bat` 삭제, README(C4 뒤)
7. C6 `oracle19c-only`: `ojdbc17`, MS-SQL 제거, 자격 증명 로그 출력 제거(C3, C4 뒤)
8. C7 `rest-foundation`: `xm-api` 모듈, Spring Boot 4.2 서버 골격, 세션 레지스트리, `HttpClient` 기반(C3, C4 뒤) — `SPEC-20261223-rest-foundation`: 순환은 C2에서 이미 풀림, Boot 4.2.1을 Gradle 플러그인 없이 BOM으로, 서버는 같은 JVM 안의 `127.0.0.1` 빈 포트, 실행마다 무작위 토큰(상위 D-4를 이 범위에서 보정, 루프백 바인딩은 유지)
9. C8~C11 REST 전환: 표·파일·그래프 / 데이터 노드 / C4.5·신경망 / 회귀·연관·순차 / DB 노드(C7 뒤, C11은 C6 뒤) — C8은 둘로 나눔: C8a `SPEC-20261223-rest-table-vnode`(앱 시작 때 내장 서버, 핸들·비동기 실행 프로토콜, 표·F표·V노드), C8b `SPEC-20261224-rest-file-xnode`(파일 X노드: 경로 검증, 조각 업로드, 비동기 추출); `XMBGraphElement`는 빈 스텁이라 옮기지 않고 C12에서 지울 후보. C9(데이터 노드)도 둘로 나눔: C9a `SPEC-20261224-rest-dnode-split`(분할·샘플링), C9b `SPEC-20261224-rest-dnode-query`(열 선택·계산·질의). C10(모델 노드)도 둘로 나눔: C10a `SPEC-20261224-rest-mnode-neural`(신경망), C10b(C4.5, 규칙 모드 반환값 레거시 수정 포함). C11은 넷으로 나눔: C11a `SPEC-20261224-rest-mnode-regression`(회귀), C11b `SPEC-20261225-rest-mnode-rules`(연관·순차), C11c `SPEC-20261225-db-server-sql`(DB SQL을 서버가 생성), C11d `SPEC-20261225-rest-db-node`(DB 노드 REST)
10. C12 `rest-cutover`: 클라이언트가 서버 모듈 없이 HTTP로만 통신(C5, C8~C11 뒤) — 둘로 나눔: C12a `SPEC-20261225-rest-cutover`(컴파일 의존 제거, 배포·실행 방식 유지, 배포 분리·`bootJar`는 하지 않음), C12b `SPEC-20261225-open-project-guard`(역직렬화 허용 목록과 열기 보호; 지금 판 저장본은 계속 열며, 12번의 "예전 파일 호환 불필요"는 1.3판에만 해당)
11. C13 `db-password-crypto`: 메타 파일 비밀번호를 AES-GCM으로 암호화(C6 뒤) — `SPEC-20261225-db-password-crypto`; D-5의 키 위치는 사용자 답(2026-12-25)으로 `~/.xmminer-secret/secret.key`로 바뀜
12. 후속(기준선 커밋의 보안 리뷰에서 나옴): `xmminer/xmclient/XMMinerFrame.java`가 프로젝트 그래프를 검증 없이 `ObjectInputStream.readObject`로 읽습니다. 허용 클래스만 받는 `ObjectInputFilter`를 C4 또는 C12의 요구사항으로 넣습니다(예전 파일 호환이 필요 없으므로 형식 교체도 가능).
13. 후속(C2 이동 뒤 보안 리뷰에서 나온 레거시 결함): `CXMORASQL.java`의 SQL 문자열 연결(테이블·제약 이름)은 C6에서 값은 `PreparedStatement` 바인딩, 식별자는 메타데이터 목록 대조로 바꿉니다. `CXMMSSQL.java`는 C6에서 삭제합니다. `CXMDataDBModule.java`가 추출 값·SQL을 표준 출력에 찍는 것은 C6에서 정리합니다. `CXMDataDBModule`·`XMBXNodeFile`이 프로젝트 이름으로 경로를 만드는 것은 C8·C11 REST 전환 때 이름 검증과 경로 포함 검사를 요구사항으로 넣습니다. `gradlew.bat` 줄바꿈(`.gitattributes`의 `*.bat text eol=crlf`)과 client `XMGraphElement` 상수를 `XMGEStatus`로 통일하는 일은 C4에서 합니다.
14. 후속(C3 특성화에서 나옴): C4.5 규칙이 100개를 넘으면 NPE(`XMCRules.java:327-357`), 연관 규칙 `AssoRule.java:47`의 `\` 경로(호출되지 않는 `write_rules_file`, `AssoRule.java:259-264`에서만 쓰는 미사용 코드라 지금은 영향 없음), DB X노드 미검증(C6·C11에서 목 또는 실제 DB로 확인).
15. 후속(C4에서 나옴): 역직렬화 허용 목록은 C12에서(노드가 transient 없는 Swing 필드 `m_dialog` 등을 직렬화함; 다른 역직렬화 지점 6곳: 클라이언트 XMXNodeFile.java:114, HeaderSetPanel.java:770, ModifyPanel.java:526,535, 서버 XMBXNodeFile.java:349, CXMColumnInfoManager.java:33), C5에서 확인할 것(`..`를 쓰는 getResource가 jar에서 동작하는지, cwd 상대 이미지 경로, 없는 파일 `angel1.gif`, `minerdir` 경로, JFreeChart LGPL 고지), 열기 실패 때 `m_graph.m_file` NPE(XMMinerFrame.java:1257-1267).
16. 후속(C4 감사에서 나옴): `XMChartFactory`의 STACKING_BAR는 한 계열 안에서 X가 같은 점을 마지막 값으로 덮어씁니다(표시만 다름). 한 차트의 Y 계열 이름이 겹치면 `XYSeriesCollection.addSeries`가 예외를 던져 차트 없이 대화상자가 뜰 수 있습니다(실제 데이터에서는 미확인). 실제 `XMChartDataModel`·`XMFChartDataModel`을 거치는 경계 테스트가 없습니다. C5에서 앱을 실행해 차트를 볼 때 함께 확인합니다.
17. 후속(C5에서 나옴): `XMMinerLoadTest.java:15` 낡은 주석, 상대 `-PminerDir`가 xm-client 폴더 기준으로 풀림, `.moai/project.yaml`의 build_command(`make.bat`)를 `/moai project`로 갱신.
18. 후속(C5 재감사·화면 확인에서 나옴): C5b(UI 영문화·다국어 데이터 인코딩)를 C6 앞에 둔다 — 노드 대화상자가 뜨지 않거나('Data was not prepared', 'Data Node' 메시지, 연관·순차·신경망·샘플링·열 선택·질의) C4.5 레이아웃이 깨지는 원인 확인과 차트 9종 화면 확인 포함; WSLg에서 모든 창이 왼쪽 위에 뜸(Windows에서 확인); `FileSelectPanel.java:576`(`:392`,`:466`에서 부름)의 `getLeadSelectionPath()`와 `:513-514`의 null 확인 없음; `XMMinerFrame.java:1279` 쓰기 실패 때 `FileOutputStream`을 닫지 않고 `:1281` `SetModified(false)`가 쓰기 전에 실행됨; `XMAppHome`이 POSIX 폴더 이름의 `\`를 `/`로 바꿈, `CREATE_NEW`를 고정하는 테스트 없음. `ModifyPanel.java:23-24`도 `xmxnodefile.tmp`·`xmxnodefile2.tmp`를 작업 디렉터리에 씀(C5 2차 화면 확인 뒤 `xm-client/`에 남음; C5b에서 앱 홈 아래로 옮김). `HeaderSetPanel.java:84`의 `xnodefilehsp.tmp`도 같음. 2026-12-23 결정: C5b(`SPEC-20261223-client-ui-english-dialogs`)는 기본 영문 UI·노드 대화상자·위 후속 작업을, C5c는 다국어 데이터 인코딩(`CXMDataFileReader.java:69-89` 바이트 인덱스 `substring`, CP949 입력, 미리보기 `PointAccessFileReader.java:42,58`, `writeBytes` 사이트)을 맡고, 하드코딩 한글 영문화는 보류(한글 깨짐은 시스템 폰트로 해결). C5b 머지(2026-12-23, `39f8874`) 뒤 남은 일: C5c에 파일 X노드 설정 화면 예외 3개(`HeaderSelectPanel.java:488`, `ModifyPanel.java:468`, `CXMDataFileReader.java:53`) 추가; 영문화 보류 대상에 대화상자 내부 한글 레이블, 하위 창 제목(`XMDialogDNodeDataQuery.java:739` 필터링값 보기, 신경망·연관·순차·C4.5의 `MessageBox` 에러메시지, 한국어 모드의 V노드 하위 창 제목), 샘플링·분할 실행의 연결 외 한글 안내 포함; 분할의 두 번째 출력만 빠진 경우를 고정하는 테스트 없음. C5c(`SPEC-20261223-file-data-encoding`) 보정: 미리보기 결함은 `PointAccessFileReader.java:79`와 클라이언트 사본 `xmscrutil/PointAccessFileReader.java:41,49,65`에도 있음; `CXMDataFileReader.java:53`의 `-1`은 줄 수가 아니라 구분자를 고르기 전의 열 수(`XMXNodeFile.java:40`); 파일·데이터 경로에는 `writeBytes`가 없고, 데이터를 쓰는 사이트는 모델 노드의 호출되지 않는 메서드에만 있음(C5c AC-3으로 실행 확인). C5c 머지(2026-12-23, `5995435`) 뒤 남은 일: 여러 글자 구분자에서 헤더·샘플 표(문자 단위)와 추출(`ExtractRunner.java:148,170`, 바이트 단위·겹침 허용) 결과를 맞추기; cidx 줄당 16383바이트 한도는 UTF-8 한글에서 레거시보다 빨리 닿음; `ExtractRunner`의 `typeCheck`·열거형 `new String(buffer,…)`(`:340,418,425,480`)은 기본 문자 집합에 기댐. C6(`SPEC-20261223-oracle19c-only`) 머지(2026-12-23, `e1a496a`) 뒤 남은 일: 클라이언트가 만든 SQL 조각을 서버가 그대로 실행(`XMBXNodeDB.java:90-92`, `CXMDataDBModule` `getExeSql` 경로)과 인자를 무시하는 `ColumnOnlyOnesqlQuery`(`XMBXNodeDB.java:130`)는 C11에서 서버가 SQL을 만들게 바꿈; `ora_sqlVerifyCheck`의 공백 없는 `where` 연결; runner 실패 때 부분 파일과 닫히지 않는 스트림(`CXMDBExtractRunner.java:33-37,94-98`); 0행 추출 성공·`safeMessage` 일반 예외 분기·`dbDisConnect` 메시지를 고정하는 테스트 없음; 호출되지 않는 `CXMDBInfoManager`·`CXMDataDBManager`는 컴파일될 만큼만 고침(실행하면 실패하는 SQL 포함); 클라이언트 `XMXNodeDB.java:191,256` 진행 창과 `m_RunCheck` 대입의 경합 가설; 소문자·공백이 든 따옴표 식별자의 테이블·열은 이제 거절됨; 실제 Oracle 19c(사전 뷰 SQL, `ROWNUM` 페이징, DATE·LONG·LOB, 오류 코드·SQLState)는 확인하지 못함. C7(`SPEC-20261223-rest-foundation`) 머지(2026-12-23) 뒤 남은 일: C8에서 `XMMiner.main`에 `XmServer.start`를 연결(D-7); JVM 로깅 옵션으로만 생기는 남은 출력(첫 요청 때 만들어지는 leaf 로거 `Http11InputBuffer`에 직접 붙인 핸들러는 토큰, 루트 `.level=ALL`과 핸들러 둘 이상이면 `AuthenticatorBase`가 요청 경로)—`org.apache.catalina.authenticator`를 끌 대상에 넣거나 JULI `Log` 교체를 검토; 테스트 공백: stop에서 로거 복원이 `context.close()` 뒤라는 순서, 시작 실패 때 시스템 속성(`LoggingSystem`·headless·catalina.*) 복원, `logging.level.org.apache.catalina.core.ContainerBase=OFF` 줄; 서버가 떠 있는 동안 JUL 루트에 SLF4J 브리지가 붙음; `ContainerBase` 전체를 꺼서 컨테이너 진단 로그가 없음; 배포본 `lib/` jar 5개 → 45개(C12에서 클라이언트·서버 배포 분리). C8a(`SPEC-20261223-rest-table-vnode`) 남은 일: `XMBGraphElement`(빈 스텁)를 C12에서 지울 후보(D-3); 화면 확인 후속 — V노드 통계 취소를 큰 파일(`adult.csv`)로 확인, C4.5 "Show Tree" 확인, Data 노드가 아닌 노드의 이름 바꾸기가 안 됨(C8a 전부터 있던 코드로 보임, 변경 전 판과 비교 필요), 연관 규칙 기본 최소 지지(20건)가 작은 샘플에서 규칙 0개; 감사 비차단 — `XmRemote.startThen`의 `shutdown()` 예외 때 실패 경로가 빠짐, 다른 실행이 잠금을 잡은 동안 BUSY가 EDT 예외로만 나오고 닫기 실패 핸들이 샘(`RemoteHandle.java:35-40`), `run-status` 30초 타임아웃을 서버 정지로 봄(`RemoteRun.java:59-64`), 살아남은 변이 6개(공정성, 인터럽트 복원, Error 분기, stop 예외 때 클라이언트 닫기, UNAVAILABLE 외 오류 재던짐 2곳), 시계에 기대는 테스트(`RunEndpointTest.java:412-431`), 핸들 정리 없음(1024 한도), 작업 스레드 상한 없음, 이름 검사와 파일 접근 사이 TOCTOU, `XMCORBATable.java:30` println, 서버가 떠 있는 동안 Tomcat INFO 로그. Linux 오른쪽 클릭 메뉴 수정(`SPEC-20261224-linux-popup-menu`) 남은 일: 오른쪽 클릭이 노드 추가·연결 도구를 SELECT로 되돌림(동작 변화), 오른쪽 버튼 누르기·끌기·더블클릭이 왼쪽과 같이 동작(레거시와 같음), 화살표 메뉴 선택·오른쪽 놓기 뒤 왼쪽 동작 생략·팝업 트리거 단독 판정을 고정하는 테스트 없음, `GraphPanelPopupTest`의 `Unsafe.allocateInstance` 의존. 화면 확인에서 나온 레거시 UI 결함(진행 창이 잘려 Stop 버튼이 안 보임, C4.5 Show Tree 창이 뜨지 않음, 연관 규칙은 TID를 정수로 추출해야 규칙이 나옴)은 C8b 앞의 별도 UI SPEC에서 다룸. 레거시 UI SPEC 남은 일(SPEC-20261224-legacy-progress-tree-ui): 진행 창 목록이 테스트에 11개로 하드코딩돼 새 진행 창은 따로 넣어야 함; Show Tree 테스트 줄이 골든과 다른 경로로 조립됨; `ForViewTree` 예외 메시지에 절대 경로(콘솔만); `XMDialogFit` 너비 `<=` 변이 살아남음·화면 클램프가 작업 표시줄과 창 위치를 빼지 않음; 연관 규칙은 행 모드(`DB_TYPE 1`)에서 행마다 트랜잭션이라 규칙 0개가 레거시 동작 — 열 모드(TID 열)로 써야 함(사용 안내). `XMDialogFit.install()`이 `shouldFit`을 쓰는지는 테스트로 고정되지 않음(소스 문자열 검사만). 모델 노드 결함 SPEC 남은 일(SPEC-20261224-model-node-defects): 파일 노드 임시 메타 행 수가 머리 줄을 셈(`XMBXNodeFile.java:154`) — 결과 쪽에서 막았지만 연관·순차 대화상자도 확인할 후속 SPEC; `CXMDataQuerier`가 `.nidx` 길이와 행 수 불일치를 알리지 않음; 신경망 중지 뒤에도 테스트 단계가 끝까지 돌고 Run이 0을 돌려줌; 실행 시작 직후 `m_bAlive`가 켜지기 전 X·진행 스레드 경쟁(`XMBMNodeNeuralNetwork.java:146`); 노드 수천 개면 OOM(Error라 catch 안 됨); C4.5 클라이언트 Run도 서버 실패를 무시; 연결부(`Run` 리스너, C4.5 콤보 위치) 자동 테스트 없음; 기능 후보 — 신경망 결과 보기 메뉴와 `Estimate_Value` 열. 사용 안내: 신경망 결과의 출력 열(`class`)은 추정값이고 실제 값은 입력 Data 노드에 있음, 학습 과정은 진행 창 오차 목록과 `data/<네트워크>_nn.wqt`; `fnlwgt`처럼 값이 거의 다른 열은 INTEGER로 추출하거나 gain ratio 사용; `nn_data_adult.csv`에는 머리 줄이 없음. C8b 남은 일(SPEC-20261224-rest-file-xnode): 첫 실행 때 앱 홈 `xmfiles`에 샘플 CSV가 복사되지 않아 DIR0 트리가 빔(`XMAppHome`), 다른 노드 실행 중 Edit·Run의 `BUSY`가 예외로 올라오고 업로드 거절은 `FileUploader`가 삼켜 사용자에게 안 보임(감사 N11, 레거시와 같음), `HeaderSelectPanelTest`가 실제 종료 경로(`XmRemote.startThen`→`System::exit`)를 씀(N5), rows·미리보기·추출의 레거시 줄 읽기에는 줄 길이 상한이 없음(Low), parse는 원본을 최대 4번 읽고 핸들 검사 전에 미리 셈(NB-7), 레거시 `stop()`은 keeper가 null이면 NPE. C9a(SPEC-20261224-rest-dnode-split) 남은 일: 다시 연 프로젝트의 Sampling Run은 `close()`가 500이 되어 `RUN_ERROR`(레거시는 NPE), 분할 Edit의 중복 `setFileStatus`, 대화상자 저장 실패를 알림 없이 삼킴(감사 D1, OK 버튼 경로는 미확인), `ThreadProgress` 루프·잠금 안 두 번째 `runReady` 검사에 자동 테스트 없음, 복원 추출 수 `Integer.MAX_VALUE`는 REST 직접 호출에서 끝나지 않음, 진행 창을 X로 닫고 바로 다시 Run하면 이전 실행 결과를 읽을 수 있는 좁은 경로(N7), 비복원 군집 난수 재귀의 깊이. 동작 안내: 순차 분할의 겹치는 구간은 합이 전체를 넘으면 거절, 체계적 추출 행 수는 설정보다 많을 수 있음(레거시), 무작위 분할의 검증은 학습에 쓰지 않은 나머지 전부(레거시). C9b(SPEC-20261224-rest-dnode-query) 남은 일: C9a 분할·샘플링 대화상자가 재편집 때 `setFileStatus` 거절 뒤 Cancel·X로 이전 상태를 저장함(샘플링 방식이 랜덤으로 덮일 수 있음 — `card/dnode-split-reedit-20261224`에서 고침. 같이 Cancel이 화면의 탭 번호를 저장하던 기존 결함도 고침. 남은 것: 새 샘플링 노드의 Cancel은 샘플 수 0으로 저장을 시도함), 실패한 질의 실행 뒤 "아니오"로 다시 하면 실패한 실행의 색인을 저장, 설정 거절이 화면에 알려지지 않음, 열 이름에 `]`·탭·중복이 있는 데이터는 열 선택·계산에서 거절, 최빈값을 끈 문자열 열이 `null`로 보일 수 있음, 조건 입력 횟수가 열 수를 넘으면 400(레거시는 NPE), 열 10000 경계 테스트 없음. C10a(SPEC-20261224-rest-mnode-neural) 남은 일: 은닉 노드 수 칸에 탭이 든 값을 붙여넣으면 저장이 거절되며 `_par` 메타가 일부 덮어써짐, 끝에 공백이 붙은 은닉 노드 수는 저장되고 Run이 실패, 저장 도중 서버 실패도 일부만 저장됨, 네트워크 이름의 `/`·`\`·`:`는 저장 거절과 함께 창이 닫혀 입력이 사라짐, 반복 횟수 overflow 검사는 `_par`에 적힌 행 수를 씀(메타 조작 때 우회), `set-profile`은 프로젝트의 arc 메타 내용을 검사하지 않음, `NeuralProBar`의 Stop은 요청 실패를 잡지 않음, 노드 실행 실패 팝업이 뜨지 않음(`XMNode.Run2Here`가 반환값을 버림, 기존 결함). C10b(SPEC-20261224-rest-mnode-c45) 남은 일: 출력·입력 노드의 표시 이름이 같으면 두 번째를 골라도 첫 arc가 저장됨(V노드 기본 이름이 모두 `Data`, 기존 결함), 모든 열을 쓰는 규칙 방식은 adult 샘플에서 `XMCRules` NPE로 실패(기존), "Run alone" 메인 메뉴가 ERROR를 무시(기존), 정수 칸의 공백은 안내 없는 예외, `MINOBS=0`은 저장되고 실행만 실패, Show Rule·Result의 표 초기화 실패는 안내 없음, 열 이름에 제어 문자가 있으면 속성 저장 거절, C4.5 Stop은 효과 없음, 팝업 항목 테스트는 상태 18만 고정. 신경망 저장은 네트워크 이름 `.`·`..`에서 `._par` 메타가 일부 남음. C11a(SPEC-20261224-rest-mnode-regression) 남은 일: Run 메뉴의 "Run alone"은 실패해도 노드가 성공 색으로 남음(기존, 다른 노드도 같음), 아주 일찍 누른 Stop은 서버에서 사라져 결과 파일이 써짐, 끝난 실행의 남은 창에서 "취소"는 성공을 실행 안 함으로 바꿈, 설정을 바꿔도 출력 V노드에 지난 데이터가 남음(기존), 입력 0행은 스키마 거절, 계산 열을 Y로 원본 열을 X로 고르면 열이 뒤바뀔 수 있음(기존 질의기, 미확인), 회귀 테스트 일부가 `FLOAT` 대신 `REAL`을 넘겨 STRING 열로 돎. C11b(SPEC-20261225-rest-mnode-rules) 남은 일: **우선** 새로 추출한 데이터의 순차 첫 실행이 틀린 거래 표와 규칙을 성공으로 냄(입력 메타의 `sorted` 표시에 따라 결과가 달라짐, `CXMColumnSort`·`CXMDataQuerier`·`CXMGetSequenceTransaction`, 기존 결함), 순차 후보가 품목 번호 증가 순만 결합(`LSitemset.join`, 기존), 큰 순차 입력은 매우 느리고 Stop이 계산을 못 멈춤, 연관 창에서 행을 고르지 않고 `→`를 누르면 반응 없는 예외(기존), 서버에 닿기 전 실패하면 지난 규칙이 남음, 순차 오류 안내가 모든 실패에 "최소 지지도를 높여 보라"를 붙임, 실행 뒤 Cancel의 Show Rule 유지 테스트 없음. C11c(SPEC-20261225-db-server-sql) 남은 일: 생성 SQL·`cancel`·FK 사전 질의는 실제 Oracle 19c에서 미확인, 접속 성공 뒤 화면 미확인, 추출 파일 변환 중 Cancel은 반응이 없고 창을 닫으면 화면이 멈춤, 접속(`dbConnect`) 중에는 Cancel 불가, 데이터 뷰·열 목록 조회 실패 때 옛 내용이 남음, 화면 표시용 `getFKTable`은 FK의 상대 소유자를 확인하지 않음(기존), 메타 둘째 쓰기의 I/O 실패는 알 수 없음, 미리보기 "다음" 실패 때 페이지 위치가 앞으로 간 채 남음, 첫 행을 기다리기 직전의 Cancel은 첫 행까지 조회가 돎. C11d(SPEC-20261225-rest-db-node) 남은 일: 상태 폴링이 끊기면 화면은 실패인데 서버 실행은 끝까지 가 arc를 쓸 수 있음(그 뒤 실행 스레드가 살아 있는 동안 다음 Run은 안내 없이 "실행 안 함"), 핸들 DELETE를 부르지 않아 일부 실패 경로의 접속이 다음 Edit·Run까지 남음, 로그인 저장 실패·`BUSY`도 "Check the URL…"로 보임, 설정 저장 확인만 실패하면 arc 메타는 새 값, `xnodedb.meta`를 가리키는 링크 거절의 테스트 없음(하드 링크는 거절 안 함), `xm-core` 메타 읽기·쓰기가 I/O 오류의 파일 경로를 표준 출력에 씀. C12a(SPEC-20261225-rest-cutover) 남은 일: **C12b**(프로젝트 파일 역직렬화에 허용 목록이 없어 출처 모를 `.xmf`를 열면 위험), `null`이 든 프로젝트 파일은 안내 없이 NPE, 열기 핸들러 분기와 오류 대화상자의 자동 테스트 없음, 시작 직후 File > Save가 NPE(기존), File > New의 새 이름에 `.xmf`가 안 붙음(기존). C12b(SPEC-20261225-open-project-guard) 남은 일: 샘플링 밖 7개 노드의 진행 창은 실제 Run 뒤 저장본으로 미확인(거절되면 콘솔의 `Refused class:`를 목록에 추가), 중첩 `HashSet` 파일이 앱을 멈출 수 있음(옛 화면 클래스 허용의 남는 위험, 목록을 지우면 사라짐), `OutOfMemoryError`·임시 파일의 Error 분기 테스트 없음, 진행 창 픽스처의 생성 도구가 저장소에 없음. SPEC-20261225-file-node-row-count로 파일 노드 임시 행 수와 Column Select 색인 처리 완료. 남은 일: `Run to here`·`Run` 메뉴는 대상 노드가 실패해도 "Running error"를 띄우지 않음(`XMNode.Run2Here`가 `Run2Here1` 결과를 버림, 기존), Data Query 출력의 메타가 상류 재실행 뒤 낡음, 설명 줄이 있는 파일의 열 수 계산, 완전히 빈 원본 NPE, 빈 ENUMERATION 열만 있으면 추출이 AIOOBE. SPEC-20261225-sequence-time-order로 순차 규칙의 시각 정렬·누락 결함 처리 완료. 남은 일: 반복이 많은 데이터는 길이 한도 실패까지 오래 걸리고 Stop이 계산을 못 멈춤, 시간 필드가 계산 열이면 품목과 뒤바뀔 것으로 보임(`CXMTableQuerier.getStringArrayInColArray`, 코드로만 확인), `CXMNewDataQuerier`의 죽은 `.sidx` 분기와 계산 열 하나 읽기의 NFE(기존). SPEC-20261226-visible-defects로 실행 실패 안내, Run alone 상태, 추출 중지, 저장 실패, `.xmf` 이름, 화살표 버튼, `Run2Here`의 오류 버림 처리 완료. 남은 일: 프로젝트 없이 Save As의 NPE, 추출 중지·닫기 뒤 서버 추출이 남아 바로 재실행하면 예외 가능, 파일 노드 설정 뒤 아래 노드 Properties를 열지 않고 Run하면 `Crtical change found`로 막힘(원본부터의 동작, 안내가 방법을 말하지 않음), 메뉴 Run alone 실패가 수정 표시를 남기지 않음, 프로젝트 파일이 원자적 쓰기가 아님, 계산·질의·샘플링 실행 실패가 조용함. C13(SPEC-20261225-db-password-crypto) 남은 일: 실제 Oracle 19c 접속 미확인, `xmminer.keyfile`로 지정한 키의 상위 폴더까지 0700으로 좁힘(기본 위치일 때만 좁히도록), 권한 좁히기 실패 때 경고 없이 진행, 크기가 틀린 키는 직접 지워야 함, `key-*.tmp`가 남을 수 있음, URL·ID까지 잘린 줄은 New로 다시 설정해야 함, `^`가 든 옛 평문 비밀번호는 변환되지 않음, Gradle 밖(IDE) 클라이언트 테스트는 실제 홈에 키를 만듦, 메타 파일 권한 0600.

공통 전제: JDK는 PATH에 없으므로 Gradle 명령은 저장소 루트에서 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon …`으로 실행합니다.

## Risks

- 테스트가 하나도 없는 7만 6천 줄 코드라서, 특성화 테스트(C3)가 놓친 동작은 바뀌어도 알아채지 못할 수 있어요.
- Gradle 9.9.4, Spring Boot 4.2.x, ojdbc17, JFreeChart를 받으려면 네트워크가 필요합니다.
- 실제 Oracle 19c가 없습니다. 19c 지원은 드라이버 교체와 SQL 점검까지만 하고, 실제 DB에서는 확인하지 못한 것으로 남습니다.
- CORBA가 실제로 쓰이지 않아서, REST 전환은 같은 프로세스 안의 호출을 HTTP 호출로 새로 나누는 작업입니다. 레거시 객체는 스레드 안전성이 없습니다.

## Interview

- Q1: 대상 빌드와 런타임은? → A: Gradle + Java 21
- Q2: VisiBroker는? → A: Spring Boot REST API로 바꾼다
- Q3: Oracle은? → A: 19c 지원으로 수정
- Q4: UI는? → A: Swing 데스크톱 앱 유지
- Q5: 차트 라이브러리는? → A: JCChart를 JFreeChart로 바꾼다
- Q6: 기준선 커밋과 하드코딩된 비밀번호는? → A: 비밀번호만 가리고 커밋한다
- Q7: MS-SQL(jTDS) 지원은? → A: 제거한다
- Q8: 소스 인코딩은? → A: UTF-8로 변환한다
- Q9: DBLogin_Dialog.java 96·105행의 기본 로그인·비밀번호도 가릴까? → A: 둘 다 가린다
- Q10: 예전 프로젝트 파일(직렬화) 호환이 필요한가? → A: 필요 없다
- Q11: 서버 실행 위치는? → A: 같은 PC
- Q12: 메타 파일의 평문 비밀번호는? → A: 간단한 암호화 모듈을 만들어서 처리한다
- Q13: make.bat은? → A: 삭제한다
- Q14: 실제 Oracle 19c로 확인할 수 있나? → A: 실제 DB 없음
- Q15: 순차 규칙 경로 결함(Linux에서 2단계부터 파일을 못 찾음)을 고칠까? → A: 순차규칙 결함은 수정해. (SPEC-20261222-server-characterization에서 수정)

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 하위 SPEC 15개로 나누고 위 Plan 순서로 하나씩 진행한다 | 리더 결정: 12개 이하 요구사항 규칙, 단계별 감사 | Plan을 고쳐 순서를 바꾼다 |
| D-2 | 모듈은 `xm-core`(xmlib) ← `xm-server` ← `xm-client`, REST 계약은 `xm-api`에 둔다 | 리더 결정: import 분석상 순환은 상수 3개와 인터페이스 1개만 옮기면 풀린다 | 모듈 경로를 바꾸는 하위 SPEC을 새로 쓴다 |
| D-3 | REST 스타터는 `spring-boot-starter-webmvc`(Spring Boot 4.2.x)를 쓴다 | 리더 결정: Boot 4에서 `spring-boot-starter-web`은 webmvc로 대체되었다(공식 문서) | 카탈로그의 스타터 한 줄을 바꾼다 |
| D-4 | 서버는 기본으로 `127.0.0.1`에만 바인딩하고 인증·TLS는 넣지 않는다 | 사용자 답 Q11 | `server.address`를 바꾸고 인증 SPEC을 추가한다 |
| D-5 | 메타 비밀번호는 JDK AES-GCM으로 암호화하고, 키는 `~/.xmminer/secret.key`(소유자 전용 권한)에 처음 실행할 때 만든다. 이 방식이 막는 것은 프로젝트 파일만 유출되는 경우이고, 같은 PC의 키 파일까지 가져가면 막지 못한다 | 사용자 답 Q12, 리더 설계 | C13 SPEC에서 키 위치나 방식을 바꾼다 |
| D-6 | Oracle 드라이버는 `com.oracle.database.jdbc:ojdbc17:23.26.4.0.0`을 쓴다. 19c 지원은 실제 DB 없이 확인하지 못한 것으로 기록한다 | 사용자 답 Q14, 조사 결과(JDK 21 호환은 확인, 19c 서버 지원 문서는 403으로 읽지 못함) | 카탈로그에서 ojdbc11로 바꾼다 |
| D-7 | 무작위성이 있는 노드(신경망, 샘플링, 분할)는 골든 대신 불변식으로 테스트한다 | 리더 결정 | 시드 주입 SPEC을 추가한다 |

## Result

2026-12-26 확인. 하위 SPEC은 모두 `completed`입니다.

- AC-1: withdrawn — 사용자 지시로 예외 처리. `SPEC-20261225-sequence-time-order`는 테스트와 수정을 커밋 하나(`aa01002`)에 담았습니다. 수정 전 실패는 감사에서 재현했습니다(25건 중 10건). 사용자 지시(2026-12-26): "AC-1 의 1건도 예외처리하고 상위 SPEC 닫고 푸시하고 마무리하자."
- AC-2: met. 하위 SPEC 브랜치의 커밋은 모두 `Moai-Spec` 트레일러가 있습니다. 트레일러 없는 커밋은 SPEC 밖 작업(버전, README, 대화상자 수정, 프로필 갱신)입니다.
- AC-3: withdrawn — 사용자 지시로 예외 처리. `docs(spec): close …` 커밋의 제목에 한글이 없습니다. 사용자 지시(2026-12-26): "커밋제목에 한글포함 인수조건은 무시해도 됨. 예외로 처리해."
- AC-4: met.
