---
id: SPEC-20261223-file-data-encoding
title: "파일 X노드 다국어 데이터 인코딩(UTF-8·CP949 자동 판별, BOM)과 파일 설정 화면 예외 3개"
status: completed
revision: 1
created: 2026-12-23
approval: {by: user, at: 2026-12-23, basis: "승인 (Recommended)", digest: "sha256:db93d093ba2e905df8562b9cc286258879d3ccf887ba6791b5e30c63dc84f59b"}
parent: SPEC-20261222-java21-gradle-migration
---

# 파일 X노드 다국어 데이터 인코딩(UTF-8·CP949 자동 판별, BOM)과 파일 설정 화면 예외 3개

## Intent

Java 21의 기본 문자 집합은 UTF-8입니다(JEP 400). 레거시 한국어 Windows는 MS949였습니다. 그래서 파일 X노드에서 한글 데이터가 세 곳에서 깨집니다.

- CP949 원본 CSV를 UTF-8로 풀어서 U+FFFD가 생깁니다. 추출 결과도 `ȫ�浿`처럼 손실됩니다.
- `CXMDataFileReader`(`CXMDataFileReader.java:69-89`)가 바이트 인덱스로 문자열을 `substring`합니다. 한글 헤더가 있으면 `StringIndexOutOfBoundsException`이 나서 열 정보가 null이 됩니다.
- 미리보기가 서버는 KSC5601(`PointAccessFileReader.java:42,58`), 이전 페이지(`:79`)와 클라이언트 사본(`xmscrutil/PointAccessFileReader.java:41,49,65`)은 Latin-1로 고정되어 있습니다.

안쪽 형식(.data, .cidx, .meta, .udat)은 지금도 기본 UTF-8로 쓰고 읽어서 앞뒤가 맞습니다.

C5b 화면 확인 로그에서 찾은 파일 설정 화면 예외 3개도 고칩니다(C5b Interview Q7).

- `HeaderSelectPanel.java:487-488`: 줄을 고르지 않고 주석 줄 지정을 누르면 `index[-1]`
- `ModifyPanel.java:468`: 원인은 `Dialog_HeaderSelect.java:78`. 입력 검사 전에 `OK`를 넣어서, 검사 실패 뒤 취소하면 `[OK, CANCEL]`이 남고 `get(2)`에서 예외가 납니다. 라디오 버튼 플래그가 `mouseClicked`에서만 바뀌어 WSLg에서 자주 검사에 실패합니다.
- `CXMDataFileReader.java:53`: 구분자를 고르기 전의 열 수 `-1`(`XMXNodeFile.java:40`)로 `new String[10][-1]`

## Docs

README에 CSV 원본 인코딩 규칙을 적습니다: UTF-8 또는 CP949를 자동 판별하고, UTF-8 BOM은 버립니다.

## Non-goals

- 레거시 Windows에서 MS949로 쓴 프로젝트 파일(meta·data) 읽기: 상위 SPEC의 Non-goal(예전 버전 프로젝트 파일 호환)입니다.
- 대화상자 안의 한글 문구 영문화: C5b D-2·D-13대로 보류합니다. 기존 한글 오류 `대상 파일이나 구분자를 을 선택해 주십시오.`도 그대로 둡니다.
- 안쪽 형식 전체(약 87개 파일)에 `StandardCharsets.UTF_8` 명시: 이번에 고치는 줄에서만 명시합니다(D-3).
- DB X노드의 `CXMConvertType.java:63-82` `KSC5601` 변환: C6·C11에서 다룹니다.
- cidx의 줄당 16383바이트 한도(`ExtractRunner.java:386-388`): UTF-8 한글은 3바이트라 레거시보다 빨리 닿습니다. 후속 작업으로 기록합니다.
- `HeaderSetPanel.java:447-450`, `HeaderSelectPanel.java:425-428`의 실행되지 않는 else 분기

## Requirements

