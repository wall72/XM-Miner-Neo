---
id: SPEC-20261224-rest-file-xnode
title: "C8b REST 전환 2: 파일 X노드"
status: completed
revision: 2
created: 2026-12-24
approval: {by: user, at: 2026-12-24, basis: "승인 (Recommended)", digest: "sha256:1eb095e82f3dfdf642eba15d3884a4bc80b1a59c723bb092cae8c15c35e6fb89"}
parent: SPEC-20261222-java21-gradle-migration
---

# C8b REST 전환 2: 파일 X노드

## Intent

상위 Plan 9의 C8 두 번째 단계(C8b)입니다. 파일 X노드(`XMBXNodeFile`)에서 클라이언트가 부르는 서버 메서드 17종을 C8a 프로토콜(세션, 핸들, `HandleCalls`, `RunSlot`, 2초 잠금, `ErrorResponse`) 위의 REST 프록시 `RemoteXNodeFile`로 바꿉니다. `CorbaAgent.bxnodefile` 필드 타입만 같은 이름·시그니처의 프록시로 바꾸므로 대화상자 9개 파일(`filexscr/**`)은 그대로입니다.

- 클라이언트가 보내는 `FilePath`, 프로젝트 이름, 업로드 이름은 지금 검증 없이 문자열로 이어 붙여 경로가 됩니다(`XMBXNodeFile.java:72,339,613-625`). 서버는 이를 `environment.properties`의 `DIR0`·`DIR1` 루트 안으로 제한합니다(상위 Plan 13).
- "내 컴퓨터" 탭 업로드(`FileSelectPanel.java:430-454` → `FileUploader.java:22-31`)는 파일 전체를 바이트로 보냅니다. REST 본문 한도 8 MiB 안에서 4 MiB 조각으로 보냅니다(Interview Q1).
- 같은 프로세스 안에서는 `setAllInfo(info)`가 같은 객체를 넘겨 서버와 대화상자가 `XMXNodeFileInfo` 하나를 공유합니다(`ModifyPanel.java:471,569-577`, `HeaderSelectPanel.java:465-492`). 프록시가 이 공유를 흉내 냅니다.
- 추출 진행 창은 95%에서 닫혀 큰 파일이면 추출이 끝나기 전에 다음 노드가 시작됩니다(`XMXNodeFile.java:262`, `XMGraph.java:729-749`). 서버 진행률을 실행 중 94로 묶어 추출이 실제로 끝날 때 창이 닫히게 합니다(Interview Q3).

## Docs

- README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- 파일 노드 임시 메타 행 수(`XMBXNodeFile.java:154`)와 연관·순차 대화상자 확인 — 다음 작은 SPEC(Interview Q2)
- `FilePath`, `XMXNodeFileInfo`, `FaultDataException` 등 서버 패키지 타입을 옮기는 일, 클라이언트의 서버 모듈 의존 제거 — C12
- 레거시 `xmgraph/**`, `filex/**`, `xmfileio/**` 수정(표준 출력 경로 출력, `printStackTrace`, 링크를 따라가는 재귀 목록, 덮어쓰기)
- 클라이언트 "내 컴퓨터" 트리와 클라이언트 미리보기, 클라이언트가 부르지 않는 레거시 메서드 10개
- 핸들 정리(Finalize 없음), `XMBGraphElement`, 데이터·모델·DB 노드(C9~C11)

## Requirements

