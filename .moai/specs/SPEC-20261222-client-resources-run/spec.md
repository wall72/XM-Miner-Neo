---
id: SPEC-20261222-client-resources-run
title: "클라이언트 리소스 클래스패스 이동, 앱 홈, run·installDist, make.bat 삭제, README·라이선스 고지"
status: completed
revision: 1
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "승인 (Recommended)", digest: "sha256:73fb746541a6050a2a2ed4bad733107169dfd53c48178c7a4b8ad1a5aec4bf29"}
parent: SPEC-20261222-java21-gradle-migration
---

# 클라이언트 리소스 클래스패스 이동, 앱 홈, run·installDist, make.bat 삭제, README·라이선스 고지

## Intent

Swing 데스크톱 앱이 Gradle에서 실제로 뜨고 동작하게 합니다. 지금은 이미지가 클래스패스 밖에 있어서 `XMMinerFrame.java:24`의 `new ImageIcon(null)`에서 NPE가 납니다. 번들 리소스(이미지 98개, 파일 대화상자 아이콘 16개, 라이브러리 메타 2개)를 `src/main/resources`로 옮기고, jar에서 동작하지 않는 `..`·작업 디렉터리 상대 경로를 클래스패스 이름으로 바꿉니다. 사용자 데이터는 앱 홈(기본 `~/.xmminer`, `-Dminerdir`로 변경)에 둡니다. `run`·`installDist`를 추가하고, `make.bat`을 지우고, README와 JFreeChart LGPL 고지를 씁니다. 마지막으로 사용자가 화면 체크리스트로 앱을 직접 확인합니다.

## Docs

README를 Gradle 기준으로 다시 씁니다: JDK 21, `./gradlew build`·`test`·`:xm-client:run`·`:xm-client:installDist`, 앱 홈 위치(`~/.xmminer`)와 바꾸는 방법, CSV를 둘 곳(`~/.xmminer/xmfiles`), 라이선스 고지 위치. MS-SQL 관련 줄은 C6에서 고칩니다. `.moai/project.yaml`의 빌드 명령(`make.bat`)은 머지 뒤 `/moai project`로 갱신합니다.

## Non-goals

- 역직렬화 허용 목록과 열기 실패 때 `m_graph.m_file` NPE(XMMinerFrame.java:1257-1267): 열기·저장 경로를 다시 짜는 C12에서 다룹니다.
- 없는 아이콘 `angel1.gif`(MessageBox 3곳): 지금도 빈 아이콘이고 예외가 없으므로 그대로 둡니다.
- 샘플 CSV 배포: 넣지 않습니다(사용자 답).
- UI 개편, 경고 정리, MS-SQL 제거(C6)

## Requirements

