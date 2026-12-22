---
id: SPEC-20261222-client-build-jfreechart
title: "xm-client 모듈과 JCChart → JFreeChart 1.5.6 교체"
status: completed
revision: 1
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "승인 (Recommended)", digest: "sha256:0e390eb3ef67f9c689312eeeade5ce1dbf4a616217d3a8c1bbdade1c31231fa2"}
parent: SPEC-20261222-java21-gradle-migration
---

# xm-client 모듈과 JCChart → JFreeChart 1.5.6 교체

## Intent

Swing 클라이언트 `xmminer/xmclient`의 `.java` 119개를 Gradle 모듈 `xm-client`로 옮겨 Java 21로 컴파일합니다. 컴파일을 막는 `enum` 식별자, CORBA 잔재(`org.omg`), 타입 없는 패키지의 와일드카드 import를 정리하고, 차트 라이브러리 JCChart(`jclass.chart`)를 JFreeChart 1.5.6으로 바꿉니다. 클라이언트는 지금처럼 같은 프로세스 안에서 서버 클래스를 직접 부릅니다. 함께 빌드 후속 작업 세 가지를 합니다: `.bat` 줄바꿈 규칙(`.gitattributes`), Gradle 9.9.4 래퍼 jar 재생성, 클라이언트 상태 상수를 `XMGEStatus`의 별칭으로 바꾸기.

## Docs

`JAVA_HOME=<JDK 21> ./gradlew :xm-client:build`로 클라이언트를 빌드합니다. 이 단계가 끝나도 앱은 아직 실행되지 않습니다. 이미지 리소스가 클래스패스 밖에 있어서 `XMMinerFrame` 생성 때 `new ImageIcon(null)`에서 NPE가 납니다. 리소스 이동과 실행 방법, README는 C5에서 다룹니다.

## Non-goals

- 리소스 이동, `run`/`installDist`, `make.bat` 삭제(C5)
- 역직렬화 허용 목록(`ObjectInputFilter`). 노드가 Swing 대화상자를 transient 없이 필드로 들고 있어서, 엄격한 허용 목록은 이 앱이 저장한 프로젝트 파일도 거부합니다. 저장 형식을 손보는 C12에서 다룹니다.
- 경고 정리(deprecation·removal 경고 165건), 서버 코드 변경
- JCChart 화면과 똑같은 모양 재현. JCChart jar와 문서가 없어서 원본과 비교할 수 없습니다.

## Requirements

- REQ-1: 빌드는 `xm-server`, `xm-core`, `org.jfree:jfreechart:1.5.6`에 의존하는 `xm-client` 모듈을 정의해야 한다(shall).
- REQ-2: `xm-client`는 `xmminer/xmclient`의 `.java` 119개를 패키지 선언과 클래스 이름을 바꾸지 않고 `xm-client/src/main/java`에 담아야 한다(shall).
- REQ-3: `xm-client`는 `org.omg`와 `jclass` 타입을 참조하지 않아야 한다(shall).
- REQ-4: When 작업자가 `./gradlew :xm-client:build`를 실행하면, 빌드는 `xm-client`를 Java 21로 컴파일하고 JUnit Platform 테스트를 실행해야 한다(shall) · failure: none — 컴파일이나 테스트가 실패하면 Gradle이 0이 아닌 코드로 끝나는 것이 기본 동작이라 따로 만들 경로가 없다.
- REQ-5: 차트 생성기 `XMChartFactory`는 9가지 차트 종류를 각각 D-2의 대응표에 있는 JFreeChart plot·렌더러·데이터셋으로 만들어야 한다(shall).
- REQ-6: When 차트 대화상자가 열리면, `XMDialogChart`는 머리글, 바닥글, 축 제목, 격자, 오른쪽 범례를 반영한 차트를 `ChartPanel`에 보여야 한다(shall).
- REQ-7 (REQ-6): IF 값이 숫자로 읽히지 않거나 차트 종류에 필요한 계열 수가 모자라면, THEN 차트 생성기는 그 점이나 묶음을 건너뛰고 예외 없이 차트를 만들어야 한다(shall).
- REQ-8: 클라이언트의 `XMGraphElement.XMGESTAT_RUN_NORUN/SUCCESS/ERROR`는 `XMGEStatus`의 같은 상수를 값으로 가져야 한다(shall).
- REQ-9: 저장소는 `.bat` 파일을 CRLF로 체크아웃하는 `.gitattributes` 규칙을 담아야 한다(shall).
- REQ-10: `gradle/wrapper/gradle-wrapper.jar`는 Gradle 9.9.4의 래퍼 jar(sha256 `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`)여야 하고, 배포본 체크섬 `distributionSha256Sum`은 그대로여야 한다(shall).

