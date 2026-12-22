---
id: SPEC-20261222-source-utf8
title: "CP949 소스 157개를 UTF-8로 변환(내용 중립)"
status: completed
revision: 1
created: 2026-12-22
approval: {by: user, at: 2026-12-22, basis: "4개 모두 승인 (Recommended)", digest: "sha256:7f3a3bd596fadc304bdaadbb633838e28ff5c74f9ffc1d3a5d61bcf9f339d812"}
parent: SPEC-20261222-java21-gradle-migration
---

# CP949 소스 157개를 UTF-8로 변환(내용 중립)

## Intent

`.java` 파일 157개가 CP949로 인코딩되어 있어서, 현대 도구(Gradle 기본 설정, IDE, diff, Claude Code의 편집 도구)에서 한글이 깨지거나 파일이 통째로 다시 쓰일 수 있습니다. 문자 내용은 하나도 바꾸지 않고 인코딩만 UTF-8로 바꾸는 커밋을 따로 만들어, 다음 단계들의 diff가 실제 코드 변경만 보이게 합니다.

## Docs

none: 사용자에게 보이는 동작은 바뀌지 않습니다. 개발자는 이후 모든 소스를 UTF-8로 읽고 씁니다.

## Non-goals

- `.editorconfig`, `.gitattributes` 추가
- 주석 번역이나 정리
- `.java`가 아닌 파일(csv, meta, properties)의 인코딩 변경

## Requirements

- REQ-1: 변환 커밋은 CP949 `.java` 파일 157개를 BOM 없는 UTF-8로 바꿔야 한다(shall).
- REQ-2: 변환 커밋은 각 파일을 디코딩한 문자 내용을 기준선과 똑같이 둬야 한다(shall).
- REQ-3: 변환 커밋은 `.java`가 아닌 파일을 담지 않아야 한다(shall).
- REQ-4: When 작업자가 변환 스크립트를 실행하면, 스크립트는 대상 파일을 CP949로 디코딩해 UTF-8로 다시 써야 한다(shall).
- REQ-5 (REQ-4): IF 어떤 파일이 CP949로 디코딩되지 않으면, THEN 스크립트는 그 파일을 쓰지 않고 경로를 출력한 뒤 0이 아닌 종료 코드로 끝나야 한다(shall).
- REQ-6: 변환 뒤 저장소의 모든 `.java` 파일은 UTF-8로 유효해야 한다(shall).
- REQ-7: 변환 스크립트는 `.moai/tools/cp949-to-utf8.sh`에 두고 변환 커밋보다 앞선 별도 커밋으로 넣어야 한다(shall).

## Acceptance

- AC-1 (REQ-1, REQ-6): 모든 `.java`가 UTF-8로 유효하고, 변환 커밋이 `.java` 157개를 바꾼다 · verify: `for f in $(git ls-files '*.java'); do iconv -f UTF-8 -t UTF-8 "$f" >/dev/null 2>&1 || echo "$f"; done | wc -l` → `0`, 그리고 `git show --name-only --format= <변환커밋> | grep -c '\.java$'` → `157`
- AC-2 (REQ-2): 기준선을 CP949로 디코딩한 결과와 변환 결과가 바이트 단위로 같다 · verify: `for f in $(git show --name-only --format= <변환커밋>); do git show <기준선커밋>:"$f" | iconv -f CP949 -t UTF-8 | cmp -s - "$f" || echo "$f"; done | wc -l` → `0`
- AC-3 (REQ-3): 변환 커밋에 `.java`가 아닌 파일이 없다 · verify: `git show --name-only --format= <변환커밋> | grep -cv '\.java$'` → `0`
- AC-4 (REQ-4, REQ-5): CP949로 디코딩되지 않는 픽스처에서 스크립트가 0이 아닌 코드로 끝나고 파일을 바꾸지 않는다 · verify: `.moai/tools/cp949-to-utf8.sh --self-test`(디코딩이 실패하는 바이트열을 구현 단계에서 `iconv`로 확인해 고정)
- AC-5 (REQ-6): xmlib가 UTF-8로 에러 없이 컴파일된다 · verify: `$HOME/.sdkman/candidates/java/current/bin/javac --release 21 -encoding UTF-8 -nowarn -proc:none -sourcepath . -d "$SCRATCH/c" $(git ls-files 'xmminer/xmlib/*.java') 2>&1 | grep -c 'error:'` → `0`(`XMRegression.java`가 `xmlib` 밖의 `XMProgress`를 참조하므로 `-sourcepath`가 필요함)
- AC-6 (REQ-7): 스크립트 커밋이 변환 커밋의 조상이다 · verify: `git merge-base --is-ancestor <스크립트커밋> <변환커밋>`