- REQ-1: 저장소는 `xmminer/xmclient/images`와 `filexscr`의 번들 리소스를 같은 패키지 경로로 `xm-client/src/main/resources` 아래에, `xmlibmeta` 2개를 `xm-core/src/main/resources/xmminer/xmlib/xmlibmeta`에 내용 변경 없이 담아야 한다(shall).
- REQ-2: `xm-client` 코드는 번들 이미지를 `..`나 작업 디렉터리 상대 경로 없이 클래스패스 절대 이름으로 읽어야 한다(shall).
- REQ-3: When 앱이 시작되면, `XMMiner.main`은 프레임을 만들기 전에 `minerdir`(시스템 속성, 없으면 사용자 홈 아래 `.xmminer` 폴더)를 정하고 그 아래 `xmminer/user`, `xmminer/xmlib/xmlibmeta`(번들 사본), `xmfiles`, `environment.properties` 중 없는 것만 만들어야 한다(shall).
- REQ-4 (REQ-3): IF 앱 홈을 만들거나 쓰지 못하면, THEN 앱은 경로와 원인을 알리고 프레임을 만들지 않은 채 0이 아닌 코드로 끝나야 한다(shall).
- REQ-5: When 파일 X노드가 프로젝트 정보를 받으면, `XMBXNodeFile.setProjectInfo`는 `environment.properties`를 `minerdir` 아래에서 읽어야 한다(shall).
- REQ-6 (REQ-5): IF 그 파일이 없거나 읽히지 않으면, THEN `setProjectInfo`는 작업 디렉터리 아래에 프로젝트 폴더를 만들지 않아야 한다(shall).
- REQ-7: `xm-client` 빌드는 main 클래스가 `xmminer.xmclient.XMMiner`인 `run`과 `installDist`를 제공하고, `run`은 `-PminerDir`를 `minerdir` 시스템 속성으로 넘겨야 한다(shall).
- REQ-8: When 작업자가 `./gradlew :xm-client:installDist`를 실행하면, 배포본은 `bin/` 시작 스크립트 2개, `lib/`의 모듈 jar 3개와 `jfreechart-1.5.6.jar`, `LICENSE`, `NOTICE`, `licenses/jfreechart-licence-LGPL.txt`를 담아야 한다(shall) · failure: none — 태스크가 실패하면 Gradle이 0이 아닌 코드로 끝나는 것이 기본 동작이다.
- REQ-9: `NOTICE`는 JFreeChart 1.5.6이 고치지 않은 LGPL 라이브러리라는 것, POM의 라이선스 이름과 URL, 소스 위치, jar 교체 방법을 적고, `licenses/`의 LGPL 원문은 업스트림 v1.5.6 `licence-LGPL.txt`와 바이트가 같아야 한다(shall).
- REQ-10: 저장소는 `make.bat`과 코드가 읽지 않는 레거시 파일 5개(`Thumbs.db`, `descript.ion`, `test.kwx`, `xmminer/user/this is a project dir.txt`, 루트 `environment.properties`)를 담지 않아야 한다(shall).
- REQ-11: `README.md`는 JDK 21, `./gradlew build`·`test`·`:xm-client:run`·`:xm-client:installDist`, 앱 홈(사용자 홈 아래 `.xmminer` 폴더), LGPL 고지 위치를 적고 `make.bat`을 언급하지 않아야 한다(shall).
- REQ-12: 기존 테스트와 골든 파일은 바뀌지 않고 통과해야 하며, `xm-server` 테스트는 xmlibmeta를 새 위치에서 읽어야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 `JAVA_HOME=$HOME/.sdkman/candidates/java/current`를 붙여 실행합니다. `<base>`는 `2b33be5b33fe543d64029cb43897ab570a90c960`, `<이동커밋>`은 `git mv`만 담은 커밋, `<S>`는 저장소 밖 스크래치 폴더입니다. 화면이 필요한 AC(AC-6, AC-7의 실행, AC-12)는 `DISPLAY`가 있어야 합니다.