## Acceptance

모든 Gradle 명령은 저장소 루트에서 `JAVA_HOME=$HOME/.sdkman/candidates/java/current`를 붙여 실행합니다. `<base>`는 `c094b2a0f2cc06f04014beeef563b7f6eeac29b5`, `<이동커밋>`은 `git mv`만 담은 커밋입니다.

- AC-1 (REQ-1): 프로젝트 의존 2개와 JFreeChart가 있다 · verify: `./gradlew -q --no-daemon :xm-client:dependencies --configuration compileClasspath | grep -cE "project ':xm-(server|core)'"` → `2` 이상, 같은 출력의 `grep -c 'org.jfree:jfreechart:1.5.6'` → `1` 이상
- AC-2 (REQ-2): 119개가 R100으로 옮겨졌고, 리소스는 남아 있고, `package` 줄이 그대로다 · verify: `git diff -M --name-status --diff-filter=R <base>..<이동커밋> -- xmminer/xmclient xm-client | grep -c '^R100'` → `119`, `git ls-files xmminer/xmclient | grep -c '\.java$'` → `0`, `git ls-files xmminer/xmclient | grep -vc '\.java$'` → `117`, `git diff -M --diff-filter=RM <base>..HEAD -- xmminer xm-client | grep -cE '^[-+]package '` → `0`
- AC-3 (REQ-3): 소스와 바이트코드에 `org.omg`와 `jclass`가 없다 · verify: `/usr/bin/grep -rlaE 'org\.omg|\bjclass\.' xm-client/src | wc -l` → `0`, 그리고 `./gradlew --no-daemon :xm-client:test --tests '*NoLegacyChartReferenceTest'`
- AC-4 (REQ-4): 빌드가 성공하고 클래스 파일이 Java 21(major 65)이며 메인 클래스를 읽을 수 있다 · verify: `./gradlew --no-daemon :xm-client:build`가 exit 0, `javap -v -cp xm-client/build/classes/java/main xmminer.xmclient.XMMiner | grep -c 'major version: 65'` → `1`, 그리고 `--tests '*XMMinerLoadTest'`
- AC-5 (REQ-5): 9가지 종류의 plot·렌더러·데이터셋이 대응표와 맞고 헤드리스로 이미지가 그려진다 · verify: `./gradlew --no-daemon :xm-client:test --tests '*XMChartFactoryTest'`
- AC-6 (REQ-6): 대화상자가 `ChartPanel`을 쓰고 제목·바닥글·격자·범례가 반영된다 · verify: `XMChartFactoryTest`의 제목·바닥글·격자·범례 검사가 통과하고, `/usr/bin/grep -c 'new ChartPanel(' xm-client/src/main/java/xmminer/xmclient/xmlib/XMDialogChart.java` → `1` 이상
- AC-7 (REQ-7): 숫자가 아닌 값과 계열 부족에서 예외가 없다 · verify: `./gradlew --no-daemon :xm-client:test --tests '*XMChartFactoryTest.skips*'`(이 경우를 검사하는 메서드 이름은 `skips`로 시작함) → exit 0이고 실행된 테스트가 1개 이상
- AC-8 (REQ-8): 별칭 3줄이 있고 값이 같다 · verify: `/usr/bin/grep -cE 'XMGESTAT_RUN_(NORUN|SUCCESS|ERROR)\s*=\s*XMGEStatus\.RUN_(NORUN|SUCCESS|ERROR)' xm-client/src/main/java/xmminer/xmclient/xmgraph/XMGraphElement.java` → `3`, 그리고 `--tests '*XMGEStatusAliasTest'`
- AC-9 (REQ-9): `.bat`의 eol 속성이 crlf이고 작업 트리가 CRLF다 · verify: `git check-attr eol -- gradlew.bat make.bat | grep -c 'eol: crlf'` → `2`, `git ls-files --eol gradlew.bat | grep -c 'w/crlf'` → `1`
- AC-10 (REQ-10): 래퍼 jar가 9.9.4 것이고 배포본 체크섬이 그대로다 · verify: `sha256sum gradle/wrapper/gradle-wrapper.jar | grep -c '^621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8 '` → `1`, `grep -c '^distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b$' gradle/wrapper/gradle-wrapper.properties` → `1`