- REQ-1: When 파일 X노드가 원본 CSV를 열면(열 수 계산, 헤더·샘플 표, 미리보기, 추출), 원본 전체가 올바른 UTF-8이면 UTF-8로, 아니면 CP949로 풀어야 한다(shall).
- REQ-2 (REQ-1): IF 원본이 CP949로도 올바르게 풀리지 않으면, THEN 파일 X노드는 풀 수 없는 바이트를 U+FFFD로 바꾸고 stderr에 원본 경로와 경고를 한 줄 남겨야 한다(shall).
- REQ-3: 파일 X노드는 원본 첫 줄 앞의 UTF-8 BOM을 데이터로 다루지 않아야 한다(shall).
- REQ-4: `CXMDataFileReader`는 구분자를 문자 단위로 찾아, 열 값을 원본 문자 그대로(빈 값은 `""`) 돌려줘야 한다(shall).
- REQ-5: 파일 X노드가 추출한 arc의 `.data`·`.meta`는 UTF-8로 써야 하고, 그 arc를 읽은 값과 그 arc로 학습한 연관·순차 규칙 결과의 항목 값은 원본 한글과 같아야 한다(shall).
- REQ-6: 서버와 클라이언트의 `PointAccessFileReader`는 다음·이전 미리보기 줄을 REQ-1과 같은 판별 결과로 풀어야 한다(shall).
- REQ-7: When 열 수가 1보다 작은 상태에서 `XMBXNodeFile.getRows`가 불리면, 배열을 만들지 않고 영문 메시지(`getMessage()`로도 읽힘)를 담은 `FaultDataException`을 던져야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-8: When 사용자가 줄을 고르지 않고 주석 줄 지정을 누르면, `HeaderSelectPanel`은 예외 없이 `ignoreLinePointer`와 표시 칸을 그대로 둬야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-9: When 헤더 선택 대화상자의 확인이 입력 검사에서 거부되면, `Dialog_HeaderSelect`는 결과 목록에 아무 값도 남기지 않아야 한다(shall) · failure: none — 이 요구 자체가 실패 경로다.
- REQ-10: `HeaderSelectPanel`은 헤더 파일·구분자 라디오 버튼이 어떤 방식으로 선택되어도(마우스, 키보드, `doClick`) 선택 상태 플래그를 바꿔야 한다(shall).
- REQ-11: `README.md`는 CSV 원본 인코딩 규칙(UTF-8 또는 CP949 자동 판별, BOM 무시)을 적어야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `JAVA_HOME=$HOME/.sdkman/candidates/java/current ./gradlew --no-daemon`, `<base>`는 `6b66219ebf983179eb35f048a3c5fece3d73ee2f`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 `@TempDir`와 `XmTestProject`만 쓰고 실제 앱 홈은 건드리지 않습니다. 한글 UTF-8·CP949 파일은 테스트 안에서 `getBytes(UTF_8)`·`getBytes(Charset.forName("MS949"))`로 만듭니다.