- AC-1 (REQ-1): 116개가 R100으로 옮겨졌고 `xmminer/`가 비었다 · verify: `git diff -M --name-status --diff-filter=R <base>..<이동커밋> | grep -c '^R100'` → `116`, `git ls-files xmminer | wc -l` → `0`
- AC-2 (REQ-2): 이미지 이름 규칙을 지키고 모두 클래스패스에서 찾아진다 · verify: `./gradlew --no-daemon :xm-client:test --tests '*BundledResourceTest'` → exit 0(수정 전 레드 기록), `/usr/bin/grep -rnaE 'getResource\("\.\./|ImageIcon\("\./' xm-client/src/main/java | /usr/bin/grep -avE ':[0-9]+:\s*//' | wc -l` → `0`(주석 줄은 셈하지 않음: REQ-2는 코드가 읽는 경로에 대한 요구이고, `HeaderSetPanel`·`HeaderSelectPanel`·`ModifyPanel`·`FileSelectPanel`에 옛 경로가 주석으로만 남아 있음), installDist 뒤 `unzip -l xm-client/build/install/xm-client/lib/xm-client.jar | grep -cE 'xmminer/xmclient/(images|xmgraph/xmxnode/xmxnodefile/filexscr)/[^/]+\.(gif|jpg)$'` → `114`
- AC-3 (REQ-3): 앱 홈 레이아웃이 만들어지고 기존 파일을 덮어쓰지 않는다 · verify: `./gradlew --no-daemon :xm-client:test --tests '*XMAppHomeTest'` → exit 0(메타 사본이 번들과 바이트가 같고, env의 DIR0·DIR1이 절대 경로이며, 고쳐 둔 env가 두 번째 준비 뒤에도 그대로인지 확인)
- AC-4 (REQ-4): 앱 홈을 만들 수 없으면 실패한다 · verify: `--tests '*XMAppHomeTest.fails*'` → exit 0이고 실행된 테스트 1개 이상, 그리고 `<S>/afile`을 일반 파일로 만든 뒤 `env -u DISPLAY -u WAYLAND_DISPLAY -C <S> JAVA_OPTS=-Dminerdir=<S>/afile <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `1`(화면이 있으면 오류 대화상자가 클릭을 기다리므로 자동 검사는 화면 없이 돌리고, 대화상자는 AC-12의 (8)에서 확인)
- AC-5 (REQ-5, REQ-6): env 파일을 `minerdir`에서 읽고 작업 디렉터리를 더럽히지 않는다 · verify: `./gradlew --no-daemon :xm-server:test --rerun --tests '*XMBXNodeFileProjectInfoTest'` → exit 0(수정 전 레드 기록), 직후 `git status --porcelain --untracked-files=all -- xm-server | wc -l` → `0`
- AC-6 (REQ-7): `run`으로 앱이 예외 없이 뜬다 · verify: `timeout 90 ./gradlew --no-daemon -q :xm-client:run -PminerDir=<S>/h1 > <S>/run.log 2>&1; echo $?` → `124`, `grep -c Exception <S>/run.log` → `0`, `test -f <S>/h1/environment.properties`, 끝난 뒤 `pgrep -f xmminer.xmclient.XMMiner | wc -l` → `0`
- AC-7 (REQ-8): 배포본 레이아웃이 맞고 설치본이 뜬다 · verify: `./gradlew --no-daemon :xm-client:installDist` 뒤 `bin/xm-client bin/xm-client.bat lib/xm-client.jar lib/xm-server.jar lib/xm-core.jar lib/jfreechart-1.5.6.jar LICENSE NOTICE licenses/jfreechart-licence-LGPL.txt` 중 `xm-client/build/install/xm-client/` 아래에 없는 것 → `0`개, `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h2 timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client > <S>/inst.log 2>&1; echo $?` → `124`, `grep -c Exception <S>/inst.log` → `0`
- AC-8 (REQ-9): 고지 내용과 원문이 업스트림과 같다 · verify: `curl -sSfo <S>/lgpl.txt https://raw.githubusercontent.com/jfree/jfreechart/v1.5.6/licence-LGPL.txt && cmp <S>/lgpl.txt licenses/jfreechart-licence-LGPL.txt` → exit 0, `grep -cF` 로 `NOTICE`에서 `GNU Lesser General Public Licence`, `jfreechart-1.5.6.jar`, `https://github.com/jfree/jfreechart` 각각 → `1` 이상
- AC-9 (REQ-10): `make.bat`과 레거시 파일 5개가 없고, `make.bat` 삭제 커밋은 그 파일 하나만 지운다 · verify: `git ls-files make.bat environment.properties '*Thumbs.db' '*descript.ion' '*test.kwx' 'xmminer/user/*' | wc -l` → `0`, `git show --name-status --format= <make.bat 삭제커밋>` → `D	make.bat` 한 줄, `git grep -n 'make\.bat' HEAD -- . ':!.moai'; test $? -eq 1`
- AC-10 (REQ-11): README가 Gradle 기준이다 · verify: `README.md`에서 `JDK 21`, `./gradlew build`, `:xm-client:run`, `:xm-client:installDist`, `.xmminer`, `LGPL` 각각 `grep -cF` → `1` 이상, `grep -c 'make.bat' README.md` → `0`
- AC-11 (REQ-12): 전체 빌드가 통과하고 골든이 그대로다 · verify: `./gradlew --no-daemon build --rerun-tasks` → exit 0, `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden | wc -l` → `0`, 직후 `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`
- AC-12 (REQ-2, REQ-3, REQ-7): 사용자가 화면 체크리스트를 확인한다 · verify: 사용자가 `./gradlew :xm-client:run -PminerDir=<S>/check`로 앱을 띄워 다음 항목의 통과 여부를 알려 주고, 그 답을 Result에 기록한다 — (1) 스플래시와 메뉴·툴바 아이콘, (2) 파일 X노드를 추가하면 노드 아이콘, (3) 파일 X노드 대화상자의 폴더·문서 아이콘, `xmfiles`에 둔 CSV 목록, 미리보기 아이콘, (6) 프로젝트 저장 뒤 다시 열기, (7) Help > About 이미지, (8) `-PminerDir`를 일반 파일 경로로 주고 실행하면 경로가 든 오류 대화상자가 뜨고, 닫으면 앱이 끝남. 원래의 (4) 노드 대화상자 배너·C4.5 트리 아이콘과 (5) 차트 9종은 UI 영문화 SPEC(C5b)의 화면 확인으로 옮김(Interview Q7)

