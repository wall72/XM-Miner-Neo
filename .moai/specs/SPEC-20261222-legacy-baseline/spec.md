---
id: SPEC-20261222-legacy-baseline
title: "레거시 트리 기준선 커밋(기본 DB 자격 증명 리터럴 가림)"
status: completed
revision: 2
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "승인 (Recommended)", digest: "sha256:83ff770ccf6c63afd39918a6c9644970f4130f17d9410c906cbbf98d0c6083bc"}
parent: SPEC-20261222-java21-gradle-migration
---

# 레거시 트리 기준선 커밋(기본 DB 자격 증명 리터럴 가림)

## Intent

레거시 소스가 아직 git에 없어서 마이그레이션 전후를 비교하거나 되돌릴 수 없습니다. 바꾸기 전 상태를 기준선 커밋으로 남깁니다. 다만 `DBLogin_Dialog.java`에 박혀 있는 기본 DB 로그인 ID와 비밀번호 6곳은 이력에 남지 않도록 빈 문자열로 바꾼 뒤 커밋합니다.

## Docs

none: 사용자 문서가 바뀌지 않습니다. DB 로그인 대화상자의 기본값이 빈 칸으로 바뀌는 것은 의도한 변화입니다.

## Non-goals

- 비밀번호를 메타 파일에 평문으로 저장하는 문제(C13)
- 자격 증명이 표준 출력에 찍히는 문제(C6, CXMDBConn.java:27)
- 그 밖의 코드 수정, 빌드 파일 추가
- `Thumbs.db`, `descript.ion` 정리(C5)

## Requirements

- REQ-1: 기준선 커밋은 `DBLogin_Dialog.java` 157·158·161·162행 `XnodeDBMetaDataSave` 호출의 두 번째 인자를 빈 문자열로 담아야 한다(shall).
- REQ-2: 기준선 커밋은 `DBLogin_Dialog.java` 96행 `jTextField2.setText`와 105행 `jPasswordField1.setText`의 인자를 빈 문자열로 담아야 한다(shall).
- REQ-3: 기준선 커밋은 가린 6줄 말고는 `xmminer/**`, `xmfiles/**`, `make.bat`, `environment.properties`, `README.md`, `LICENSE`, `.gitignore`를 디스크 원본과 바이트 단위로 같게 담아야 한다(shall).
- REQ-4: 기준선 커밋은 레거시 `.java` 파일 283개를 모두 추적해야 한다(shall).
- REQ-5: When 작업자가 커밋 직전에 스테이징 내용을 검사하면, 검사는 가린 6곳의 인자가 모두 비었는지 보고해야 한다(shall).
- REQ-6 (REQ-5): IF 비지 않은 기본 로그인·비밀번호 인자가 하나라도 남아 있으면, THEN 작업자는 커밋하지 않고 파일과 행 번호만(값은 빼고) 보고해야 한다(shall).
- REQ-7: 가리는 작업은 CP949 바이트를 건드리지 않도록 ASCII 패턴의 바이트 치환으로 해야 한다(shall).
- REQ-8: 가리기 전 원본 사본은 저장소 밖의 임시 폴더에만 두고, 검증이 끝나면 지워야 한다(shall).

## Acceptance

- AC-1 (REQ-1, REQ-2): 6줄의 문자열 인자가 모두 빈 값이다 · verify: `git show HEAD:xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/DBLogin_Dialog.java | LC_ALL=C sed -n '96p;105p;157p;158p;161p;162p' | LC_ALL=C grep -cE 'setText\(""\)|XnodeDBMetaDataSave\("[A-Za-z]+", "", m_projectname\)'` → `6`
- AC-2 (REQ-3, REQ-7): 원본과 다른 줄이 정확히 6줄이고, 작업 트리에 커밋되지 않은 레거시 변경이 없다 · verify: `git show HEAD:xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/DBLogin_Dialog.java | LC_ALL=C diff "$SCRATCH/DBLogin_Dialog.java.orig" - | LC_ALL=C grep -c '^>'` → `6`, 그리고 `test -z "$(git status --porcelain -- xmminer xmfiles make.bat environment.properties README.md LICENSE .gitignore)"`
- AC-3 (REQ-4): 레거시 `.java` 283개가 추적된다 · verify: `git ls-files -- 'xmminer/*.java' | wc -l` → `283`
- AC-4 (REQ-3): 빌드 파일이 들어가지 않았다 · verify: `git show --name-only --format= HEAD | grep -cE '(^|/)(build|settings)\.gradle|gradlew|libs\.versions\.toml'` → `0`
- AC-5 (REQ-5, REQ-6): `DBLogin_Dialog.java`에 비지 않은 기본 자격 증명 인자가 없다. 다른 파일의 `jTextField2`는 규칙 대화상자의 숫자 매개변수라서 검사 대상이 아니다 · verify: `git grep -n -a -E 'XnodeDBMetaDataSave\("(Mlog|Mps|Olog|Ops)", "[^"]+"|jPasswordField1\.setText\("[^"]+"\)|jTextField2\.setText\("[^"]+"\)' HEAD -- xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/DBLogin_Dialog.java; test $? -eq 1`
- AC-6 (REQ-8): 원본 사본이 남아 있지 않다 · verify: `test ! -e "$SCRATCH/DBLogin_Dialog.java.orig"`
- AC-7 (REQ-1): 커밋에 SPEC 트레일러가 있다 · verify: `moai trailer-check main..HEAD`

## Scope

