---
id: SPEC-20261222-gradle-core-server
title: "Gradle 9.9.4 래퍼와 xm-core·xm-server 모듈(Java 21)"
status: completed
revision: 1
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "4개 모두 승인 (Recommended)", digest: "sha256:cddd310708fd168b26cfc58ef51dc1a29e0f9f7c18a2b97a1a52a33b4e6b927b"}
parent: SPEC-20261222-java21-gradle-migration
---

# Gradle 9.9.4 래퍼와 xm-core·xm-server 모듈(Java 21)

## Intent

`make.bat`의 `javac` 나열을 Gradle Kotlin DSL 멀티 모듈 빌드로 바꿉니다. 먼저 의존성이 적은 쪽부터 옮깁니다. `xmminer/xmlib`는 `xm-core`로, `xmminer/xmserver`는 `xm-server`로 옮겨 Java 21로 컴파일합니다. 그러려면 서버가 클라이언트를 참조하는 순환 의존, 컴파일을 막는 CORBA 잔재(`org.omg`), `enum` 식별자를 정리해야 합니다. 클라이언트(`xm-client`)는 C4에서 옮깁니다.

## Docs

빌드 방법이 바뀝니다. `JAVA_HOME=<JDK 21> ./gradlew :xm-core:build :xm-server:build`로 코어와 서버를 빌드합니다. README는 C5에서 고칩니다. 이 단계부터 `make.bat`의 서버 부분은 동작하지 않습니다.

## Non-goals

- 클라이언트 빌드(C4), 리소스 이동(C5)
- 경고 정리, 패키지·클래스 이름 변경
- 예전 직렬화 파일 호환(serialVersionUID 고정)
- 동작 변경. 이 단계는 컴파일을 가능하게 하는 최소 수정만 합니다.

## Requirements

- REQ-1: 저장소는 Gradle 9.9.4를 가리키고 `distributionSha256Sum`을 고정한 래퍼(`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`)를 담아야 한다(shall).
- REQ-2: 빌드는 `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`로 선언해야 한다(shall).
- REQ-3: 모든 Java 모듈은 Java 21 툴체인과 UTF-8 소스 인코딩으로 컴파일해야 한다(shall).
- REQ-4: 빌드는 `xm-core`(`xmminer/xmlib`의 `.java` 전부, `XMProgress.java`, 새 `XMGEStatus.java`)와 `xm-server`(나머지 `xmminer/xmserver`의 `.java`) 모듈을 정의해야 한다(shall).
- REQ-5: `xm-core`는 다른 프로젝트 모듈에 의존하지 않아야 한다(shall).
- REQ-6: `xm-server`는 `xmminer.xmclient` 패키지를 참조하지 않아야 한다(shall).
- REQ-7: 옮긴 Java 파일은 패키지 선언과 클래스 이름을 바꾸지 않아야 한다(shall).
- REQ-8: `xm-core`와 `xm-server`는 `org.omg` 타입을 참조하지 않아야 한다(shall).
- REQ-9: `IDLEntity`를 구현하던 타입 5개(FilePath, DirectoryType, EnumerationType, ColumnInfoType, XMXNodeFileInfo)는 `java.io.Serializable`을 구현해야 한다(shall).
- REQ-10: `FaultDataException`은 `java.lang.Exception`을 상속해야 한다(shall).
- REQ-11: `XMGEStatus`는 `RUN_NORUN=1`, `RUN_SUCCESS=0`, `RUN_ERROR=-1`을 담아야 한다(shall).
- REQ-12: When 작업자가 `./gradlew :xm-core:build :xm-server:build`를 실행하면, 빌드는 컴파일 오류 없이 끝나고 JUnit Platform 테스트를 실행해야 한다(shall) · failure: none — 컴파일이나 테스트가 실패하면 Gradle이 0이 아닌 코드로 끝나는 것이 기본 동작이라 따로 만들 경로가 없다.

## Acceptance