## Scope

- write: 이 SPEC, `.gitattributes`(`licenses/*.txt -whitespace` 한 줄: 업스트림과 바이트가 같아야 하는 LGPL 원문을 공백 검사에서 뺌), 상위 SPEC의 Plan 후속 작업 줄, `xm-client/build.gradle.kts`, `xm-server/build.gradle.kts`(`tasks.test`의 libmeta 경로 한 줄), `xm-client/src/main/resources/**`, `xm-core/src/main/resources/**`, `xmminer/**`(이동해 나가는 쪽과 삭제), `xm-client/src/main/java/xmminer/xmclient/{XMMiner,XMSplash,XMAppHome,XMMinerFrame}.java`(XMMinerFrame은 AC-12 결함 수정만), `xmgraph/xmxnode/xmxnodefile/XMXNodeFile.java`(임시 파일 위치만), `xmgraph/XMNode.java`, `xmgraph/xmmnode/xmmnodec45/{TreeDLG,XMMNodeC45DLG}.java`, `xmgraph/xmmnode/xmmnodeassociationrule/assoInputDialog.java`, `xmgraph/xmmnode/xmmnodesequencerule/seqInputDialog.java`, `xmgraph/xmmnode/xmmnodeneuralnetwork/XMMNodeNeuralDialog.java`, `xmgraph/xmmnode/xmmnoderegression/XMDialogEditMNodeRegression.java`, `xmgraph/xmxnode/xmxnodefile/filexscr/{FileSelectPanel,Dialog_Preview}.java`, `xmgraph/xmxnode/xmxnodefile/filextable/DirectoryTableModel.java`(FileSelectPanel·DirectoryTableModel은 AC-12 결함 수정 줄 포함)(모두 `xm-client/src/main/java/xmminer/xmclient/` 아래), `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile/XMBXNodeFile.java`, 테스트 `xm-client/src/test/java/xmminer/xmclient/{BundledResourceTest,XMAppHomeTest}.java`, `xm-server/src/test/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile/{XMBXNodeFileProjectInfoTest,XmTestProject}.java`(XmTestProject는 주석 한 줄), `make.bat`(삭제), `environment.properties`(삭제), `README.md`, `NOTICE`, `licenses/jfreechart-licence-LGPL.txt`
- read-only: `xmfiles/**`, 골든 파일, 그 밖의 `src/main`
- forbidden: 루트 `build.gradle.kts`, `settings.gradle.kts`, `gradle/**`, `.moai/project.yaml`, `.claude/**`
- 테스트와 AC는 사용자의 실제 앱 홈을 건드리지 않고 스크래치 경로만 씁니다.