- REQ-1: When 파일 X노드 열기나 `setProjectInfo` 요청을 받으면, 서버는 프로젝트 이름을 검증한 뒤 레거시 `XMBXNodeFile`을 만들거나 열린 핸들의 객체에 `setProjectInfo`를 exclusive로 불러야 한다(shall).
- REQ-2 (REQ-1): IF 프로젝트 이름이 한 경로 조각이 아니거나, `<DIR1>/<project>`의 실제 경로가 DIR1의 실제 경로 밖이거나, `environment.properties`를 읽지 못하면, THEN 서버는 레거시 객체와 폴더를 만들지 않고 400 `INVALID_PATH`를 돌려줘야 한다(shall).
- REQ-3: When `FilePath`를 읽는 요청(`lines`, `rows`, `parse-header-file`, `next-lines`, `previous-lines`)이나 저장된 `srcdata`를 쓰는 요청(`parse`, `create-metafile`, `run`)을 받으면, 서버는 레거시 메서드를 부르기 전에 그 경로를 `path[0]`이 가리키는 `DIR<i>` 루트 아래 실제 경로로 풀어 검사해야 한다(shall).
- REQ-4 (REQ-3): IF `path[0]`이 설정된 루트 이름이 아니거나, 나머지 조각이나 파일 이름이 빈 값·`.`·`..`이거나 `/`·`\`·`:`·제어 문자를 담거나, 링크를 따라간 실제 경로가 루트 밖이거나, 줄·행 수가 1~10000 밖이거나, 열 수(요청 값과 parse가 원본에서 레거시 방식으로 센 값)가 10000을 넘거나, 머리 줄·건너뛸 줄 위치가 -1~9999 밖이거나, 행 수×열 수가 1,000,000칸을 넘거나, parse가 읽는 줄 하나가 1 MiB(1,048,576자)를 넘으면, THEN 서버는 레거시 메서드를 부르지 않고 파일을 만들지 않으며 400 `INVALID_FILE_PATH` 또는 `BAD_REQUEST`를 돌려줘야 한다(shall).
- REQ-5: When 레거시 메서드가 `FaultDataException`을 던지면, 서버는 예외 메시지 대신 409 `COLUMNS_NOT_SET` 또는 `PREVIEW_NOT_STARTED`를 돌려주고, 프록시는 같은 프로세스 안 호출과 `getMessage()`·`message`가 같은 `FaultDataException`을 던져야 한다(shall). · failure: none — 이 요구 자체가 실패 경로임
- REQ-6: When 실행 시작 요청을 받으면, 서버는 그 핸들에 새 `Keeper`를 둔 뒤 추출이 끝나기를 기다리지 않고 202를 돌려주고, 작업 스레드가 exclusive 잠금을 잡은 채 `extract(outputID)`를 실행하며, 진행률·중지·상태는 concurrent로 처리해야 한다(shall).
- REQ-7 (REQ-6): IF 그 핸들의 실행이 이미 진행 중이거나 추출이 예외를 던지면, THEN 서버는 409 `RUN_ACTIVE`를 돌려주거나 상태를 `FAILED`로 두고, 응답과 REST 계층의 표준 출력·표준 오류에 예외 메시지를 쓰지 않아야 한다(shall).
- REQ-8: While 실행 슬롯이 `RUNNING`이면, 서버의 진행률 응답은 레거시 `getProcessedRate()`와 94 중 작은 값이어야 하고, 실행이 `DONE`이나 `FAILED`로 끝난 뒤에는 100이어야 한다(shall).
- REQ-9: When 업로드 조각 요청을 받으면, 서버는 조각을 프로젝트 폴더의 임시 파일에 이어 쓰고 마지막 조각에서 `<DIR1>/<project>/<name>`으로 원자적으로 옮겨야 한다(shall).
- REQ-10 (REQ-9): IF 업로드 이름이 한 경로 조각이 아니거나, `meta`·`data`·`index`이거나, 실제 경로가 프로젝트 폴더 밖이거나, 오프셋이 임시 파일 크기와 다르면, THEN 서버는 프로젝트 폴더 밖에 파일을 만들지 않고 임시 파일을 지운 뒤 400 `INVALID_FILE_PATH` 또는 `BAD_REQUEST`를 돌려줘야 한다(shall).
- REQ-11: `XMXNodeFile`, `CorbaAgent`, `FileUploader`는 `XMBXNodeFile`을 참조하지 않고 같은 이름·시그니처의 `RemoteXNodeFile`만 불러야 하며, 프록시는 `setAllInfo`로 받은 객체를 기억해 서버가 info를 읽는 호출 전에 보내고, info를 바꾸는 호출 뒤와 `getAllInfo`에서는 서버 값을 그 객체에 복사해 그 객체를 돌려줘야 한다(shall).
- REQ-12: 파일 X노드 C3 시나리오(`cosmetic.csv`, `regresssion.csv`, `log.csv`, `nn_data_adult.csv`)에서 REST 경로의 반환 값, 미리보기 줄, `FaultDataException`, 쓴 파일(`meta/arc1.meta`, `data/arc1.data`, `index/arc1.*`)과 업로드한 파일은 같은 프로세스 안 경로와 같아야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `8a5d26ccdb3fceaff4db1a2ab93b28b0de791706`, `<S>`는 저장소 밖 스크래치 폴더(먼저 만들어 둠)입니다. 테스트는 실제 앱 홈을 쓰지 않고 토큰과 예외 메시지 대신 센티널을 씁니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 경로 검증 · verify: `$G :xm-server:test --tests '*FilePathPolicyTest' --tests '*FileNodeEndpointTest'` → exit 0(`DIR9`, `..`, `a/b`, `a\b`, 빈 값, NUL, `C:x`, 루트 밖 링크, 끊어진 링크 → 400 `INVALID_FILE_PATH`; 잘못된 프로젝트 이름 → 400 `INVALID_PATH`; 수 0·10001, 열 수 10001, 줄 위치 -2·10000, 101행×10000열, 원본 10001열, 1 MiB+1자 줄 → 400 `BAD_REQUEST`; 거절할 때 레거시 생성·호출 0회, 임시 루트 새 파일 0개; 수정 전 레드 기록)
- AC-2 (REQ-5): FDE 매핑 · verify: `$G :xm-server:test --tests '*FileNodeEndpointTest'` → exit 0(열 수가 -1일 때 `rows` → 409 `COLUMNS_NOT_SET`; `lines` 전 `next-lines`·`previous-lines` → 409 `PREVIEW_NOT_STARTED`; 응답 본문에 레거시 한글 원문 없음; 수정 전 레드 기록)
- AC-3 (REQ-6, REQ-7, REQ-8): 비동기 추출 · verify: `$G :xm-server:test --tests '*FileNodeRunEndpointTest'` → exit 0(막히는 테스트 레거시에서 시작 202가 1초 안에 옴; 실행 중 진행률·중지·상태가 1초 안에 응답; 진행률이 실행 중 94 이하이고 끝난 뒤 100; 두 번째 시작 409 `RUN_ACTIVE`; 예외 센티널 → `FAILED`이고 응답·stdout·stderr에 센티널 없음; 실행 중 다른 핸들의 exclusive 호출이 C8a D-12 시간 안에 409 `BUSY`; exclusive→concurrent 변이가 잡히는지 기록; 수정 전 레드 기록)
- AC-4 (REQ-9, REQ-10): 업로드 · verify: `$G :xm-server:test --tests '*FileUploadEndpointTest'` → exit 0(조각 3개가 원본과 `cmp` 0; `../x`, `a/b`, `meta`, 오프셋 틈 → 400; 프로젝트 폴더 밖 새 파일 0개; `.part` 파일 없음; 임시 파일 자리의 링크 → 400이고 링크 너머 파일 그대로; 250자 이름 성공; 두 핸들이 같은 이름을 올려도 섞이지 않음; 수정 전 레드 기록)
- AC-5 (REQ-5, REQ-11, REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteXNodeFileEquivalenceTest' --tests '*RemoteXNodeFileUploadTest' --tests '*HeaderSelectPanelTest'` → exit 0(샘플 4개의 덤프가 같음; `arc1` meta·data·index `cmp` 0; 미리보기 처음·다음·이전 같음; FDE `getMessage()`·`message` 같음; `getAllInfo()`가 `setAllInfo`로 준 객체와 같은 객체이고 직접 고친 nullvalue가 남음; 9 MiB+1 업로드 `cmp` 0; 수정 전 레드 기록)
- AC-6 (REQ-11): 래퍼만 바뀜 · verify: `git grep -n -a -w 'XMBXNodeFile' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/XMXNodeFile.java xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/corbautil/CorbaAgent.java xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/corbautil/FileUploader.java | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`; `git diff --name-only <base>..HEAD -- xm-client/src/main/java | grep -v -E '/(rest/|xmxnodefile/XMXNodeFile\.java|corbautil/(CorbaAgent|FileUploader)\.java)' | wc -l` → `0`
- AC-7 (REQ-11, REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles xm-core xm-server/src/main/java/xmminer/xmserver/xmlib xm-server/src/main/java/xmminer/xmserver/xmgraph | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-8 (REQ-1, REQ-3, REQ-8, REQ-9, REQ-11): 사용자가 화면을 확인한다 · verify: `$G :xm-client:run -PminerDir=<S>/h` 또는 배포본. 사용자가 알려 준 통과 여부를 Result에 기록한다 — (1) 파일 노드 Edit → 파일 선택 창에 DIR0·DIR1 트리가 뜨고 `cosmetic.csv`를 고를 수 있음, (2) 미리보기 처음·다음·이전 줄, (3) 구분자 `,`와 머리 줄 지정 뒤 표 미리보기, (4) 열 정보 설정 창의 날짜 형식 콤보가 채워지고 유형을 INTEGER로 바꿀 수 있음, (5) 확인 → V노드를 이어 Run → 진행 창이 뜬 뒤 데이터 표 20행, (6) 큰 파일(`adult.csv`) Run 중 취소, (7) "내 컴퓨터" 탭에서 업로드 → DIR1/<프로젝트>에 생기고 서버 트리에서 고를 수 있음, (8) 같은 값(유형·Null 값)으로 다시 Edit 했을 때 설정이 유지됨, (9) 앱을 닫은 뒤 프로세스가 끝나고 남은 리스너 없음.

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/rest/**`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/XMXNodeFile.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/corbautil/CorbaAgent.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/corbautil/FileUploader.java`, `xm-client/src/test/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/filexscr/HeaderSelectPanelTest.java`
- read-only: `xm-server/src/main/java/xmminer/xmserver/xmgraph/**`(`XMBXNodeFile.java`, `filex/**`, `xmfileio/**`, `xmutil/**` 포함), `xm-server/src/main/java/xmminer/xmserver/xmlib/**`, `xm-core/**`, 골든 파일, `xmfiles/**`, `xm-server/src/test/java/xmminer/xmserver/{characterization,testsupport,xmgraph}/**`, 클라이언트 `filexscr/**`(위 테스트 제외), `filextree/**`, `filextable/**`, `xmscrutil/**`, `XMDialogXNodeFile.java`, `TestHome.java`, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`(새 의존성 없음), `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일만 되는 빈 골격: xm-api record·상수(`ApiPaths.XNODEFILES` 등, `ErrorCodes` 3개), `FileNodeController`·`RemoteXNodeFile`의 빈 메서드, `TestLegacyFactory.xNodeFiles`.
3. AC-1~AC-5의 실패하는 테스트를 커밋하고 레드를 기록합니다(컴파일 오류가 아닌 어서션 실패).
4. `FilePathPolicy`(새 파일)를 만들고 `ProjectNamePolicy`의 조각 규칙을 package-private으로 엽니다.
5. `ApiError`·`ApiErrorHandler`·`ErrorCodes`에 `INVALID_FILE_PATH`, `COLUMNS_NOT_SET`, `PREVIEW_NOT_STARTED`를 넣고 `InvalidFilePathException`과 FDE 분류를 추가합니다.
6. `FileNodeDtos`, `LegacyFactory.newXNodeFile`, `LegacyHandles.XNodeFile`, 실행 밖 엔드포인트.
7. 실행 엔드포인트(Keeper 선생성, `startRun`, 진행률 상한).
8. 업로드 엔드포인트.
9. `RemoteXNodeFile`(공유 흉내, FDE 복원, 4 MiB 조각 업로드, 첫 `setProjectInfo`에서 핸들 열기, `disconnect`는 로컬).
10. `XMXNodeFile`, `CorbaAgent`, `FileUploader` 연결, `HeaderSelectPanelTest` 수정.
11. AC-1~AC-7 실행과 변이 기록(경로 검사 빼기, 링크 검사 빼기, 진행률 상한 빼기, 202 대신 블로킹, 공유 흉내 빼기, FDE 생성자 바꾸기).
12. 사용자 화면 확인(AC-8)을 요청하고 Result와 상위 Plan 18을 적습니다.

## Risks

- `getDirectoryInfo`는 링크를 따라 재귀합니다(`CXMDirectoryManager.addDirectoryList`). 링크가 고리를 이루면 `StackOverflowError`가 납니다. 루트 밖 링크는 목록에는 보이지만 고르면 400입니다.
- 레거시가 표준 출력에 프로젝트 이름과 파일 경로를, 표준 오류에 스택 트레이스를 씁니다(C8a `XMCORBATable` println과 같은 부류).
- 진행률 상한 때문에 진행 창이 추출이 끝날 때까지 남습니다. 큰 파일에서 체감할 수 있는 동작 변화입니다.
- 추출이 잠금을 잡은 동안 다른 REST 노드 호출은 2초 뒤 `BUSY`입니다. 같은 프로세스 안 노드는 잠금을 거치지 않습니다.
- `createMetafile`은 원본 전체를 읽고 레거시처럼 EDT에서 돌아 큰 파일이면 화면이 멈춥니다.
- 핸들을 닫지 않습니다. 파일 노드 하나에 핸들 하나입니다(1024 한도).
- 사용자가 `environment.properties`의 `DIR1`을 바꾸면 C8a `ProjectNamePolicy`의 `<minerdir>/xmminer/user`와 C8b의 프로젝트 루트가 달라집니다.
- 검사와 파일 접근 사이 TOCTOU(C8a와 같음), Windows 루트 값 자체는 조각 규칙 밖, 서버가 죽거나 클라이언트가 조각 사이에 실패·타임아웃이 나면 업로드 `.part`가 남을 수 있음. 검사는 요청마다 `environment.properties`를 다시 읽고 레거시는 `setProjectInfo` 때 읽은 루트를 씀(실행 중 `DIR<i>`를 바꾸면 둘이 다름).
- rows와 미리보기·추출의 레거시 줄 읽기에는 줄 길이 상한이 없고, parse도 줄마다 1 MiB까지만 묶습니다(루트 안 거대한 파일과 로컬 토큰이 필요한 Low 위험).
- 다른 노드가 실행 중일 때 Edit·Run의 `BUSY`는 예외로 올라오고, 업로드 거절은 `FileUploader`가 삼켜 사용자에게 보이지 않습니다(레거시와 같음).
- 프록시가 레거시 문자열("작동 순서를 제대로 따라 주세요.")을 클라이언트에 복제합니다. 동등성 테스트가 지킵니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 프록시가 `setAllInfo` 객체를 기억해 읽는 호출 전에 보내고, 바꾸는 호출 뒤와 `getAllInfo`에서 서버 값을 그 객체에 복사해 그 객체를 돌려준다 | 리더 결정: 같은 프로세스 안 공유(`ModifyPanel.java:471,569-577`) | 복사본 의미로 바꿈 |
| D-2 | 파일 노드 하나에 핸들 하나, 첫 `setProjectInfo`에서 열고 닫지 않으며 `disconnect`는 로컬에서 아무것도 하지 않는다 | 리더 결정: 레거시 객체 수명, 플래그를 읽는 곳 없음 | `disconnect`에서 닫음 |
| D-3 | 실행은 `RunSlot`과 `startRun`, 202 전에 `Keeper`를 만들고 작업 스레드가 `extract`를 부른다 | 리더 결정: C8a D-2, keeper 경합 제거 | 레거시 `PerformRunning` 호출 |
| D-4 | 실행 중 진행률은 최대 94, 끝나면 100 | 사용자 답(Interview Q3) | 상한 제거 |
| D-5 | FDE는 409 `COLUMNS_NOT_SET`·`PREVIEW_NOT_STARTED`로 보내고 프록시가 레거시 생성자 모양 그대로 다시 만든다 | 리더 결정: C7 REQ-10, `ApiErrorHandlerTest.java:195`가 422를 `BAD_REQUEST`로 고정 | 422와 `forStatus` 수정 |
| D-6 | 허용 루트는 `environment.properties`의 `DIR<i>`, 루트 밖 링크는 거절, 검사는 쓰는 때 | 리더 결정: C8a D-10, `XMXNodeFile.java:33,163`의 빈 `srcdata` | 루트 안 링크 따라가기 허용 |
| D-7 | 업로드는 4 MiB 원본 조각을 base64 JSON으로 보내고 임시 파일에서 원자적으로 옮긴다 | 사용자 답(Interview Q1) | 한 번 요청과 한도 |
| D-8 | DTO는 xm-api record, 변환기는 `xm-server`의 `rest/FileNodeDtos` 하나를 클라이언트도 쓴다 | 리더 결정: C12에서 타입과 함께 옮김 | 클라이언트 사본 |
| D-9 | 임시 메타 행 수 후속은 별도 SPEC | 사용자 답(Interview Q2) | C8b에 REQ 추가 |
| D-10 | 줄·행 수 1~10000, 열 수 ≤10000, 줄 위치 -1~9999, 행×열 ≤1,000,000칸, parse가 읽는 줄 ≤1 MiB; 열이 1만 개를 넘는 파일은 Run도 400 | 사용자 답(Interview Q4), 감사 N1과 보안 리뷰: `CXMDataFileReader.readRows`·`ExtractRunner` 선할당 | 값 변경, Run·create-metafile에서 열 수 검사 뺌 |
| D-13 | 업로드 임시 파일 이름은 `.xm-upload-<핸들>-<이름 SHA-256 앞 16바이트>.part`(71자 고정) | 감사 N6·N7: 긴 이름 500, 같은 이름 동시 업로드 섞임 | `.xm-upload-<이름>.part` |
| D-11 | 파일을 읽는 호출, 목록, 업로드는 LONG(10분), 나머지는 SHORT(30초) 타임아웃 | C8a D-6 | 값 변경 |
| D-12 | C8b를 나누지 않는다 | 리더 결정: REQ 12개, 클라이언트 쓰기 파일 3개 | 업로드를 C8c로 뗌 |

## Interview

- Q1: "내 컴퓨터" 탭에서 서버로 파일을 올릴 때 큰 파일은 어떻게 할까(REST 본문 한도 8 MiB)? → A: 4 MiB씩 나눠 보냄 (Recommended)
- Q2: 파일 노드 임시 메타가 머리 줄까지 행 수로 세는 문제(모델 노드 SPEC 후속)는? → A: 다음 작은 SPEC에서 (Recommended)
- Q3: 파일 추출 진행 창이 95%에서 닫혀 큰 파일이면 다음 노드가 먼저 시작될 수 있다 — 어떻게 할까? → A: 끝날 때까지 열어 둠 (Recommended)
- Q4: 감사가 찾은 큰 할당 우회를 막는 상한(열 수 1만, 줄 위치, 100만 칸, 줄 1 MiB)과 그 때문에 열이 1만 개 넘는 파일도 거절되는 동작을 SPEC에 넣을까? → A: 승인 (Recommended)

## Result

- 구현 head `d7b7d5dc196ef5dfbb151a51c340511ab074ac62`(base `8a5d26c`). 커밋: 골격 d858d1b·fae8c24, 레드 561f6d8, 구현 ca6e562·ce8ebc0·edc305c·18c6f22·3c36c21·57644c5·29089e8, 감사 후속 6b9a179(레드)·58eb28e, 보안 리뷰 후속 085036f(레드)·6acc292, rev 2 ac01866, 보강 d7b7d5d.
- 레드 증거: 561f6d8에서 서버 26개 중 24개, 클라이언트 신규 9개가 어서션 실패(컴파일 오류 없음). 6b9a179에서 32개 중 6개, 085036f에서 14개 중 3개가 기대한 이유로 실패.
- 검사(d7b7d5d): AC-1~AC-5 대상 테스트 exit 0, AC-6a·AC-6b 0줄, AC-7 `build --rerun-tasks` exit 0(xm-core 1, xm-server 232, xm-client 203, 실패·건너뜀 0), 골든·xm-core·xmlib·xmgraph diff 0, 직렬화 grep 일치 없음, 배포본 `timeout 15` → 124·남은 리스너 없음, `moai trailer-check main..HEAD` ok(17커밋), `git diff --check` 0.
- 변이: 구현 단계 8개 모두 잡힘. 감사 후속에서 뮤턴트 8개, 보안 리뷰 후속에서 4개를 넣었고 모두 잡힘. 델타 감사의 뮤턴트 16개 가운데 살아남은 1개(두 번째 읽기 루프 비우기)도 d7b7d5d에서 잡힘.
- 레거시와 미리 세기 비교: 2496건 차이 0, 샘플 12개 936건 거절 0.
- 감사: 전체 29089e8 PASS(막지 않는 지적 11), 델타 29089e8..6acc292 PASS(7), 델타 6acc292..d7b7d5d PASS(정보 2). N1~N4·N6·N7·N9는 고침, N8·N10은 Risks, N5·N11은 상위 Plan 18.
- AC-8 화면 확인(29089e8, 샘플을 넣은 앱 홈): 1~9번 모두 Pass. 첫 시도의 1번 Fail은 빈 앱 홈 `xmfiles`에 샘플이 없어서였음(샘플 복사 뒤 Pass). 7번 업로드와 표 미리보기 재확인(d7b7d5d 배포본): Pass.
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
