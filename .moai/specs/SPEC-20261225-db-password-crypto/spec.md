---
id: SPEC-20261225-db-password-crypto
title: "C13: DB 비밀번호 저장 암호화"
status: completed
revision: 2
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "개정 승인 (Recommended) — Edit를 Properties로 고치는 보강 포함", digest: "sha256:4a46994a4881c6ab3e38ea451babf050e0d0bc51404ff147d0ce43f90cad766d"}
parent: SPEC-20261222-java21-gradle-migration
---

# C13: DB 비밀번호 저장 암호화

## Intent

상위 Plan 11입니다. DB 노드의 저장 비밀번호를 평문 대신 AES-GCM 암호문으로 둡니다. 키는 사용자 홈의 `~/.xmminer-secret/secret.key`(소유자 전용)에 둡니다. 상위 D-5의 키 위치(`~/.xmminer/secret.key`)는 사용자 답으로 앱 데이터 폴더 밖으로 바꿉니다. C11d의 흐름(비밀번호는 접속 요청에만 싣고 저장값은 서버만 읽음)은 바꾸지 않습니다.

막는 것: 메타 파일·프로젝트 폴더·앱 데이터 폴더의 유출. 못 막는 것: 같은 계정의 프로그램, 관리자, 사용자 홈이나 디스크 전체의 유출, 앱과 Oracle 사이의 도청.

## Docs

README의 앱 홈 설명에 키 파일의 위치와 막는 것·못 막는 것을 적습니다. NOTICE는 바꾸지 않습니다.

## Non-goals

- OS 키 저장소, 마스터 비밀번호, 키 교체, URL·ID 암호화, Oracle 통신 암호화
- 메타 저장기의 원자적 쓰기와 파일 권한, `^` 구분 형식 교체
- 외부 라이브러리 추가, `xm-core/**`·`xm-api/**` 수정

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 접속 정보를 저장하면, 서버는 드라이버·URL·ID를 인증 데이터로 묶은 AES-256-GCM 암호문을 `aesgcm1^driver^url^id^base64(IV+암호문+태그)`의 다섯 칸으로 써야 한다(shall).
- REQ-2 (REQ-1, REQ-4): IF 키 읽기·만들기, 암호화, 저장 확인 중 하나가 실패하면, THEN 서버는 평문을 쓰지 않고 핸들을 미접속으로 둔 채 영문 저장 오류를 돌려줘야 한다(shall).
- REQ-3: 서버는 키 파일을 앱 데이터 폴더 밖에 소유자만 읽고 쓸 수 있게 두어야 한다(shall).
- REQ-4: When 암호화할 때 키 파일이 없으면, 서버는 기존 파일을 덮어쓰지 않고 32바이트 무작위 키 파일을 만들어야 한다(shall).
- REQ-5: When 저장 정보 접속 요청을 받으면, 서버는 저장된 비밀번호를 복호화해 접속해야 한다(shall).
- REQ-6 (REQ-5): IF 키 파일이 없거나 크기가 틀리거나, 저장값이 손상·변조됐거나 잘렸거나, 버전 표시를 모르면, THEN 서버는 Oracle에 접속하지 않고 "Open the node's Properties and log in again" 안내가 든 영문 오류를 돌려줘야 한다(shall).
- REQ-7: When 네 칸짜리 평문 저장값을 읽으면, 서버는 그 값을 REQ-1의 다섯 칸으로 바꿔 써야 한다(shall).
- REQ-8 (REQ-7): IF 바꿔 쓰기가 실패하면, THEN 서버는 읽은 값으로 요청을 계속 처리해야 한다(shall).
- REQ-9: IF 접속 요청의 ID나 비밀번호가 비어 있으면, THEN 서버는 접속 전에 거절해야 한다(shall).
- REQ-10: 서버는 비밀번호, 키, 복호화 실패의 원인 문구를 HTTP 응답과 로그에 싣지 않아야 한다(shall).
- REQ-11: README는 키 파일의 위치와 이 암호화가 막는 것·못 막는 것을 적어야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `8b6aa30`입니다. 테스트는 `@TempDir`와 가짜 JDBC만 쓰고, 키 파일 위치를 시스템 속성 `xmminer.keyfile`로 build 폴더 아래에 둡니다. 새 테스트는 수정 전 결과를 기록합니다.