## Plan

1. 이 SPEC과 앞 SPEC의 줄 번호 보정을 첫 문서 커밋으로 넣습니다.
2. 실패하는 테스트: `BundledResourceTest`(소스의 `.gif/.jpg/.png` 리터럴을 모아 `..`·`./` 금지, 클래스로더에서 찾아지는지 확인, `angel1.gif`만 허용 목록, 주석은 제외), `XMAppHomeTest`(컴파일 레드), `XMBXNodeFileProjectInfoTest`(`minerdir=@TempDir`, env를 지우면 작업 디렉터리에 폴더가 생기지 않음; 레드 단계에서 생긴 폴더는 finally에서 상대 경로로 지움). `xm-client` 테스트 JVM에 `xm.client.src.dir` 속성을 추가합니다.
3. 레거시 파일 5개를 `git rm`으로 지웁니다.
4. `git mv`만 담은 이동 커밋(116개, R100)과 `xm-server/build.gradle.kts`의 libmeta 경로 한 줄. 이 한 줄이 없으면 이 커밋에서 서버 테스트가 깨지므로 같은 커밋에 넣고 메시지에 적습니다.
5. 코드 경로 수정: `..` 상대 `getResource` 56줄과 작업 디렉터리 상대 `ImageIcon` 6줄을 클래스패스 절대 이름으로, 스플래시(`XMMiner.java:31`, `XMSplash.java:33`)를 `getResource`로. 새 `XMAppHome`(경로 결정, 없는 것만 만들기와 복사, 실패 시 경로가 든 예외)과 `XMMiner.main` 첫머리 호출(실패하면 stderr와, 화면이 있으면 대화상자로 알린 뒤 `System.exit(1)`). `XMBXNodeFile.java:55,66`을 `minerdir` 아래로, 읽기 실패 때 작업 디렉터리에 폴더를 만들지 않고 돌아가게. `XmTestProject.java:19` 주석.
6. 빌드·실행 설정: application 플러그인, `mainClass`, `run`의 `-PminerDir`, 배포본에 `LICENSE`·`NOTICE`·`licenses/`.
7. 라이선스 고지: `NOTICE`, 업스트림에서 받은 `licenses/jfreechart-licence-LGPL.txt`(원문을 직접 쓰지 않음, sha256을 커밋 메시지에 적음).
8. `make.bat` 삭제 커밋(그 파일 하나만).
9. README.
11. (AC-12 1차 확인 실패 뒤 추가, 사용자 승인 2026-12-23) 화면 결함을 테스트 먼저 고칩니다: 디렉터리 선택 때 `FileSelectPanel.java:511`의 `getLeadSelectionPath()` NPE → `getSelectionPath()`; 내 컴퓨터 창의 `C:` 고정(`:406`,`:408`)과 `DirectoryTableModel.java:24-26`의 null 목록, `:44`의 빈 폴더 예외; 저장 이름에 `.xmf`가 없으면 붙이고 쓰기 실패 때 오류 대화상자(`XMMinerFrame.java:1275-1314`); About 창은 `setLocationRelativeTo`(`XMMinerFrame.java:1557-1563`); `xmxnodefile.tmp`를 작업 디렉터리 대신 앱 홈 아래에(`XMXNodeFile.java:153,169,174`). 바뀐 부분을 다시 감사하고 사용자가 AC-12를 다시 확인합니다. 한글 깨짐(폰트 없음)은 UI 영문화 SPEC(C5b)에서 다룹니다.
10. AC-1~AC-11을 실행하고 Result를 적은 뒤, 사용자에게 AC-12 체크리스트를 드립니다. 답을 받으면 Result에 기록하고, 화면에서 나온 결함은 상위 SPEC 후속 작업으로 넘깁니다.