## Scope

- write: `.gitattributes`, `gradlew`, `gradlew.bat`, `gradle/wrapper/**`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `xm-client/**`, `xmminer/xmclient/**/*.java`(이동), `xm-core/src/main/java/xmminer/xmlib/XMGEStatus.java`·`xm-core/src/test/java/xmminer/xmlib/XMGEStatusTest.java`(주석만), 이 SPEC, 상위 SPEC의 Plan 후속 작업 줄
- read-only: `xmminer/xmclient/**`의 `.java`가 아닌 리소스, `xmminer/user/**`, `xmminer/xmlib/xmlibmeta/**`, `xmfiles/**`, `xm-server/src/**`, `make.bat`의 내용
- forbidden: 리소스 이동, `make.bat` 삭제, 서버 코드 변경, 루트 `build.gradle.kts`, `.claude/**`

## Plan

1. 상위 SPEC 문구 보정(`AssoRule.java:47`은 호출되지 않는 코드)과 이 SPEC을 첫 문서 커밋으로 넣습니다.
2. `.gitattributes`에 `*.bat text eol=crlf`를 넣고, 작업 트리의 `gradlew.bat`·`make.bat`을 다시 체크아웃해 CRLF로 만듭니다.
3. `./gradlew wrapper --gradle-version 9.9.4 --gradle-distribution-sha256-sum b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`로 래퍼를 다시 만들고, properties의 `distributionUrl`·체크섬이 그대로인지 diff로 확인합니다.
4. `git mv`만 담은 커밋: `xmminer/xmclient/**/*.java` 119개를 `xm-client/src/main/java/xmminer/xmclient/**`로 옮깁니다. `.java`가 아닌 117개는 그대로 둡니다.
5. 빌드 파일: `settings.gradle.kts`에 `xm-client` 추가, 카탈로그에 `jfreechart = "1.5.6"`, `xm-client/build.gradle.kts`(xm-server·xm-core·JFreeChart·JUnit, 테스트 JVM `java.awt.headless=true`). 루트 빌드 파일은 고치지 않습니다.
6. 실패하는 테스트를 먼저 씁니다: `XMChartFactoryTest`(스텁 데이터 모델로 9종의 plot·렌더러·계열 수·값, 400×300 이미지 렌더링, 제목·바닥글·격자·범례, `skips…` 메서드), `NoLegacyChartReferenceTest`(컴파일된 클래스 바이트에 `jclass/`·`org/omg/` 없음, 리터럴은 조각내서 씀), `XMMinerLoadTest`(메인 클래스와 모든 클래스를 초기화 없이 로드), `XMGEStatusAliasTest`.
7. 컴파일 차단 요인 정리: `ColumnGroup.java`의 `enum` 9줄을 `en`으로(공백·들여쓰기는 그대로), `org.omg` 16줄(7개 파일, `throws OBJECT_NOT_EXIST`와 그 catch만 있는 try를 제거하고 본문은 유지), 타입 없는 패키지의 와일드카드 import 7줄 삭제.
8. JCChart 교체: `XMChartable`을 자체 인터페이스로, 데이터 모델 두 개에서 `jclass` 의존 제거, 새 `XMChartFactory`, `XMDialogChart`의 `MultiChart`를 `ChartPanel`로.
9. `XMGraphElement.java:311-313`을 `XMGEStatus` 별칭으로 바꾸고, `XMGEStatus`·`XMGEStatusTest` 주석의 경로를 고칩니다.
10. AC를 모두 실행하고 Result를 적습니다. 상위 SPEC Plan에 후속 작업(역직렬화 허용 목록은 C12, 다른 역직렬화 6곳, `..`를 쓰는 `getResource`와 jar, 열기 실패 때 `m_graph.m_file` NPE, `minerdir` 경로)을 기록합니다.

## Risks