- write: `xmminer/**`, `xmfiles/**`, `make.bat`, `environment.properties`, `README.md`, `LICENSE`, `.gitignore`(모두 새로 추적), `xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/DBLogin_Dialog.java`(6줄 수정), `.moai/specs/SPEC-20261222-legacy-baseline/spec.md`, 승인된 SPEC 문서 3개(`.moai/specs/SPEC-20261222-java21-gradle-migration/spec.md`, `.moai/specs/SPEC-20261222-source-utf8/spec.md`, `.moai/specs/SPEC-20261222-gradle-core-server/spec.md`, 첫 문서 커밋으로만)
- read-only: `.moai/project.yaml`
- forbidden: `.claude/**`, `.moai/manifests/claude-settings.json`, 그 밖의 모든 코드 수정

## Plan

1. `spec/legacy-baseline-20261222` 브랜치를 만듭니다(`moai spec take`).
2. 원본 사본을 `$SCRATCH`(세션 임시 폴더)에 둡니다.
3. 6곳의 문자열 인자를 `LC_ALL=C sed`로 바이트 치환합니다. 패턴이 ASCII라 CP949 바이트를 건드리지 않습니다. 셸로 고친 것이므로 core rule 26에 따라 `diff`로 확인하고 기록합니다.
4. `diff`로 6줄만 바뀌었는지 확인합니다(값은 출력하지 않음).
5. 대상 경로를 하나씩 스테이징하고 스테이징 목록을 확인합니다.
6. AC-5를 스테이징 상태에서 먼저 실행합니다.
7. `moai trailers --spec SPEC-20261222-legacy-baseline`로 트레일러를 받아 커밋합니다.
8. 사본을 지우고 AC 전체를 실행합니다.

## Risks

- 원본의 기본 자격 증명은 작업 트리 파일에서 사라집니다. 원래 값이 필요하면 사용자가 따로 보관해야 합니다.
- `Thumbs.db`(Windows 썸네일 캐시)와 `descript.ion`이 함께 커밋됩니다. C5에서 지웁니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 가리는 범위는 96·105·157·158·161·162행 6곳이다 | 사용자 답(상위 SPEC Q6, Q9). 전체 트리에서 다른 하드코딩 비밀번호를 찾아봤지만 105행 하나뿐이었다 | 해당 줄을 되돌리는 커밋 |
| D-2 | 수정은 Edit 도구가 아니라 `LC_ALL=C sed` 바이트 치환으로 한다 | 리더 결정: 파일이 CP949라 Edit 도구로 다시 쓰면 인코딩이 바뀔 수 있다 | 해당 없음(방식 결정) |
| D-3 | `README.md`, `LICENSE`, `.gitignore`, `Thumbs.db`, `descript.ion`도 있는 그대로 기준선에 넣는다 | 리더 결정: 기준선은 디스크 상태 그대로 | 뒤 SPEC에서 지운다 |

## Interview

- Q1: 기준선을 커밋할 때 하드코딩된 비밀번호는? → A: 비밀번호만 가리고 커밋한다
- Q2: 96·105행 기본값도 가릴까? → A: 둘 다 가린다
- Q3: (revision 1 승인, digest sha256:24c78878f91ad4e6e86446bc2d3d9b98e92ae9307f7520a2ab38fddbd95b01bf) 4개 모두 승인할까? → A: 4개 모두 승인 (Recommended)
- Q4: revision 2(AC-5 검사 범위를 DBLogin_Dialog.java로 좁힘. assoInputDialog.java:206, seqInputDialog.java:195의 2자리 숫자 기본값이 잘못 잡힘)를 승인할까? → A: 승인 (Recommended), digest sha256:83ff770ccf6c63afd39918a6c9644970f4130f17d9410c906cbbf98d0c6083bc

## Result

검증 기준: head `88c55cedd181fe72a6360660196bbd3c70daa5bd`(브랜치 `spec/legacy-baseline-20261222`, base `cc9f71df345bc9b50babecc96ba5ae352cddd0cb`), 2026-12-22 구현 에이전트가 실행하고 상위 세션이 다시 실행했습니다.

- AC-1: met — 6줄 검사가 `6`을 출력(exit 0)
- AC-2: met — 원본 사본과의 `diff`에서 `>` 줄이 6개(exit 0, 사본을 지우기 전에 실행), 레거시 경로에 대한 `git status --porcelain` 출력이 비어 있음(exit 0)
- AC-3: met — `git ls-files -- 'xmminer/*.java' | wc -l` → `283`
- AC-4: met — 빌드 파일 grep 개수 `0`
- AC-5: met — HEAD의 `DBLogin_Dialog.java`에서 자격 증명 패턴이 매치되지 않아 `git grep`이 exit 1, 검사는 exit 0
- AC-6: met — `test ! -e "$SCRATCH/DBLogin_Dialog.java.orig"` exit 0
- AC-7: met — `moai trailer-check main..HEAD` 결과 `ok:true`, findings `[]`, failing `0`
- 참고(AC 아님): `git diff --check`가 레거시 파일의 공백 문제를 보고하지만, REQ-3이 바이트 단위로 같은 내용을 요구하므로 그대로 둡니다.
- 참고(AC 아님): 자동 보안 리뷰가 기존부터 있던 문제를 짚었습니다. 비밀번호 평문 저장(C13에서 처리 예정), 접속 시 비밀번호 출력(C6에서 처리 예정), `xmminer/xmclient/XMMinerFrame.java`의 검증 없는 Java 역직렬화(XMGraph를 `ObjectInputStream.readObject`로 읽음, 이 SPEC이 아니라 상위 SPEC에 후속 작업으로 추가 예정)입니다.