## Risks

- 화면 AC는 WSLg가 있어야 돌아갑니다. 감사 환경에 화면이 없으면 미실행으로 기록합니다.
- `timeout`으로 앱을 끊을 때 JVM이 남을 수 있습니다. `pgrep`으로 확인하고, 남으면 그 PID만 종료합니다.
- `..` 경로 문제는 디렉터리 클래스패스(`run`)에서는 보이지 않으므로, 이름 규칙 테스트와 jar 검사가 필요합니다.
- LGPL 원문을 받으려면 네트워크가 필요합니다. 법적 해석은 하지 않고 업스트림 문장과 파일을 그대로 옮깁니다.
- 사용자가 앱을 처음 실행하면 실제 홈에 `~/.xmminer`가 생깁니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 사용자 데이터의 기본 위치는 `~/.xmminer`이고 `-Dminerdir`로 바꿀 수 있다 | 사용자 답(Interview Q1) | 기본값을 바꾼다 |
| D-2 | 코드가 읽지 않는 레거시 파일 5개는 git에서 지운다 | 사용자 답(Interview Q2) | 이력에서 되살린다 |
| D-3 | 사용자의 화면 체크리스트 확인(AC-12)을 완료 조건에 넣는다 | 사용자 답(Interview Q3) | AC-12를 미확인으로 남긴다 |
| D-4 | 샘플 CSV는 배포본에 넣지 않는다 | 사용자 답(Interview Q4) | 배포본에 넣고 첫 실행 때 복사한다 |
| D-5 | 번들 리소스는 `src/main/resources`에 같은 패키지 경로로 두고 클래스패스 절대 이름으로 읽는다 | 리더 결정: `..`가 든 이름은 jar에서 null이 됨(프로브로 확인) | 디렉터리 클래스패스를 쓴다 |
| D-6 | 기본 앱 홈은 시작 스크립트가 아니라 Java 코드(`XMAppHome`)에서 정한다 | 리더 결정: sh와 bat에서 사용자 홈을 같은 식으로 가리킬 수 없다 | `applicationDefaultJvmArgs`로 옮긴다 |
| D-7 | `angel1.gif`는 그대로 두고, `m_graph.m_file` NPE는 C12로 미룬다 | 리더 결정: 앞의 것은 지금도 예외가 없고, 뒤의 것은 열기 경로를 다시 짜는 단계에서 고친다 | C5에서 고친다 |

## Interview

- Q1: 사용자 데이터(프로젝트, 작업 파일, 설정)를 기본으로 어디에 둘까? → A: ~/.xmminer (Recommended)
- Q2: 코드가 읽지 않는 레거시 파일 5개를 어떻게 할까? → A: git에서 삭제 (Recommended)
- Q3: 화면 체크리스트 확인을 C5 완료 조건에 넣을까? → A: 넣는다 (Recommended)
- Q4: 샘플 CSV 12개를 배포본에 넣을까? → A: 넣지 않음 (Recommended)
- Q6: AC-12 결함 수정을 위해 XMMinerFrame·XMXNodeFile과 FileSelectPanel·DirectoryTableModel의 다른 줄을 범위에 넣을까? → A: 범위 추가 승인 (Recommended)
- Q7: 화면 재확인에서 (4)·(5)는 한글이 깨져 노드를 설정할 수 없어 확인하지 못했고 About 등 창 위치는 WSLg 배치 탓으로 보인다. 어떻게 진행할까? → A: C5 머지, 나머지는 C5b에서 (Recommended)
- Q5: 승인 뒤 고친 AC-2·AC-4 검사 명령, 범위(`.gitattributes`), AC-12 문구(8항목)를 승인할까? → A: 수정 승인 (Recommended)

## Result