- AC-1 (REQ-1, REQ-2, REQ-3): 원본 판별과 BOM이 맞다 · verify: `$G :xm-server:test --tests '*FileXNodeMultilingualTest'` → exit 0. 케이스: UTF-8 헤더 없음(이미 그린, 특성화로 고정), UTF-8 한글 헤더, CP949 데이터, CP949 한글 헤더, BOM과 한글 헤더(첫 열 이름에 U+FEFF 없음), BOM과 헤더 없음 첫 열 INTEGER(`.err` 크기 0), 64KB 넘는 ASCII 뒤 CP949 한 줄, 깨진 바이트(stderr 경고). 그린 특성화 1개 밖의 케이스는 수정 전 레드를 기록
- AC-2 (REQ-4): 문자 단위로 나눈다 · verify: `$G :xm-server:test --tests '*CXMDataFileReaderTest'` → exit 0(첫·가운데·끝 열 한글, 빈 값, 여러 글자 구분자 `||`; 수정 전 레드 SIOOBE 기록)
- AC-3 (REQ-5): arc와 규칙 결과가 원본 한글을 지킨다 · verify: `$G :xm-server:test --tests '*FileXNodeMultilingualTest' --tests '*MultilingualDownstreamTest'` → exit 0(`.data` 바이트가 UTF-8 인코딩과 같음, arc를 다시 읽은 값이 원본과 같음, 한글 항목을 넣은 연관·순차 규칙 결과에 원래 한글이 나옴). 하위 노드 테스트가 레드면 멈추고 사용자 결정을 받음
- AC-4 (REQ-6): 미리보기가 판별 결과로 풀린다 · verify: `$G :xm-server:test --tests '*xmfileio.PointAccessFileReaderTest'` → exit 0, `$G :xm-client:test --tests '*xmscrutil.PointAccessFileReaderTest'` → exit 0(UTF-8·CP949 각각 next와 previous; 수정 전 레드 기록)
- AC-5 (REQ-7): 열 수가 없으면 영문 예외를 던진다 · verify: `$G :xm-server:test --tests '*XMBXNodeFileGetRowsTest'` → exit 0(수정 전 레드 `NegativeArraySizeException: -1` 기록)
- AC-6 (REQ-8, REQ-10): 빈 선택과 라디오 선택 · verify: `$G :xm-client:test --tests '*HeaderSelectPanelTest'` → exit 0(빈 선택 주석 지정이 값을 유지, 수정 전 레드 AIOOBE -1; `doClick()` 뒤 플래그 true, 수정 전 레드 false)
- AC-7 (REQ-9): 검사 실패가 값을 남기지 않는다 · verify: `$G :xm-client:test --tests '*DialogHeaderSelectOkTest'` → exit 0(검사 실패 뒤 목록이 비고, 이어서 올바른 확인을 하면 `[OK, DELIMITER, ","]`; 동작이 같은 이음새를 테스트 커밋에 함께 넣어 수정 전 어서션 레드 기록)
- AC-8 (REQ-11): README가 규칙을 적는다 · verify: `grep -cF 'CP949' README.md` → `1` 이상, `grep -cF 'BOM' README.md` → `1` 이상
- AC-9 (REQ-1, REQ-4, REQ-5): 전체 빌드가 통과하고 골든 파일이 그대로다 · verify: `$G build --rerun-tasks` → exit 0, `git diff --name-only <base>..HEAD -- xm-server/src/test/resources/golden xmfiles | wc -l` → `0`, `git status --porcelain --untracked-files=all -- . ':(exclude).claude' ':(exclude).moai/manifests/claude-settings.json' | wc -l` → `0`
- AC-10 (REQ-1, REQ-6, REQ-7, REQ-8, REQ-9): 사용자가 화면을 확인한다 · verify: 준비 `mkdir -p <S>/check/xmfiles`, `printf '이름,나이,도시\n홍길동,30,서울\n' > <S>/check/xmfiles/ko-utf8.csv`, `iconv -f UTF-8 -t CP949 <S>/check/xmfiles/ko-utf8.csv > <S>/check/xmfiles/ko-cp949.csv`, `$G :xm-client:run -PminerDir=<S>/check`. 사용자가 다음 항목의 통과 여부를 알려 주고, 그 답을 Result에 기록한다 — (1) 두 파일의 미리보기가 한글로 보임, (2) 헤더 선택 표의 열 이름이 한글, (3) 줄을 고르지 않고 주석 지정을 눌러도 콘솔에 예외가 없음, (4) 구분자를 고르지 않고 확인 → 취소해도 예외가 없음, (5) 구분자 전에 열 정보 설정을 눌러도 `NegativeArraySizeException`이 없음, (6) 추출 뒤 V노드 표가 한글

## Scope