- AC-1 (REQ-1, REQ-2): 저장 · verify: `$G :xm-server:test --tests '*DBNodePasswordTest'` → exit 0(저장 줄이 다섯 칸이고 평문 없음; 두 번 저장하면 암호문이 다름; 키·저장 실패 때 평문 0, 미접속)
- AC-2 (REQ-3, REQ-4): 키 파일 · verify: `$G :xm-server:test --tests '*LoginSecretTest'` → exit 0(32바이트; 기본 위치가 앱 데이터 폴더 밖; POSIX 파일 0600·폴더 0700; 기존 키 유지; 크기가 틀린 키는 덮어쓰지 않고 실패)
- AC-3 (REQ-5, REQ-6): 복호화 접속 · verify: `$G :xm-server:test --tests '*DBNodePasswordTest'` → exit 0(원래 비밀번호로 접속; 키 없음·다른 키·태그 변조·URL 변조·모르는 표시에서 접속 0회, 메타와 키 불변)
- AC-4 (REQ-7, REQ-8): 평문 변환 · verify: 위와 같음 → 네 칸 평문이 로그인 정보 읽기와 저장 접속에서 다섯 칸이 되고, 읽기 전용 메타에서도 접속
- AC-5 (REQ-9): 빈 값 · verify: `$G :xm-server:test --tests '*DBNodeEndpointTest'` → exit 0(빈 ID·비밀번호 거절, 접속 0회)
- AC-6 (REQ-10): 비노출 · verify: `$G :xm-server:test --tests '*DBNodeSecretTest'` → exit 0
- AC-7 (REQ-11): 문서 · verify: `git grep -n -a 'secret.key' HEAD -- README.md` → 일치. 문장은 감사에서 확인
- AC-8 (REQ-1): 전체 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- gradle xm-core xm-api xmfiles | wc -l` → `0`; `moai trailer-check main..HEAD` ok
- AC-9 (REQ-7): 사용자가 화면을 확인합니다 · verify: 임시 앱 홈의 DB 노드 프로젝트에 가짜 값 네 칸 줄을 두고 `$G :xm-client:run -PminerDir=<scratch>` 에서 Properties를 열면 메타가 다섯 칸이 됨. 접속 성공 뒤 화면은 실제 DB가 없어 확인하지 못합니다.

## Scope

- write: 이 SPEC, 상위 SPEC Plan 11·18과 D-5 줄, `xm-server/build.gradle.kts`, `xm-client/build.gradle.kts`, `xm-server/src/main/java/xmminer/xmserver/rest/{LoginSecret,DbNodeController}.java`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`, `README.md`
- read-only: `xm-core/**`, `xm-api/**`, `xmfiles/**`, 골든 파일
- forbidden: `gradle/libs.versions.toml`, `gradle/wrapper/**`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈과 실제 키 파일

## Plan

1. 이 SPEC과 상위 Plan 11·D-5 보정을 문서 커밋으로 넣습니다.
2. 테스트 격리를 먼저 합니다: 두 모듈의 test 작업에 `xmminer.keyfile`을 build 폴더 아래로 지정합니다.
3. 컴파일 골격과 실패하는 테스트를 커밋합니다. 평문 네 칸에 기대던 기존 테스트를 함께 고칩니다.
4. 키 관리와 암호화(REQ-1, REQ-3, REQ-4).
5. 저장, 저장 접속, 빈 값 거절(REQ-2, REQ-5, REQ-6, REQ-9, REQ-10).
6. 평문 변환(REQ-7, REQ-8).
7. README(REQ-11).
8. AC 실행, 감사, 화면 확인, Result, 상위 Plan 18.

## Risks

- 키를 잃거나 PC를 옮기면 저장 비밀번호를 읽지 못합니다. Properties에서 다시 로그인하면 복구됩니다.
- 옛 빌드는 다섯 칸을 "설정 안 됨"으로 처리하므로 다시 로그인해야 합니다.
- 메타 저장기는 파일을 비우고 쓰며 오류를 삼킵니다. 변환 중 디스크가 가득 차면 메타가 잘릴 수 있습니다(기존 저장과 같은 위험).
- `/mnt/c` 같은 곳은 POSIX 권한이 적용되지 않을 수 있습니다.
- 한 번도 열지 않은 프로젝트의 평문과 이미 복사해 둔 평문 사본은 남습니다. 필요하면 DB 비밀번호를 바꿉니다.

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 키 파일로 AES-GCM 암호화 | 사용자 답(Interview Q1), 상위 Q12 | 마스터 비밀번호 |
| D-2 | 키는 `~/.xmminer-secret/secret.key` | 사용자 답(Interview Q2) | 앱 데이터 폴더 안 |
| D-3 | 평문은 그 프로젝트의 DB 노드를 열거나 실행할 때 바꾼다 | 사용자 답(Interview Q3) | 시작 때 모두 바꿈 |
| D-4 | 다섯 칸 형식, 인증 데이터는 드라이버·URL·ID, 변환 실패는 계속 진행, `xmminer.keyfile` 속성 둠, 메타 파일 권한은 후속 | 리더 결정 | 항목별로 바꿈 |

## Interview

- Q1: DB 비밀번호를 어떻게 보호할까? → A: 키 파일 (Recommended)
- Q2: 키 파일을 어디에 둘까? → A: 폴더 밖 (Recommended)
- Q3: 이미 평문으로 저장된 프로젝트는? → A: 열거나 실행할 때 (Recommended)

## Result

- 구현 head `d072f7a`(base `8b6aa30`). 커밋: 테스트 격리 3c1be6e, 레드 ffbcaa0, 구현 0239c9b, README f30a88e, 개정 2 d65b9f9·4c79fb6, 레드 20f9bfb, 수정 bfcfa21, 문구 d072f7a.
- 레드 증거: ffbcaa0에서 server 24개·client 2개 실패, 20f9bfb에서 server 11개·client 2개 실패(감사 재현). 안내 문구 테스트 1개는 d072f7a 구현 전에 실패.
- 검사: d072f7a에서 감사의 `build --rerun-tasks` exit 0(server 435, client 430, core 1, 실패·건너뜀 0), AC-7 일치, AC-8 diff 0, `moai trailer-check` ok.
- 감사: 322b23b..f30a88e 차단 1건(잘린 저장 줄이 네 칸 평문으로 읽힘) → 개정 2로 수정, f30a88e..d072f7a 차단 없음.
- SPEC 외 동작: 읽을 때 키 파일·폴더의 느슨한 권한을 좁힘(실패해도 계속), 키는 임시 파일에 쓴 뒤 하드 링크로 둠, base64 길이가 4의 배수가 아니면 거절.
- 확인하지 못한 것: 실제 Oracle 19c, Windows와 `/mnt/c`의 권한 동작.
- AC-9 화면 확인: 임시 앱 홈과 임시 키 경로에서 사용자 답 "1~9 all pass 했어".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
- AC-9: met