- C4가 끝나도 앱을 화면으로 확인할 수 없습니다. 대화상자를 눈으로 보는 확인은 C5로 넘어갑니다.
- 원본과 비교할 수 없어서 HILO 계열 순서와 PIE의 의미는 D-3·D-4의 해석입니다.
- 래퍼 재생성과 JFreeChart 다운로드에 네트워크가 필요합니다.
- `enum` 이름 바꾸기에서 C2처럼 원래 공백 문제가 diff에 들어올 수 있습니다.
- grep AC가 테스트 소스까지 훑으므로 테스트에 `jclass.`·`org.omg` 리터럴을 쓰면 안 됩니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 소스는 `git mv`로 `xm-client/src/main/java`에 옮기고, 클라이언트는 서버 클래스를 같은 프로세스에서 계속 부른다 | 리더 결정: C2와 같은 방식, REST 전환은 C7~C12 | sourceSets로 옛 경로를 가리킨다 |
| D-2 | 대응표: PLOT=XYLineAndShapeRenderer(선+점), SCATTER_PLOT=XYLineAndShapeRenderer(점만), BAR=ClusteredXYBarRenderer, STACKING_BAR=StackedXYBarRenderer(CategoryTableXYDataset), AREA=XYAreaRenderer, HILO=HighLowRenderer(시가·종가 틱 끔), HILO_OPEN_CLOSE=HighLowRenderer(틱 켬), CANDLE=CandlestickRenderer, PIE=별도 PiePlot. PIE 외에는 Chart 1·2를 한 XYPlot의 dataset 0·1로 겹치고 축을 공유한다 | 리더 결정: JCChart는 두 차트를 같은 x1/y1 축에 겹쳐 그렸다(`XMDialogChart.java:64`) | 렌더러를 바꾼다 |
| D-3 | PIE는 Y 계열마다 조각 하나, 값은 그 계열의 모든 점의 합이다 | 리더 결정: 점마다 파이를 그리면 점이 수백 개일 때 읽을 수 없다 | MultiplePiePlot으로 바꾼다 |
| D-4 | HILO는 Y 계열을 2개씩(high, low), HILO_OPEN_CLOSE와 CANDLE은 4개씩(high, low, open, close) 묶고 남는 계열은 버린다 | 리더 결정: JCChart의 묶음 순서 자료가 없다 | 묶음 순서를 바꾼다 |
| D-5 | 상태 상수는 `XMGraphElement`의 3줄을 `XMGEStatus` 별칭으로 바꾸고, 쓰는 곳 68곳은 그대로 둔다 | 리더 결정: 상수 식이라 `case` 레이블도 그대로 쓸 수 있다 | 리터럴 값으로 되돌린다 |
| D-6 | 역직렬화 허용 목록은 C12로 미룬다 | 리더 결정: 노드가 직렬화하는 Swing 객체 때문에 저장 형식을 손봐야 한다 | C4에 넣는다 |
| D-7 | JFreeChart(LGPL)는 고치지 않은 jar를 Maven 의존성으로 쓴다 | 사용자 답(Interview Q1) | 다른 차트 라이브러리로 바꾼다 |

## Interview

- Q1: JFreeChart 1.5.6은 LGPL입니다. 고치지 않은 jar를 Maven 의존성으로 쓰는 것을 받아들일까? → A: LGPL 수락 (Recommended). 배포본의 라이선스 고지는 C5에서 챙긴다.

## Result

검증 기준: 브랜치 `spec/client-build-jfreechart-20261222`, head `180d0afbbb5822833ac23add43199da28cda70eb`, 기준선 `c094b2a0f2cc06f04014beeef563b7f6eeac29b5`, 2026-12-22 구현 에이전트가 AC를 모두 실행하고 상위 세션이 전체 빌드(`--rerun-tasks`, exit 0, 모든 모듈 실패 `0`개)와 AC-3, Scope, AC-10을 다시 실행했습니다. 커밋: `635b50e` SPEC, `7cfe584` `.gitattributes`, `7f256c3` 래퍼 jar, `f6a60e3` `git mv` 119개(R100), `42c07b8` 빌드 파일, `3ad5d5b` 실패하는 테스트(레드: `enum` 오류 9개에서 컴파일 중단), `db41d90` 컴파일 수정(`enum` 9곳, `org.omg` 16곳, import 7곳), `fc761f9` JFreeChart 교체, `180d0af` `XMGEStatus` 별칭.