- write: 이 SPEC, 상위 SPEC의 Plan 18 줄, `README.md`, `xm-server/src/main/java/xmminer/xmserver/xmgraph/xmxnode/xmxnodefile/` 아래의 `xmfileio/{CXMDataFileReader,PointAccessFileReader,SourceCharset}.java`(`SourceCharset`은 새 파일), `filex/ExtractRunner.java`, `XMBXNodeFile.java`, `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/` 아래의 `xmscrutil/PointAccessFileReader.java`, `filexscr/{HeaderSelectPanel,Dialog_HeaderSelect}.java`, `xm-server/src/test/java/xmminer/xmserver/{characterization,xmgraph/xmxnode/xmxnodefile}/**`, `xm-client/src/test/java/xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/**`
- read-only: `xm-core/**`, 그 밖의 `xm-server/**`·`xm-client/**`, `XmTestProject.java`, 골든 파일, `xmfiles/**`, `ModifyPanel.java`, `HeaderSetPanel.java`
- forbidden: 루트 `build.gradle.kts`, `settings.gradle.kts`, `xm-*/build.gradle.kts`, `gradle/**`, `.moai/project.yaml`, `.claude/**`

## Plan

1. 이 SPEC과 상위 SPEC Plan 18 보정(B3의 `-1`은 열 수, 미리보기 `:79`와 클라이언트 사본, 파일·데이터 경로에 writeBytes 없음)을 문서 커밋으로 넣습니다.
2. 실패하는 테스트를 커밋합니다: AC-1~AC-7의 테스트와, 동작이 같은 이음새(`Dialog_HeaderSelect`의 결과 목록 채우기를 정적 메서드로). 각 레드를 기록합니다. 하위 노드 테스트(AC-3)는 그린이 예상됩니다.
3. `SourceCharset`을 만듭니다: 파일 전체를 엄격한 UTF-8(`CodingErrorAction.REPORT`)로 검사하고, 실패하면 `MS949`; BOM 건너뛰기; 판독기 열기; `RandomAccessFile` 줄 다시 풀기(`getBytes(ISO_8859_1)` → 판별 문자 집합); CP949로도 깨지면 stderr 경고.
4. `CXMDataFileReader.java:15-124`: `FileReader` 두 곳(`:25`, `:61`)을 `SourceCharset`으로 바꾸고, 바이트 루프(`:31-36`, `:69-89`, `:107-124`)를 `String.indexOf(delimiter, from)` 루프로 바꿉니다.
5. `ExtractRunner.java:123-124`를 `SourceCharset`으로 열고, `:139`를 `line.getBytes(StandardCharsets.UTF_8)`로 바꿉니다. `\n` 바이트를 세는 `calculateNumberOfLines`(`:46-73`)는 그대로 둡니다.
6. 서버 `PointAccessFileReader.java:42,58,79`, 클라이언트 사본 `:41,49,65`를 바꿉니다. 클라이언트는 `xm-server`에 의존하므로 서버 도우미를 씁니다.
7. `XMBXNodeFile.java:512-519`에 열 수 확인을 넣고 `new FaultDataException(msg, msg)`를 던집니다.
8. `HeaderSelectPanel.java:487-489`는 빈 선택이면 돌아가고, `:107-125`의 MouseListener를 ActionListener로 바꿉니다.
9. `Dialog_HeaderSelect.java:76-91`은 검사를 통과한 뒤에만 `OK`·종류·값을 넣습니다.
10. README에 한 줄을 씁니다.
11. AC-1~AC-9를 실행하고 Result를 적은 뒤, 사용자에게 AC-10 체크리스트를 드립니다.

## Risks