- AC-1 (REQ-1): 래퍼가 9.9.4를 가리키고 체크섬이 고정되어 있으며, 래퍼 파일 3개가 추적된다 · verify: `grep -c 'gradle-9.9.4-bin.zip' gradle/wrapper/gradle-wrapper.properties` → `1`, `grep -c '^distributionSha256Sum=' gradle/wrapper/gradle-wrapper.properties` → `1`, `git ls-files gradlew gradlew.bat gradle/wrapper/gradle-wrapper.jar | wc -l` → `3`
- AC-2 (REQ-2): Kotlin DSL 파일과 카탈로그가 있고 Groovy 빌드 파일이 없다 · verify: `test -f settings.gradle.kts -a -f build.gradle.kts -a -f gradle/libs.versions.toml && ! test -e build.gradle`
- AC-3 (REQ-3, REQ-12): 빌드가 성공하고 클래스 파일이 Java 21(major 65)이다 · verify: `./gradlew --no-daemon :xm-core:build :xm-server:build`가 exit 0, 그리고 `javap -v -cp xm-server/build/classes/java/main xmminer.xmserver.xmlib.XMBCORBATable | grep -c 'major version: 65'` → `1`
- AC-4 (REQ-4, REQ-5): `xm-core`가 프로젝트 모듈에 의존하지 않는다 · verify: `./gradlew -q --no-daemon :xm-core:dependencies --configuration compileClasspath | grep -c 'project :'` → `0`
- AC-5 (REQ-6): 서버와 코어에 클라이언트 참조가 없다 · verify: `/usr/bin/grep -rlaE 'xmminer\.xmclient' xm-core/src xm-server/src | wc -l` → `0`
- AC-6 (REQ-7): 옮긴 파일의 `package` 줄이 바뀌지 않았다 · verify: `git diff -M --diff-filter=RM <기준선커밋>..HEAD -- xm-core xm-server xmminer | grep -cE '^[-+]package '`(이동 원본 경로 `xmminer`가 pathspec에 없으면 git이 rename을 못 찾아 새 파일로 셈) → `0`
- AC-7 (REQ-8, REQ-9, REQ-10): `org.omg` 참조가 없고, 바뀐 타입이 Serializable·Exception이다 · verify: `/usr/bin/grep -rlaE 'org\.omg' xm-core/src xm-server/src | wc -l` → `0`, 그리고 `./gradlew --no-daemon :xm-server:test --tests '*CorbaResidueTest'`
- AC-8 (REQ-11): 상수 값이 기존 `XMGraphElement`와 같다 · verify: `./gradlew --no-daemon :xm-core:test --tests '*XMGEStatusTest'`

## Scope