## Scope

- write: `.moai/tools/cp949-to-utf8.sh`, CP949 `.java` 157개(`xmminer/**`), `.moai/specs/SPEC-20261222-source-utf8/spec.md`, 상위 SPEC `.moai/specs/SPEC-20261222-java21-gradle-migration/spec.md`의 Plan 한 줄(역직렬화 후속, 첫 문서 커밋)
- read-only: 나머지 전체
- forbidden: `make.bat`, `environment.properties`, `xmfiles/**`, 이미지, `.claude/**`

## Plan

1. `spec/source-utf8-20261222` 브랜치를 만듭니다.
2. 스크립트를 쓰고 자체 테스트(`--self-test`)를 넣어 따로 커밋합니다.
3. 대상 목록을 만듭니다. UTF-8로 유효하지 않은 `.java`만 고르면 157개입니다.
4. 변환합니다. 셸로 쓴 변경이므로 core rule 26에 따라 `git diff --stat`으로 확인하고 기록합니다.
5. AC 전체를 실행하고 변환 커밋을 만듭니다.

## Risks

- 변환 뒤 `make.bat`(인코딩 옵션 없음)으로 빌드하면 jdk1.2에서 한글을 잘못 읽습니다. 이 머신에는 그 빌드 환경이 없고, `make.bat`은 C5에서 지웁니다.
- CP949로 디코딩되지만 실제로는 다른 인코딩인 파일이 섞여 있으면 한글이 잘못 바뀝니다. 조사에서 157개 모두 CP949로 디코딩되고 UTF-8로는 실패하는 것을 확인했습니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 157개 변환은 Edit 도구가 아니라 `iconv` 스크립트로 한다 | 리더 결정: 기계적이고 내용 중립인 변환이며, AC-2로 바이트 단위로 확인한다 | 변환 커밋을 되돌린다 |

## Interview

- Q1: 소스 인코딩은? → A: UTF-8로 변환한다

## Result

검증 기준: 브랜치 `spec/source-utf8-20261222`, 스크립트 커밋 `65b40d47d59ec1c21db797b12363708b442e1ba1`, 변환 커밋 `9e1b91d2c12a2f50e5abea8ce0f92cab1134ad7c`, 기준선 `88c55cedd181fe72a6360660196bbd3c70daa5bd`, 2026-12-22 구현 에이전트가 실행하고 상위 세션이 다시 실행했습니다.

- AC-1: met — UTF-8로 유효하지 않은 `.java` 개수 `0`, 변환 커밋이 바꾼 `.java` `157`개
- AC-2: met — CP949로 디코딩한 기준선과 다른 파일 `0`개(157개 비교)
- AC-3: met — 변환 커밋에 있는 `.java`가 아닌 경로 `0`개
- AC-4: met — `cp949-to-utf8.sh --self-test` exit 0(고정한 픽스처: `iconv`가 거부하는 `\xff\xff\n`, 정상 픽스처인 CP949 "한글"은 해당 UTF-8 바이트로 변환됨)
- AC-5: met — 고친 verify 명령(`-sourcepath .` 추가, `XMRegression.java`가 xmlib 밖의 `XMProgress`를 참조함)으로 javac 에러 `0`, 클래스 69개. 원래 명령은 기준선 트리와 변환한 트리 모두에서 에러 2개를 냈으므로, 실패 원인은 변환이 아니라 명령이었습니다.
- AC-6: met — `git merge-base --is-ancestor 65b40d4 9e1b91d` exit 0
- 참고(AC 아님): `git diff --check HEAD~1 HEAD`가 공백 문제 61건을 보고하지만, 레거시 텍스트에서 온 것이고(디코딩하면 내용이 바이트 단위로 같음) 그대로 둡니다.
- 참고(AC 아님): 스크립트는 모드와 inode를 유지하려고 `cat`으로 파일을 제자리에서 다시 쓰므로, 쓰다가 중단되면 파일이 잘릴 수 있습니다. 대상 파일은 모두 기준선 커밋에서 복구할 수 있습니다.