- 파일 전체 판별은 원본을 한 번 더 읽습니다. 미리보기는 페이지마다 다시 엽니다.
- CP949 한글 텍스트가 우연히 올바른 UTF-8일 가능성은 매우 낮지만 0은 아닙니다.
- `MS949`는 `jdk.charsets` 모듈에 있습니다. jlink 런타임으로 바꾸면 이 모듈을 넣어야 합니다.
- 안쪽 형식은 기본 UTF-8에 기댑니다. `-Dfile.encoding=COMPAT`로 실행하면 깨집니다.
- 파일·데이터 경로에 writeBytes가 없다는 결론은 텍스트 검색으로 얻은 것입니다. AC-3이 실행으로 확인합니다.
- 여러 글자 구분자에서 레거시 비교(`CXMDataFileReader.java:117-124`)는 줄 끝을 넘어 읽을 수 있었습니다. 문자 단위로 바꾸면 이 동작이 사라집니다. 한 글자 구분자의 ASCII 결과는 같습니다. 여러 글자 구분자(예: `||`)에서는 헤더·샘플 표가 겹치지 않게 나누고 추출(`ExtractRunner.java:148,170`)은 예전처럼 나눠서, 미리보기 값(`b`)과 arc 값(`|b`)이 다를 수 있습니다. 추출 결과는 레거시와 같으며, 두 쪽을 맞추는 일은 후속 작업입니다(감사 F-1).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 원본 전체가 올바른 UTF-8이면 UTF-8, 아니면 CP949로 읽는다 | 사용자 답(Interview Q1) | UTF-8만 받는다 |
| D-2 | UTF-8 BOM은 버린다 | 사용자 답(Interview Q2) | 데이터로 둔다 |
| D-3 | 안쪽 형식은 JDK 21 기본 UTF-8에 맡기고, 고치는 줄에서만 UTF-8을 명시한다 | 리더 결정: 기본값이 이미 UTF-8이고 레거시 프로젝트 파일 호환은 Non-goal | 경로 전체에 명시한다 |
| D-4 | 판별은 파일 전체를 검사한다 | 리더 결정: ASCII 앞부분 뒤에 섞인 CP949를 놓치지 않음 | 앞 64KB만 검사한다 |
| D-5 | 열 수가 없을 때 화면은 지금처럼 빈 표로 두고 예외만 없앤다 | 사용자 답(Interview Q3) | 안내 팝업을 띄운다 |
| D-6 | 한글 하위 노드 확인은 연관·순차 규칙까지 한다 | 사용자 답(Interview Q4) | arc 왕복만 본다 |
| D-7 | 라디오 버튼 플래그는 ActionListener로 바꾼다 | 리더 결정: 키보드 선택과 움직이며 누른 클릭도 반영 | MouseListener로 되돌린다 |
| D-8 | 새 문구는 영문 리터럴로 쓴다 | C5b D-4 관례 | 리소스 번들 키로 옮긴다 |

## Interview

- Q1: 원본 CSV가 CP949일 때 어떻게 할까? → A: 자동 판별 (Recommended)
- Q2: UTF-8 BOM은 어떻게 할까? → A: 버림 (Recommended)
- Q3: 구분자나 헤더를 고르기 전에 열 정보 설정을 누르면 화면에서 어떻게 보일까? → A: 예외만 없앰 (Recommended)
- Q4: 한글 데이터가 하위 노드까지 깨지지 않는지 어디까지 테스트할까? → A: 연관·순차 규칙까지 (Recommended)

## Result

검증 기준: 브랜치 `spec/file-data-encoding-20261223`, head `13e78068b82f7f1e2d459c9504bb37eb398936bd`, 기준선 `6b66219ebf983179eb35f048a3c5fece3d73ee2f`, 2026-12-23 구현 에이전트가 AC-1~AC-9를 실행했습니다. 커밋: `beba673` 실패하는 테스트와 동작이 같은 이음새(`Dialog_HeaderSelect.addOkValues`), `bf9f3ef` `SourceCharset`, `96e9082` `CXMDataFileReader`, `3c3bfd6` 추출, `e319c85` 미리보기(서버·클라이언트), `9c5c6d8` `getRows` 열 수 확인, `f6d5055` 들여쓰기, `d6d0b01` 헤더 선택 패널, `71c0028` 헤더 선택 확인, `13e7806` README.

