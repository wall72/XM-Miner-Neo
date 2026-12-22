---
id: SPEC-20261222-server-characterization
title: "서버 알고리즘 특성화 테스트(골든 파일·불변식)"
status: completed
revision: 1
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "승인 (Recommended)", digest: "sha256:f33ee1b704a0c033f1c1eb6b6de3b9ffd82318c15c45b913a6d3c7cd0e4206d1"}
parent: SPEC-20261222-java21-gradle-migration
---

# 서버 알고리즘 특성화 테스트(골든 파일·불변식)

## Intent

뒤 단계에서는 JDBC 드라이버, 차트 라이브러리, 서버 호출 방식(REST)을 바꿉니다. 그 전에 `xm-server`의 알고리즘 노드가 지금 내는 결과를 JUnit 테스트로 고정합니다. 결과가 매번 같은 노드는 골든 파일과 비교하고, 무작위 노드는 불변식으로 확인합니다. 테스트 데이터는 `xmfiles/*.csv`를 씁니다. 제품 코드는 사용자가 수정을 요청한 순차 규칙 경로 결함 한 가지만 고칩니다. 순차 규칙은 중간 파일을 `\`가 들어간 경로로 쓰고 `/` 경로로 읽어서, Linux에서는 2단계부터 파일을 찾지 못하고 예외를 삼킵니다(`SeqPattern.java:116,169,300`, `SequenRule.java:217`, 읽는 쪽 `LSitemset.java:213`). 나머지 제품 코드는 바꾸지 않습니다.

## Docs

`JAVA_HOME=<JDK 21> ./gradlew --no-daemon :xm-server:test`로 특성화 테스트를 실행합니다. 골든 파일은 `-PupdateGolden=true`를 붙였을 때만 다시 만들어지고, 다시 만든 결과는 검토한 뒤 따로 커밋합니다. 이 내용은 SPEC Result에 기록하고, README는 C5에서 씁니다.

## Non-goals

- 순차 규칙 경로 외의 알고리즘 버그 수정. 연관 규칙 `AssoRule.java:47`도 `\`로 경로를 만들지만 쓰기와 읽기에 같은 문자열을 써서 동작은 하므로, 지금 그대로 고정하고 후속 작업으로 넘깁니다.
- DB X노드(`XMBXNodeDB`) 테스트. 실제 DB와 JDBC 드라이버가 필요하므로 C6·C11에서 다룹니다. 이 사실과 이유는 Result에도 적습니다.
- 래퍼 재생성과 `.gitattributes` 추가(C4)
- 리소스 이동(C5), 노드마다 모든 옵션 경로를 다 고정하는 일

## Requirements

- REQ-1: 이 SPEC은 `xm-core/src/main`과 `xm-server/src/main` 중 순차 규칙 패키지 `xmmnodesequencerule`의 파일만 바꿔야 한다(shall).
- REQ-2: `xm-server` 테스트 JVM은 `user.timezone=Asia/Seoul`, `user.language=ko`, `user.country=KR`, `java.awt.headless=true`로 실행해야 한다(shall).
- REQ-3: When 테스트가 노드를 실행하면, 테스트 픽스처는 먼저 `minerdir`를 JUnit `@TempDir` 아래로 설정하고 그 아래에 `xmminer/user/<project>/{meta,data,index}`와 `xmminer/xmlib/xmlibmeta`를 만들고, 빌드가 시스템 속성 `xm.samples.dir`(`xmfiles`)·`xm.libmeta.dir`(`xmminer/xmlib/xmlibmeta`)로 넘겨준 원본을 그 아래로 복사해야 한다(shall).
- REQ-4 (REQ-3): IF 임시 폴더나 리소스 복사를 준비하지 못하면, THEN 테스트는 노드를 실행하지 않고 실패해야 한다(shall).
- REQ-5: When 결정적 노드(파일 X노드, CORBA 표·F표, 다이얼로그 V노드, 회귀, 열 선택, 계산, 데이터 질의, C4.5, 연관 규칙, 순차 규칙)의 테스트가 노드를 실행하면, 테스트는 결과 덤프를 CRLF를 LF로 바꾸고 메타 키와 해시 순서로 나오는 행을 정렬해 정규화한 뒤 `xm-server/src/test/resources/golden/` 아래 골든 파일과 정확히 비교해야 한다(shall).
- REQ-6 (REQ-5): IF 덤프가 골든과 다르면, THEN 테스트는 처음으로 다른 줄을 메시지에 담아 실패해야 한다(shall).
- REQ-7 (REQ-5): IF 갱신 모드가 아닌 실행에서 골든 파일이 없으면, THEN 테스트는 골든을 쓰지 않고 실패해야 한다(shall).
- REQ-8: 갱신 모드(`-PupdateGolden=true`)의 테스트는 덤프를 골든 파일로 써야 한다(shall).
- REQ-9: When 무작위 노드(샘플링, 분할, 신경망)의 테스트가 노드를 실행하면, 테스트는 행 수, 스키마, 원본 포함 관계의 불변식을 확인해야 한다(shall).
- REQ-10 (REQ-9): IF 노드가 실패 상태를 돌려주거나 출력 arc가 없으면, THEN 테스트는 실패해야 한다(shall).
- REQ-11: `:xm-server:test` 실행은 저장소 작업 트리에 파일을 새로 만들거나 바꾸지 않아야 한다(shall).
- REQ-12: 순차 규칙 노드는 중간 파일(`_LS1set.txt`, `_nctrans.txt`, `_maxLS.txt`, `_rules.txt`)을 읽는 쪽과 같은 `/` 구분 경로로 써야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 `JAVA_HOME=$HOME/.sdkman/candidates/java/current`를 붙여 실행합니다. `<base>`는 `2e7a16f104b4924b554296d465513c0a82142094`, `<scratch>`는 저장소 밖 임시 폴더입니다.

- AC-1 (REQ-1): 제품 소스는 순차 규칙 패키지만 바뀌었다 · verify: `git diff --name-only <base>..HEAD -- xm-core/src/main xm-server/src/main | /usr/bin/grep -av '/xmmnodesequencerule/' | /usr/bin/wc -l` → `0`
- AC-2 (REQ-3): 리소스와 샘플을 건드리지 않았다 · verify: `git diff --name-only <base>..HEAD -- xmminer xmfiles | /usr/bin/wc -l` → `0`
- AC-3 (REQ-5, REQ-9): 전체 테스트가 통과하고, 특성화 테스트 클래스 14개가 모두 실제로 돌았다 · verify: `./gradlew --no-daemon :xm-server:test --rerun`이 exit 0, 그리고 `xm-server/build/test-results/test/` 아래에서 `FileXNodeCharacterizationTest`, `CorbaTableCharacterizationTest`, `DialogVNodeCharacterizationTest`, `RegressionCharacterizationTest`, `ColumnSelectCharacterizationTest`, `CalculateCharacterizationTest`, `DataQueryCharacterizationTest`, `C45CharacterizationTest`, `AssociationRuleCharacterizationTest`, `SequenceRuleCharacterizationTest`, `SamplingInvariantTest`, `PartitioningInvariantTest`, `NeuralNetworkInvariantTest`, `GoldenTest` 각각의 결과 XML이 `tests="0"`이 아니고 `failures="0"`, `errors="0"`, `skipped="0"`이다 → 조건을 만족하는 파일 수 `14`
- AC-4 (REQ-6): 골든이 바뀌면 테스트가 실패한다 · verify: 골든 폴더를 `<scratch>/g`로 복사하고 회귀 골든 파일 끝에 `x` 한 줄을 붙인 뒤 `./gradlew --no-daemon :xm-server:test --rerun -PgoldenDir=<scratch>/g --tests '*RegressionCharacterizationTest'` → 0이 아닌 종료 코드. 같은 명령을 고치지 않은 복사본으로 실행하면 exit 0
- AC-5 (REQ-7): 골든이 없으면 실패하고 아무것도 쓰지 않는다 · verify: `./gradlew --no-daemon :xm-server:test --rerun -PgoldenDir=<scratch>/empty --tests '*RegressionCharacterizationTest'`(빈 폴더) → 0이 아닌 종료 코드, 그리고 `ls -A <scratch>/empty | /usr/bin/wc -l` → `0`
- AC-6 (REQ-2): 시간대를 빌드가 고정한다 · verify: `TZ=UTC ./gradlew --no-daemon :xm-server:test --rerun --tests '*FileXNodeCharacterizationTest'` → exit 0(DATE 열이 있는 `log.csv` 케이스 포함)
- AC-7 (REQ-11, REQ-3, REQ-8): 테스트가 저장소에 파일을 남기지 않는다 · verify: AC-3 직후 `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | /usr/bin/wc -l` → `0`
- AC-8 (REQ-9): 불변식 테스트가 반복해도 통과한다 · verify: `./gradlew --no-daemon :xm-server:test --rerun --tests '*InvariantTest'`를 두 번 실행 → 둘 다 exit 0
- AC-9 (REQ-10): 불변식이 깨지면 실패한다 · verify: `./gradlew --no-daemon :xm-server:test --rerun -PinvariantSelftest=true --tests '*SamplingInvariantTest'`(자체 검사 모드에서는 기대 행 수에 1을 더해 비교) → 0이 아닌 종료 코드
- AC-10 (REQ-12): 순차 규칙이 2단계 이상을 찾고, `\`가 들어간 이름의 파일을 만들지 않는다 · verify: `./gradlew --no-daemon :xm-server:test --rerun --tests '*SequenceRuleCharacterizationTest'` → exit 0. 이 테스트는 (1) 실행 뒤 `minerdir` 아래에 이름에 `\`가 들어간 파일이 0개이고, (2) `sequence.csv` 기준으로 결과 규칙에 항목이 2개 이상인 순차 패턴이 1개 이상 있는지 확인한다(데이터에 그런 패턴이 있는지는 프로브에서 손으로 계산해 확인하고, 없으면 2단계 파일을 읽었는지로 바꿔 판정한다). 수정 전 코드에서 같은 테스트를 돌리면 실패해야 한다(레드 기록). 그리고 `/usr/bin/grep -acF '"\\"' xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodesequencerule/*.java` → 파일마다 `0`

## Scope

- write: `.moai/specs/SPEC-20261222-server-characterization/spec.md`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmmnode/xmmnodesequencerule/{SeqPattern,SequenRule}.java`(경로 4줄), 상위 SPEC `.moai/specs/SPEC-20261222-java21-gradle-migration/spec.md`의 Plan 후속 작업 줄과 Interview 한 줄, `xm-server/build.gradle.kts`(`tasks.test` 블록만), `xm-server/src/test/java/**`, `xm-server/src/test/resources/golden/**`
- read-only: 위 두 파일을 뺀 `xm-core/src/main/**`, `xm-server/src/main/**`, `xmminer/**`, `xmfiles/**`
- forbidden: 래퍼 파일, `.gitattributes`, 루트 `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `environment.properties`, `.claude/**`

## Plan

1. 순서: 지원 코드와 특성화 테스트를 먼저 쓰고, 순차 규칙 테스트가 수정 전 코드에서 실패하는 것을 기록한 뒤 경로를 고치고, 마지막에 골든을 생성합니다. 순차 규칙 골든은 수정 뒤 동작으로 만듭니다.
2. 테스트 JVM 설정을 추가합니다(REQ-2의 시스템 속성, `xm.samples.dir`·`xm.libmeta.dir`·`xm.golden.dir`, `-PgoldenDir`·`-PupdateGolden`·`-PinvariantSelftest`, 두 경로를 `inputs.dir`로 선언).
3. 지원 코드와 그 자체 테스트를 만듭니다: 임시 프로젝트 픽스처 `XmTestProject`(파일 X노드 패키지에 두어 package-private 필드로 arc를 만듦, `setProjectInfo`는 부르지 않음), 골든 비교 `Golden`, 표 덤프 `TableDump`, `GoldenTest`(CRLF 정규화, 정렬, 골든 없음 → 실패).
4. 프로브: 노드마다 한 번 돌려 끝까지 도는지, 어떤 파일이 생기는지 확인합니다. 커밋하지 않고 결과를 Result에 적습니다.
5. 결정적 노드의 특성화 테스트를 씁니다. 골든이 없으므로 이 시점에는 실패해야 합니다.
6. 무작위 노드의 불변식 테스트를 씁니다(신경망은 `ENDINGEPOCH`를 작게).
7. 순차 규칙 경로 4줄의 `"\\"`를 `"/"`로 바꿉니다. 다른 줄은 바꾸지 않습니다. 순차 규칙 테스트가 통과하는지 확인합니다.
8. 골든을 생성합니다: `-PupdateGolden=true`로 실행하고, 새 파일 목록과 내용을 검토한 뒤 골든 전용 커밋 하나로 남깁니다. 커밋 메시지에 생성 기준 커밋과 "제품 소스 변경은 순차 규칙 경로 4줄뿐"을 적습니다.
9. AC를 모두 실행하고 Result를 적습니다. 상위 SPEC Plan에 후속 작업(연관 규칙 `AssoRule.java:47` 경로, DB 노드 미검증)을 추가하고, 상위 SPEC Interview에 순차 규칙 수정 결정을 기록합니다.

## Risks

- 노드마다 진입점 하나와 데이터셋 한두 개만 고정합니다. 다른 옵션 경로(군집 샘플링, 규칙 테스트 모드, 질의 파서 변형)는 고정되지 않은 채 남습니다.
- 숫자는 레거시가 `Double.toString`으로 만든 문자열이라 정확히 비교합니다. 툴체인이 Java 21에서 바뀌면 골든을 다시 만들어야 합니다.
- 레거시 코드가 예외를 많이 삼키므로, `_par` 키 조합이 클라이언트와 다르면 빈 출력만 남을 수 있습니다. "출력이 없으면 실패" 규칙과 프로브로 막습니다.
- 정적 상태와 전역 `minerdir` 때문에 JUnit 병렬 실행을 켜면 테스트가 불안정해집니다. 병렬 실행은 켜지 않습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 순차 규칙 경로 결함은 이 SPEC에서 고치고, 골든은 수정 뒤 동작으로 만든다 | 사용자 답: "순차규칙 결함은 수정해." | 경로 4줄을 되돌리고 골든을 다시 만든다 |
| D-2 | 테스트 시간대는 `Asia/Seoul`로 고정한다 | 리더 결정: 원래 운영 환경이 한국이다 | 값을 바꾸고 골든을 다시 만든다 |
| D-3 | 해시 순서로 나오는 출력(메타 줄, 연관·순차 규칙 행, F표 고윳값)은 정렬해서 비교한다 | 리더 결정: `Hashtable` 순서는 동작 계약이 아니다 | 정렬을 빼고 골든을 다시 만든다 |
| D-4 | 불변식이 실제로 실패를 잡는지는 테스트 코드의 자체 검사 모드(`-PinvariantSelftest=true`)로 확인한다 | 리더 결정: 감사에서 다시 실행할 수 있다 | 감사 때 손으로 변형 코드를 만든다 |
| D-5 | 픽스처는 `minerdir`를 객체 생성 전에 `@TempDir` 아래로 설정하고, 제품 코드는 고치지 않는다 | 리더 결정: 경로를 필드 초기화 시점에 읽으므로 테스트만으로 격리할 수 있다 | 경로 주입 생성자를 추가한다(제품 코드 변경) |

## Interview

- Q1: 순차 규칙 경로 결함(Linux에서 2단계부터 파일을 못 찾음)을 지금 그대로 고정할까, 고칠까? → A: 순차규칙 결함은 수정해.

## Result

검증 기준: 브랜치 `spec/server-characterization-20261222`, head `f995231079b056c74ff3ddfb4cc572b11802ac5c`, 기준선 `2e7a16f104b4924b554296d465513c0a82142094`, 2026-12-22 구현 에이전트가 AC를 모두 실행하고 상위 세션이 AC-1·AC-3·AC-7을 다시 실행했습니다. 커밋: `dbb8c20` SPEC, `ab10db8` 테스트 JVM 설정과 지원 코드(`xmminer.xmserver.testsupport`의 `Golden`·`TableDump`·`GoldenTest`, `XmTestProject`), `acc328f` 특성화·불변식 테스트(레드: 골든 없음, 순차 규칙 실패), `5ffbe94` 순차 규칙 경로 수정(4줄), `37db6ad` `5ffbe94`에서 생성한 골든 파일 15개, `f995231` C4.5 트리 덤프 줄을 `[ ]`로 감싸 줄 끝 공백 제거(`c45/tree.txt` 재생성, amend가 허용되지 않아 커밋을 하나 더 만듦).

- AC-1: met — `xmmnodesequencerule` 밖의 제품 소스 변경 `0`개. 바뀐 곳은 `SeqPattern.java:116,169,300`과 `SequenRule.java:217`의 `"\\"`→`"/"`뿐
- AC-2: met — `xmminer`·`xmfiles` 변경 `0`개
- AC-3: met — `:xm-server:test --rerun` exit 0, 지정한 클래스 14개 모두 tests≠0이고 failures·errors·skipped `0`. 결과 파일 15개, 테스트 35개
- AC-4: met — 회귀 골든 복사본 끝에 `x`를 붙이면 exit 1("처음 다른 줄 63"), 고치지 않은 복사본은 exit 0
- AC-5: met — 빈 골든 폴더에서 exit 1, 폴더는 비어 있음(항목 `0`개)
- AC-6: met — `TZ=UTC`로 FileXNode 테스트 exit 0(`log.csv` 포함 케이스 4개). `1999-12-08 07:48` → `944606880`은 `TZ=Asia/Seoul date`로 확인함
- AC-7: met — 전체 실행 뒤 `git status` 항목 `0`개
- AC-8: met — 불변식 테스트 두 번 실행, 둘 다 exit 0
- AC-9: met — 자체 검사 모드에서 exit 1("arc2 NUMBER_OF_ROWS expected 51 but was 50")
- AC-10: met — 수정 전 코드에서 레드 exit 1(`prj\sqm_nctrans.txt` 파일이 생김), 수정 뒤 exit 0, 패키지 파일 4개 모두 `"\\"` `0`개. `sequence.csv`(MIN_SUP 2, 고객 5명) 손 계산: 패턴 <Beer,Soju>·<Beer,Wine>·<Beer,Cider>의 지지 고객이 각각 2명이고, 결과 규칙 Beer→Cider·Beer→Soju·Beer→Wine의 지지도 2(0.400), 신뢰도 0.500과 일치함
- 참고(AC 아님): `XMBXNodeDB`는 테스트하지 않았습니다. 실제 DB와 JDBC 드라이버가 필요하기 때문이고(`CXMDBConn.java:23-28`), C6·C11에서 다룹니다.
- 참고(AC 아님): 골든을 손으로 확인했습니다. `regresssion.csv`(y=x+1) 회귀 결과 B=[0.9999999999999964, 1.0], 행 수는 데이터 줄 수와 같음(regresssion 10, log 100, cosmetic 20, nn_data_adult 732, c45_data_adult 732), 다이얼로그 V노드의 age 평균 35.4·분산 68.04, 데이터 질의 "x > 5"는 5행 선택, `asso.csv` 연관 규칙은 24개입니다.
- 참고(AC 아님): 노드가 PROJECT_PATH·PROJECT_PASS에 쓰는 임시 `minerdir` 경로는 덤프에서 `<minerdir>`로 가립니다. 고윳값 파일과 규칙 바이너리 파일은 바이트 순서가 `Hashtable` 순서를 따르므로 sha256 대신 크기로 기록합니다.
- 참고(AC 아님): 고치지 않은 레거시 결함이 있습니다. C4.5 규칙 생성은 규칙이 100개를 넘으면 NPE를 던집니다(`XMCRules.NewRule`, `XMCRules.java:327-357`: 늘린 배열 칸을 채우지 않고, 이어서 `MakeRuleFile:563`에서 터짐). 그래도 `Run()`은 1을 돌려줍니다. 규칙 테스트는 한도 아래로 두려고 입력 열 2개(workclass, sex)를 쓰고, 트리 생성은 5개를 씁니다.
- 참고(AC 아님): `AssoRule.java:47`은 여전히 `"\\"`로 경로를 만듭니다. 쓰는 쪽과 읽는 쪽이 같은 문자열을 써서 동작은 하지만 Linux에서는 이름에 `\`가 들어간 파일이 생깁니다. Non-goals대로 후속 작업으로 남깁니다.
- 참고(AC 아님): 골든은 Java 21 툴체인(`Double.toString` 출력)과 Asia/Seoul 시간대에 묶여 있습니다.