검증 기준: 브랜치 `spec/client-resources-run-20261222`, head `6d8bad7827eeedfc53ed8a8cdd4a95020754231f`(AC-1~AC-11은 `2b034e0`·`69ce3cd`에서 측정, Plan 11 뒤 재감사에서 전체 빌드 88개 통과와 AC-2 grep을 다시 확인), 기준선 `2b33be5b33fe543d64029cb43897ab570a90c960`, 2026-12-22 구현 에이전트가 `2b034e0`에서 AC-1~AC-11을 실행하고, 상위 세션이 `69ce3cd`에서 AC-4(화면 없는 형태), `moai check affected main..HEAD`(diff_check 0; 프로필에 `checks`가 없어 결과는 `not_run`, Java 테스트는 Gradle로 따로 실행), `moai trailer-check`(커밋 13개)를 다시 실행했습니다. 커밋: `f0b54f5` SPEC, `3c3fb86` AC-2 verify가 주석 줄을 세지 않게 보정, `82e1c4c` 실패하는 테스트, `22eba2e` 레거시 파일 5개 삭제, `81ed23e` `git mv` 116개(R100)와 xm-server libmeta 경로 한 줄(`<이동커밋>`), `21b72eb` 이미지 경로 62줄·스플래시·`XMAppHome`·`XMMiner.main`, `0360c80` `XMBXNodeFile`의 env 위치와 `XmTestProject` 주석, `fd21260` 고친 줄의 들여쓰기만 정리, `f36e501` application 플러그인·`run`·`installDist`, `5b01e94` `NOTICE`와 LGPL 원문(sha256 `a190dc9c8043755d90f8b0a75fa66b9e42d4af4c980bf5ddc633f0124db3cee7`), `235b808` `make.bat` 삭제, `2b034e0` README, `69ce3cd` `.gitattributes`의 `licenses/*.txt -whitespace`와 AC-4 verify를 화면 없이 실행하도록 보정.