- AC-1: met — `FileXNodeMultilingualTest` 8개 통과(수정 전 레드 7개: 한글 헤더 3케이스는 `parcing`의 SIOOBE 뒤 `columnInfo` null로 NPE, CP949 데이터 `ȫ�浿`, BOM 첫 열 오류 행 19, 64KB 뒤 CP949, 깨진 바이트; UTF-8 헤더 없음 1개는 특성화로 그린).
- AC-2: met — `CXMDataFileReaderTest` 4개 통과(수정 전 레드 4개 모두 SIOOBE).
- AC-3: met — `FileXNodeMultilingualTest` 8개와 `MultilingualDownstreamTest` 2개 통과. 연관·순차 하위 노드 테스트는 수정 전에도 그린이었습니다(예상대로, 하위 노드의 `writeBytes`가 한글을 깨지 않음을 실행으로 확인). `.data`의 UTF-8 바이트 검사는 CP949 케이스에서 수정 전 레드였습니다.
- AC-4: met — 서버 `PointAccessFileReaderTest` 3개(BOM 미리보기 1개 추가), 클라이언트 2개 통과(수정 전 레드: 서버 UTF-8 깨짐·CP949 `똠` 깨짐·BOM, 클라이언트 Latin-1).
- AC-5: met — `XMBXNodeFileGetRowsTest` 4개 통과(수정 전 레드 3개: `NegativeArraySizeException`, 열 수 0에서 예외 없음; 열 수 1 경계는 그린). 메시지는 `Select a delimiter or a header file first.`이고 `getMessage()`로 읽힙니다.
- AC-6: met — `HeaderSelectPanelTest` 4개 통과(수정 전 레드: AIOOBE -1, `doClick()` 뒤 플래그 false 2개).
- AC-7: met — `DialogHeaderSelectOkTest` 3개 통과(수정 전 레드: `[OK]`, `[OK, OK, DELIMITER, ,]`).
- AC-8: met — README의 `CP949` 1, `BOM` 1(`README.md:45`).
- AC-9: met — `build --rerun-tasks` exit 0(테스트: core 1, server 58, client 110, 실패 0), 골든·`xmfiles` diff 0, 작업 트리 깨끗함, `git diff --check` 0.
- 감사 뒤 보강(2026-12-23, `f5e0cbd`, 테스트만): 전체 감사 F-2에 따라 판별 버퍼 경계·잘린 UTF-8·빈 파일·BOM만 있는 파일·끝 줄바꿈 없음(`SourceCharsetTest` 5개), 파일 끝 미리보기 2개와 CP949 CRLF 미리보기(`PointAccessFileReaderTest` +3), 끝 줄바꿈 없음과 빈 구분자 `IllegalArgumentException`(`CXMDataFileReaderTest` +2)을 고정했습니다. 구현 에이전트가 변이 8개를 스크래치 워크트리에서 돌려 모두 잡았다고 보고했습니다(로그는 커밋하지 않음). 증분 감사가 그중 2개(파일 끝 `Arrays.copyOf` 제거, 덩어리별 엄격 디코딩)를 다시 돌려 잡힘을 확인했습니다. `build --rerun-tasks` exit 0(core 1, server 68, client 110, 실패 0).
- AC-10: met — 사용자 화면 확인(2026-12-23, head `1d3f15d`): `ko-utf8.csv`·`ko-cp949.csv`·`ko-utf8-bom.csv`로 (1)~(6) 모두 pass. 실행 로그에 Exception 0줄, 인코딩 경고 0줄; (5)는 `printSamleData Error ! Select a delimiter or a header file first.` 한 줄로 D-5 경로(빈 표)를 탐.
- 참고(AC 아님): 빈 구분자는 문자 단위 루프에서 무한 루프가 되므로 `IllegalArgumentException("Column delimiter is empty.")`를 던집니다(예전에는 AIOOBE, 호출부의 `catch Exception` 처리는 같음). 서버 미리보기의 파일 끝은 NPE 대신 `readLine`의 null로 같은 결과를 냅니다. `moai check affected`는 프로필에 `checks`가 없어 `not_run`입니다.