- write: `gradlew`, `gradlew.bat`, `gradle/wrapper/**`, `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `xm-core/**`, `xm-server/**`, `xmminer/xmlib/**/*.java`(이동), `xmminer/xmserver/**/*.java`(이동), `.gitignore`(한 줄), `.moai/specs/SPEC-20261222-gradle-core-server/spec.md`
- read-only: `xmminer/xmclient/**`, `xmfiles/**`
- forbidden: `xmminer/**`의 `.java`가 아닌 리소스(C5에서 옮김), `.claude/**`

## Plan

1. `spec/gradle-core-server-20261222` 브랜치를 만듭니다.
2. `.gitignore`에 `!gradle/wrapper/gradle-wrapper.jar`를 추가합니다. 지금 `*.jar` 규칙이 래퍼 jar를 무시하기 때문입니다.
3. 래퍼를 만듭니다. PATH의 Gradle 8.14.6으로 `gradle wrapper --gradle-version 9.9.4`를 실행하고, 공식 체크섬을 `distributionSha256Sum`에 넣습니다. 네트워크가 필요합니다.
4. 루트 빌드, 카탈로그(JUnit Jupiter), Java 21 툴체인, UTF-8 인코딩을 설정합니다.
5. `git mv`로 옮깁니다. `xmminer/xmlib/**` → `xm-core/src/main/java/xmminer/xmlib/**`, `XMProgress.java` → `xm-core/src/main/java/xmminer/xmserver/xmlib/`, 나머지 `xmminer/xmserver/**` → `xm-server/src/main/java/xmminer/xmserver/**`.
6. 먼저 테스트를 씁니다: `XMGEStatusTest`, `CorbaResidueTest`. 이 시점에는 실패해야 합니다.
7. `XMGEStatus`를 만들고, 서버 파일 3개(XMBCORBAFTable, XMBDialogVNode, XMBMNodeRegression)의 `xmminer.xmclient` import와 상수 참조를 바꿉니다.
8. `org.omg`를 없앱니다. XMBXNodeFile.java:10의 import를 지우고, IDLEntity 타입 5개의 `implements`와 FaultDataException의 `extends`를 바꾸고, `OBJECT_NOT_EXIST`의 throws·catch를 정리합니다.
9. `enum` 식별자의 이름을 바꿉니다(filex/ExtractRunner.java:413,415, filex/CXMColumnInfoManager.java:117-119).
10. AC 전체를 실행합니다.

## Risks

- 래퍼와 의존성을 받으려면 네트워크가 필요합니다. 막히면 이 SPEC은 blocked로 기록합니다.
- PATH의 Gradle은 Windows용 8.14.6입니다(WSL interop). 래퍼 생성이 실패하면 캐시에 있는 9.8.2 배포본으로 래퍼를 만들고 버전을 9.9.4로 지정하는 방법을 씁니다.
- `xmminer.xmserver.xmlib` 패키지가 두 모듈에 걸칩니다(split package). 클래스패스 빌드에서는 문제없지만 JPMS로는 쓸 수 없습니다(JPMS는 Non-goal).
- 이 단계 뒤로 C4까지는 클라이언트를 빌드할 수 없어서, 앱 전체를 실행할 수 없습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 소스는 `git mv`로 표준 `src/main/java` 레이아웃으로 옮긴다 | 리더 결정: 이력이 이어지고 Gradle 기본값과 맞는다 | sourceSets로 옛 경로를 가리키게 바꾼다 |
| D-2 | 순환은 상수 `XMGEStatus`를 새로 만들고 `XMProgress`를 `xm-core`로 옮겨서 푼다 | 리더 결정: 서버가 클라이언트에서 쓰는 것이 상수 3개뿐이다 | 상수를 원래 클래스로 되돌린다 |
| D-3 | serialVersionUID는 고정하지 않는다 | 사용자 답: 예전 프로젝트 파일 호환 필요 없음 | 필요해지면 serialver로 구해 고정한다 |
| D-4 | 래퍼에 `distributionSha256Sum`을 고정한다 | 리더 결정: 배포본 변조 방지 | 그 줄을 지운다 |

## Interview

- Q1: 예전 프로젝트 파일(직렬화) 호환이 필요한가? → A: 필요 없다

## Result

검증 기준: 브랜치 `spec/gradle-core-server-20261222`, head `b41f9905cdc08fb83cbfdb88f4fe72eb57c28e88`, 기준선 `9177301d7e301b8599452c135bb1a5390e98719a`(UTF-8 변환을 머지한 뒤의 main입니다. 원래 기준선 뒤에 소스를 변환했으므로 이 커밋을 `<기준선커밋>`으로 씁니다), 2026-12-22 구현 에이전트가 실행하고 상위 세션이 일부를 다시 실행했습니다. 커밋: `fda5e6c` 래퍼와 빌드 파일, `1478dd9` 파일 164개 `git mv`(모두 R100), `af80757` 테스트, `b35a7f1` 컴파일 수정, `3dd9307` SPEC 문서 수정, `b41f990` 이름을 바꾼 5줄의 공백 정리와 `target/` 무시.

- AC-1: met — 래퍼가 `gradle-9.9.4-bin.zip`을 가리키고 `distributionSha256Sum`이 고정됨(공식 값 `b2e94884…f9b`), `gradlew`·`gradlew.bat`·`gradle-wrapper.jar` 추적 `3`개
- AC-2: met — `settings.gradle.kts`·`build.gradle.kts`가 있고 `build.gradle`은 없음
- AC-3: met — `./gradlew --no-daemon :xm-core:build :xm-server:build` exit 0, 클래스 파일 major version 65
- AC-4: met — `xm-core` compileClasspath의 프로젝트 의존 `0`개
- AC-5: met — `xm-core`·`xm-server` src에서 `xmminer.xmclient`를 참조하는 파일 `0`개
- AC-6: met — 고친 verify 명령(git이 rename을 찾도록 pathspec에 `xmminer`를 넣음)으로 바뀐 `package` 줄 `0`개. 원래 명령은 `167`을 냈는데, 이동 원본 경로가 없어서 옮긴 파일이 모두 새 파일로 세어졌기 때문입니다.
- AC-7: met — `org.omg` 참조 `0`개, `CorbaResidueTest` 통과(테스트 3개), `FilePath`에서 `Serializable`을 뺀 뮤턴트에서는 실패함
- AC-8: met — `XMGEStatusTest` 통과, `RUN_ERROR=-2` 뮤턴트에서는 실패함
- 참고(AC 아님): 계획에 없던 컴파일 수정으로, 저장소 어디에도 타입이 없는 패키지(`xmminer.*`, `xmminer.xmserver.*`, `xmminer.xmserver.xmgraph.xmmnode.*`)의 와일드카드 import 18개를 지웠습니다. 동작은 바뀌지 않습니다.
- 참고(AC 아님): 컴파일 경고가 남아 있습니다(`xm-core` 8건, `xm-server` 100건 이상, 대부분 [removal]). 이 SPEC의 범위 밖입니다.
- 참고(AC 아님): 공백을 정리한 5줄은 들여쓰기가 섞여 있어서 tab=4일 때만 폭이 유지됩니다.
- 참고(AC 아님): `gradlew.bat`이 LF로 커밋되었습니다. `.gitattributes` 후속 작업은 상위 SPEC의 Plan에 C4로 기록했습니다.
- 참고(AC 아님): C4에서 합칠 때까지 클라이언트 `XMGraphElement`의 상수는 `XMGEStatus`와 같은 값을 유지해야 합니다.
- 참고(AC 아님): 이 프로젝트에서 `moai check affected`는 Java 테스트를 실행하지 않으므로(스택이 선언되지 않아 kotlin으로 감지됨), 테스트는 `gradlew`로 실행했습니다.
- 참고(AC 아님): 사용자 승인을 받아 커밋 `3dd9307`의 메시지에 `Moai-Verified: none`을 넣어 다시 썼습니다(트리는 그대로). `moai trailer-check main..HEAD` ok, 커밋 6개.