- AC-1: met — R100 `116`개, `git ls-files xmminer` `0`개
- AC-2: met — `BundledResourceTest` 테스트 4개 통과(수정 전 레드: `..`·`./` 이름), 주석이 아닌 줄의 grep `0`개, jar의 이미지 항목 `114`개
- AC-3: met — `XMAppHomeTest` 테스트 6개 통과
- AC-4: met — `fails*` 테스트 2개 실행, 모두 통과. `minerdir`를 일반 파일로 준 설치본을 화면 없이 실행하면 exit `1`이고 stderr에 그 경로가 나오며 파일 내용은 그대로입니다. 화면이 있으면 오류 대화상자가 클릭을 기다립니다(AC-12의 (8)에서 확인).
- AC-5: met — `XMBXNodeFileProjectInfoTest` 테스트 2개 통과(수정 전 레드: 작업 디렉터리에 프로젝트 폴더가 생김), `git status -- xm-server` `0`줄
- AC-6: met — `timeout 90`으로 `run` → `124`, Exception 줄 `0`개, `environment.properties` 생성, 남은 프로세스 `0`개
- AC-7: met — `installDist` exit 0, 경로 9개 중 없는 것 `0`개, 설치본 `timeout 15` → `124`, Exception `0`개, 남은 프로세스 `0`개, DIR0·DIR1은 절대 경로
- AC-8: met — 업스트림 `licence-LGPL.txt`와 `cmp` exit 0, `NOTICE`의 세 문자열 각각 `1`·`2`·`1`개. 저장소 `LICENSE`는 MIT입니다.
- AC-9: met — `make.bat`과 레거시 파일 5개 없음, `make.bat` 삭제 커밋은 `D	make.bat` 한 줄만 담음, `.moai` 밖에 `make.bat` 언급 없음
- AC-10: met — README에서 `JDK 21` `1`개, `./gradlew build` `1`개, `:xm-client:run` `2`개, `:xm-client:installDist` `2`개, `.xmminer` `5`개, `LGPL` `1`개, `make.bat` `0`개
- AC-11: met — `build --rerun-tasks` exit 0, 테스트 74개, 실패·오류·건너뜀 `0`개, 골든 diff `0`개, 작업 트리 깨끗함
- AC-12: met — 2026-12-23 사용자 재확인(head `6d8bad7`, `:xm-client:run`): (1) 통과, (2) 통과, (3) 통과 — 서버 폴더를 클릭하면 CSV 목록이 나옴(한글이 보이지 않아 노드 설정을 끝까지 하지는 못함), (6) 통과 — `test`로 저장하면 `test.xmf`가 생기고 다시 열림, (7) About 이미지 표시(창은 왼쪽 위에 뜨며, 모든 메시지 창과 대화상자가 그렇게 떠서 WSLg 창 배치 탓으로 봄), (8) 통과. 1차 확인(head `6abc1cc`)에서는 (3)·(6)·(7 위치)가 실패해 Plan 11로 고쳤습니다(`70cf35f`~`6d8bad7`, 재감사 PASS). (4)·(5)는 C5b로 옮겼습니다: 2차 확인에서 회귀·데이터 노드는 'Data was not prepared', 분할 노드는 'Data Node' 메시지가 나오고, 연관·순차·신경망·샘플링·열 선택·질의 대화상자는 뜨지 않았으며, C4.5는 레이아웃이 깨졌습니다. 앞 노드를 설정하지 못한 탓인지 예외인지는 C5b에서 확인합니다.
- 참고(AC 아님): TDD 레드를 기록했습니다. `BundledResourceTest`와 `XMBXNodeFileProjectInfoTest`는 EXPECTED_RED, `XMAppHomeTest`는 컴파일 레드입니다.
- 참고(AC 아님): LGPL 원문은 업스트림에서부터 줄 끝 공백과 빈 마지막 줄이 있습니다. 파일이 바이트 단위로 같아야 하므로 `.gitattributes`에서 `licenses/*.txt`의 공백 검사를 껐습니다.
- 참고(AC 아님): 작업 중에 실제 사용자 홈의 `.xmminer`는 만들어지지 않았습니다(작업 전후로 확인).
- 참고(AC 아님): `XMMinerLoadTest.java:15` 주석("XMMinerFrame cannot be built because image resources are missing (C5)")은 이제 맞지 않습니다.
- 참고(AC 아님): 상대 경로 `-PminerDir`는 xm-client 폴더(JavaExec의 workingDir) 기준으로 풀립니다. README와 AC는 절대 경로를 씁니다.
- 참고(AC 아님): `.moai/project.yaml`의 build_command가 아직 `make.bat`입니다. 머지 뒤 리더가 `/moai project`로 갱신합니다.
- 참고(AC 아님): `HeaderSetPanel`, `HeaderSelectPanel`, `ModifyPanel`, `FileSelectPanel`에 예전 `./xmminer/…` 경로가 주석으로 남아 있습니다(코드 아님).
- 참고(AC 아님): 감사(head `fa31461`, PASS) 비차단 지적 N1·N2를 `11c34de`(실패하는 테스트)·`0769e32`(수정)에서 고쳤습니다. `environment.properties`를 ISO-8859-1과 `\uXXXX` 이스케이프로 써서, 한글이 든 앱 홈 경로도 레거시 `Properties.load(InputStream)`이 그대로 읽습니다(수정 전 레드: DIR0이 깨져서 읽힘). 생성은 `CREATE_NEW`로 원자적으로 합니다. 전체 빌드는 테스트 75개, 실패 0입니다.
- 참고(AC 아님): 재감사(`fa31461..6abc1cc`, PASS) 비차단 — N-A POSIX 폴더 이름의 `\`가 `/`로 바뀜(기존 동작), N-B `CREATE_NEW`를 고정하는 테스트 없음, N-C 검증 기준 head가 `69ce3cd`로 남아 있음.