- AC-1: met — `project(':xm-server')`·`project(':xm-core')` `2`개, `org.jfree:jfreechart:1.5.6` `1`개
- AC-2: met — R100 `119`개, `xmminer/xmclient` 아래 남은 `.java` `0`개, `.java` 아닌 파일 `117`개, 바뀐 `package` 줄 `0`개
- AC-3: met — `xm-client/src`의 `org.omg`·`jclass` `0`개, `NoLegacyChartReferenceTest` 통과(테스트 2개)
- AC-4: met — `:xm-client:build` exit 0, `XMMiner` 클래스 major 65, `XMMinerLoadTest` 통과(main 클래스 476개를 초기화 없이 로드)
- AC-5: met — `XMChartFactoryTest` 테스트 21개 통과
- AC-6: met — 제목·꼬리말·격자·범례 검사 통과, `XMDialogChart.java`의 `new ChartPanel(` `1`개
- AC-7: met — `skips*` 테스트 4개 실행, 모두 통과
- AC-8: met — 별칭 줄 `3`개(`XMGraphElement.java:301-303`), `XMGEStatusAliasTest` 통과
- AC-9: met — `eol=crlf` 속성 `2`개, 작업 트리의 `gradlew.bat`은 CRLF(blob은 LF 그대로, `core.autocrlf=input`)
- AC-10: met — 래퍼 jar sha256 `621008af…cdaf8`, `distributionSha256Sum` 그대로, `wrapper` 태스크 실행 뒤 `gradlew`·`gradlew.bat`·properties 변경 없음
- 참고(AC 아님): 전체 빌드에서 xm-core 1개, xm-server 35개, xm-client 26개 테스트가 통과했습니다.
- 참고(AC 아님): 그린 단계에서 실제 버그를 하나 잡았습니다. `STACKING_BAR`에서 자기 렌더러가 없는 데이터셋 1이 렌더러 0(`StackedXYBarRenderer`)을 빌려 써서 `ClassCastException`이 났고, 각 데이터셋보다 렌더러를 먼저 설정하도록 고쳤습니다.
- 참고(AC 아님): HILO 계열은 Date X를 쓰는 `DefaultHighLowDataset` 대신 `XMChartFactory` 안에 둔 작은 다중 시리즈 OHLC 데이터셋을 씁니다(X는 다른 유형과 같은 숫자형). `DefaultHighLowDataset`은 시리즈를 하나만 담는데 D-4는 여러 그룹을 허용하기 때문입니다. 렌더러는 D-2를 따릅니다.
- 참고(AC 아님): 데이터 처리 방식입니다. 시리즈는 데이터 순서를 지키고, X나 Y가 유한한 숫자가 아니면 그 점을 건너뜁니다. 빈 데이터셋은 넣지 않고, 차트가 모두 건너뛰어지면 빈 `XYPlot` 차트 하나를 보여 줍니다. XY 차트를 먼저, PIE 차트를 그다음에 `GridLayout(0,1)`로 쌓습니다.
- 참고(AC 아님): `XMChartModel`의 JCChart 문자열 getter 4개(`GetDataChart`, `GetAxisAnnotations`, `GetBAxisGrid`, `GetAxisTitle`, 사용처는 `XMDialogChart`뿐)를 타입 있는 getter(`GetXAxisAnnotations`, `GetBXAxisGrid`, `GetBYAxisGrid`, `GetXAxisTitle`, `GetYAxisTitle`)로 바꿨습니다.
- 참고(AC 아님): 감싸던 try를 벗겨 낸 곳은 본문 줄이 바이트 단위로 같습니다. 지운 `BAD_OPERATION`·`OBJECT_NOT_EXIST` catch는 더 이상 발생할 수 없는 예외였습니다.
- 참고(AC 아님): `XMGEStatusAliasTest`는 값이 이미 같아서 실제 레드가 없습니다. AC-8의 grep이 실패하는 검사 역할을 합니다.
- 참고(AC 아님): 앱은 아직 실행되지 않습니다. 이미지가 클래스패스 밖에 있어 `XMMinerFrame`에서 NPE가 나며 C5에서 다룹니다. 차트 다이얼로그는 화면에서 확인하지 않았습니다.
- 참고(AC 아님): javac가 xm-client에서 경고 51개를 출력했습니다(출력이 잘렸을 수 있음). Non-goals대로 고치지 않았습니다.
