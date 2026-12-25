---
id: SPEC-20261225-rest-mnode-rules
title: "C11b REST 전환 8: 연관·순차 규칙 모델 노드"
status: completed
revision: 1
created: 2026-12-25
approval: {by: user, at: 2026-12-25, basis: "승인 (Recommended)", digest: "sha256:2abf708740b9bec5260f6d9a8de797bf0e2273426005ef92deb909a95a56aab1"}
parent: SPEC-20261222-java21-gradle-migration
---

# C11b REST 전환 8: 연관·순차 규칙 모델 노드

## Intent

상위 Plan 9의 C11 가운데 둘째 단계입니다. 연관·순차 규칙 노드와 속성 창이 직접 만들어 부르는 서버 객체 둘을 C8a 프로토콜 위의 REST 프록시로 바꿉니다.

- 지금 노드 `Run`은 실패·중지·창 닫기에도 늘 성공입니다. 서버는 저장 예외를 삼키고, 순차는 길이 한도에 닿으면 규칙 없이 끝나며, Stop을 눌러도 계산이 끝까지 갑니다.
- 속성 창은 여러 번에 나눠 저장하고, 설정을 다시 저장해도 지난 규칙이 그대로 보입니다.
- 레거시 서버 코드는 바꾸지 않고 REST 계층과 클라이언트에서 가립니다.

## Docs

README와 NOTICE는 바꾸지 않습니다. 남은 일과 사용 안내는 상위 Plan 18에 적습니다.

## Non-goals

- `xm-server`의 `xmgraph/**`·`xmlib/**`, `xm-core/**` 수정(순차 계산의 실제 중지, 길이 한도 변경 포함)
- 순차 입력이 시간순이 아닐 때의 거래 섞임 가설(후속), DB(C11c·C11d), C12, 지금 판 .xmg 호환, 핸들 정리

## Requirements

<!--
Rule 1: exactly one `shall` per requirement line; a second behavior goes on its own REQ line (spec check refuses it as req_gears).
Rule 2: every When requirement needs an IF/THEN requirement that names it in parentheses, or its line ends with "· failure: none — reason" (spec check refuses it as req_failure_path).
-->
- REQ-1: When 연관·순차 프록시의 서버 메서드가 처음 불리면, 프록시는 그때 핸들 하나를 열어 그 인스턴스의 이후 호출에 계속 써야 한다(shall).
- REQ-2 (REQ-1): IF 핸들이 없거나 다른 종류이거나 잠금을 2초 안에 잡지 못하면, THEN 서버는 레거시 메서드를 부르지 않고 404 또는 409 `BUSY`를 돌려줘야 한다(shall).
- REQ-3: When 메타 읽기·저장·상태·실행 요청을 받으면, 서버는 프로젝트·모델·메타 파일 이름, 거기서 만드는 파일 이름, 열 이름과 값을 레거시 호출 전에 검사해야 한다(shall).
- REQ-4 (REQ-3): IF 검사가 거절되면, THEN 서버는 파일을 만들거나 바꾸지 않고 400을 돌려줘야 한다(shall).
- REQ-5: When 속성 창 저장 요청을 받으면, 서버는 모든 값을 검사한 뒤 한 요청의 잠금 안에서 `RULE=false`인 매개변수 메타와 규칙 스키마를 써야 한다(shall). · failure: none — 거절은 REQ-4
- REQ-6: When 실행 시작 요청을 받으면, 서버는 202를 돌려주고 작업 스레드가 잠금을 잡은 채 저장 값 검사, `RULE=false` 쓰기, 레거시 `Run`을 차례로 해야 한다(shall). · failure: none — 실패 경로는 REQ-7, REQ-8
- REQ-7: IF 저장 값이 없거나, 지지도 형식이 0·1이 아니거나, 건수가 1 미만이거나, 비율·신뢰도가 0 초과 1 이하가 아니거나, 비율을 건수로 바꾸면 0이 되거나, 데이터 형식이 1·2가 아니거나, 열이 입력에 없으면, THEN 서버는 `Run`을 부르지 않고 실행을 실패로 두어야 한다(shall).
- REQ-8: IF `Run`이 던지거나, 끝난 뒤 `RULE`이 `true`가 아니거나, 거래 표의 행 수가 거래 수와 다르거나, 앞선 실행이 돌거나, 서버에 닿지 않으면, THEN 노드 `Run`은 성공을 돌려주지 않고 예외 원문을 응답과 REST 계층 출력에 쓰지 않아야 한다(shall).
- REQ-9: When 진행 창에서 Stop을 누르거나 창을 닫으면, 그 실행은 `RULE=false`인 "실행 안 함"으로 끝나야 한다(shall). · failure: none — 중지 요청이 실패해도 프록시가 중지 사실을 기억함
- REQ-10: While 실행 스레드가 살아 있으면, 노드는 진행 창을 유지해야 한다(shall).
- REQ-11: IF 사용자가 속성 창을 취소하거나 닫거나 입력 검사·서버 호출이 실패·거절되면, THEN 화면(속성 창·팝업·Show Rule)은 노드 값을 바꾸지 않고 지난 규칙을 보이지 않아야 한다(shall).
- REQ-12: 연관·순차 클라이언트 코드는 `xmminer.xmserver`를 참조하지 않으면서 REST 경로의 규칙 행과 쓴 파일이 프로세스 안 경로와 같게 해야 한다(shall).

## Acceptance

모든 명령은 저장소 루트에서 실행합니다. `$G`는 `./gradlew --no-daemon`, `<base>`는 `1f10461`, `<ac>`는 `xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeassociationrule`, `<sc>`는 같은 위치의 `xmmnodesequencerule`, `<S>`는 저장소 밖 스크래치 폴더입니다. 테스트는 실제 앱 홈을 쓰지 않습니다.

- AC-1 (REQ-1, REQ-2, REQ-3, REQ-4): 핸들과 이름·열 검사 · verify: `$G :xm-server:test --tests '*RuleNodeEndpointTest'` → exit 0(`.`, `..`, `a/b`, 파생 파일 이름이 255바이트를 넘는 이름, 없는 열 → 400, 레거시 호출 0회, 파일 변화 0; 404와 `BUSY`; 저장에서 받은 이름은 상태·실행에서도 받음; 수정 전 레드 기록)
- AC-2 (REQ-5, REQ-6, REQ-7): 저장과 실행 값 · verify: `$G :xm-server:test --tests '*RuleNodeRunEndpointTest'` → exit 0(저장은 원자적이고 재저장 뒤 `RULE=false`; 범위 밖·0건이 되는 비율 → 실패이고 `Run` 0회; 기본값 통과; 규칙 0개는 성공; 202가 1초 안; 수정 전 레드 기록)
- AC-3 (REQ-8, REQ-9): 실패와 중지 · verify: `$G :xm-server:test --tests '*RuleNodeRunEndpointTest'` 와 `$G :xm-client:test --tests '*RuleNodeRunFailureTest'` → exit 0(삼킨 저장 예외, 거래 표 부족, 길이 한도, 일찍 누른 Stop, 순차 Stop에서 성공 아님; 길이 한도 실패의 안내에 "최소 지지도를 높여 보라"; 예외 센티널 비노출)
- AC-4 (REQ-10, REQ-11): 진행 창과 화면 · verify: `$G :xm-client:test --tests '*RuleNodeDialogCancelTest'` → exit 0(늦게 시작하는 실행에서도 창 유지; 취소·X·거절에서 노드 값 불변이고 "변경 없음"; 설정 안 한 새 노드의 팝업·Run은 서버 호출 0회; 규칙 0행의 Show Rule 표가 예외 없음; 새 노드와 설정된 노드의 저장은 실제 내장 서버로 확인)
- AC-5 (REQ-12): 프록시 동등성 · verify: `$G :xm-client:test --tests '*RemoteRuleNodeEquivalenceTest' --tests '*RemoteRunTest' --tests '*XMNodeConnectionGuardTest' --tests '*XMDialogLegacySizeTest' --tests '*BundledResourceTest'` → exit 0(연관 행 방식·열 방식과 순차의 규칙 행(정렬 비교)과 메타가 같음; 첫 호출 전 HTTP 0회)
- AC-6 (REQ-12): 서버 참조 제거 · verify: `git grep -n -a 'xmminer\.xmserver' HEAD -- xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodeassociationrule xm-client/src/main/java/xmminer/xmclient/xmgraph/xmmnode/xmmnodesequencerule | grep -v -E ':[0-9]+:\s*//' | wc -l` → `0`
- AC-7 (REQ-12): 전체 빌드와 배포본 · verify: `$G build --rerun-tasks` → exit 0; `git diff --name-only <base>..HEAD -- xm-core xmfiles xm-server/src/test/resources/golden xm-server/src/main/java/xmminer/xmserver/xmgraph xm-server/src/main/java/xmminer/xmserver/xmlib | wc -l` → `0`; `git grep -n -a -E 'ObjectInputStream|x-java-serialized|activateDefaultTyping' HEAD -- xm-api/src/main xm-server/src/main/java/xmminer/xmserver/rest xm-client/src/main/java/xmminer/xmclient/rest; test $? -eq 1`; `$G :xm-client:installDist` 뒤 `env -C <S> JAVA_OPTS=-Dminerdir=<S>/h timeout 15 <repo>/xm-client/build/install/xm-client/bin/xm-client; echo $?` → `124`; `moai trailer-check main..HEAD` ok
- AC-8 (REQ-9, REQ-10, REQ-11): 사용자가 화면을 확인합니다 · verify: `$G :xm-client:run -PminerDir=<S>/h`. (1) 연관 설정·Run·Show Rule, (2) 순차 설정·Run·Show Rule, (3) 값을 바꾸고 Cancel → 다시 열어 그대로, (4) 설정을 바꿔 저장하면 Show Rule이 사라짐, (5) Run 중 Stop과 창 X, (6) 설정 안 한 새 노드의 팝업과 Run, (7) 앱을 닫은 뒤 창이 남지 않음

## Scope

- write: 이 SPEC, 상위 SPEC Plan 9·18 줄, `xm-api/src/main/java/xmminer/xmapi/**`, `xm-server/src/main/java/xmminer/xmserver/rest/**`, `xm-server/src/test/java/xmminer/xmserver/rest/**`, `xm-client/src/main/java/xmminer/xmclient/rest/**`, `xm-client/src/test/java/xmminer/xmclient/**`, `<ac>/{XMMNodeAssociationRule,assoInputDialog}.java`, `<sc>/{XMMNodeSequenceRule,seqInputDialog}.java`
- read-only: `xm-server/src/main/java/xmminer/xmserver/{xmgraph,xmlib}/**`, `xm-core/**`, 골든 파일, `xmfiles/**`, `<ac>`·`<sc>`의 나머지 파일, `README.md`, `NOTICE`
- forbidden: `gradle/wrapper/**`, `gradle/libs.versions.toml`, `.moai/project.yaml`, `.claude/**`, 사용자의 실제 앱 홈(홈 폴더의 .xmminer)

## Plan

1. 이 SPEC과 상위 Plan 9 보정을 문서 커밋으로 넣습니다.
2. 컴파일되는 빈 골격: 경로 상수·record, `AssociationRuleController`·`SequenceRuleController`, `LegacyFactory`·`LegacyHandles`·`TestLegacyFactory`, `RemoteMNodeAssociationRule`·`RemoteMNodeSequenceRule`.
3. AC-1~AC-5의 실패하는 테스트를 커밋하고 어서션 레드를 기록합니다. 새 노드 상태는 실제 내장 서버로 엽니다.
4. 이름·키·값·실행 전 검사(`ModelPolicy`). 이름 검사는 `_asso_par`·`_seq_par` 접미사를 뗀 모델 이름에도 적용합니다. 거래 수는 index 파일을 쓰지 않고 입력을 읽어 셉니다.
5. 서버 엔드포인트: `RULE` 초기화, 중지 표시(순차는 레거시 `StopRunning`을 부르지 않음), 거래 표 행 수 확인.
6. 프록시: C4.5의 메타 묶음 쓰기와 회귀의 중지 기억 방식을 따릅니다.
7. 노드: 진행 루프는 실행 스레드 생존 기준, 실패 반환과 안내, 새 노드 팝업, Show Rule 보호.
8. 속성 창: 열기 거절, 검사 → 저장 → 노드 반영, Cancel은 "변경 없음". 검사·저장 로직은 창 없이 부를 수 있게 뺍니다.
9. AC-1~AC-7 실행과 변이 기록, 감사, 화면 확인(AC-8), Result, 상위 Plan 18.

## Risks

- 레거시 저장 코드가 예외를 삼켜, 일부 저장 실패는 성공으로 남을 수 있습니다.
- 순차 Stop 뒤에도 계산이 끝까지 가며 그동안 다른 노드는 `BUSY`입니다.
- 지지도가 낮으면 조합이 폭발하거나 메모리가 부족할 수 있습니다.
- 길이 한도 실패는 `RULE`로만 가려서, 안내는 원인을 단정하지 않고 권장만 합니다.
- 핸들을 닫지 않습니다(세션당 1024개).

## Decisions

| Id | Decision | Basis | Undo |
| --- | --- | --- | --- |
| D-1 | 순차 Stop은 계산을 끝까지 두고 결과를 버린다 | 사용자 답(Interview Q1) | 레거시 수정 |
| D-2 | 길이 한도는 실패로 두고 최소 지지도를 높이라고 안내한다 | 사용자 답(Interview Q2) | 레거시 수정 |
| D-3 | 0건이 되는 비율 지지도는 실패, 설정 저장·실행 실패 뒤 지난 규칙은 버린다. REQ-12의 예외다 | 사용자 답(Interview Q3) | 레거시 동작 |
| D-4 | 시간순 가정은 후속으로 확인한다 | 사용자 답(Interview Q4) | C11b에 포함 |
| D-5 | 규칙 0개는 성공이다. 거래 수보다 큰 지지도 건수는 거절하지 않는다 | 리더 결정 | 거절로 바꿈 |
| D-6 | C9~C11a의 방식(지연 열기, 핸들 유지, 저장 파일 호환 안 지킴, 창 닫기는 실행 안 함)을 그대로 쓴다 | 리더 결정 | C9와 함께 바꿈 |

## Interview

- Q1: 순차 규칙에서 Stop을 눌렀을 때 어떻게 할까? → A: 결과 버림 (Recommended)
- Q2: 길이 7인 빈발 순차가 있으면 규칙 없이 성공으로 끝나는 것은? → A: 실패로 안내 (Recommended)
- Q3: 0건이 되는 비율 지지도는 실패, 저장·실패 뒤 지난 규칙은 버림을 적용할까? → A: 권장값 적용 (Recommended)
- Q4: 순차 입력의 시간순 가정은 언제 다룰까? → A: 후속으로 확인 (Recommended)

## Result

- 구현 head는 이 문서 커밋의 부모(base `1f10461`). 커밋: 골격 e654102, 레드 77d363f, 구현 1172993·19c8741, 순차 재실행 수정 51c41dc(레드)·26b8b67·b412f5d, 화면 확인 요청 4fda2bd(화살표)와 버튼 크기 커밋.
- 레드 증거: 77d363f에서 서버 17개 중 16개, 클라이언트 17개 중 15개 실패. 순차 재실행 테스트는 수정 전에 2개 실패. 51c41dc의 규칙 수 고정값은 잘못이어서 26b8b67에서 새 모델과의 비교로 바꿈.
- 검사: b412f5d에서 감사의 `build --rerun-tasks` exit 0(테스트 684개, 실패·건너뜀 0). 4fda2bd와 버튼 크기 수정 뒤 `build --rerun-tasks` exit 0, `git diff --check` 0.
- AC-6 0줄, AC-7 금지 경로 diff 0·직렬화 grep 일치 없음·배포본 `timeout 15` → 124(19c8741에서).
- SPEC에 더한 것: 사용자 답으로 순차 실행 전에 `_nctrans.txt`·`_maxLS.txt`를 지움. REQ-7에 없는 거절 하나(저장된 `PROJECT_PATH`가 서버 경로와 다르면 실패, C4.5·신경망과 같음).
- REQ-11 해석: 취소·저장 거절 뒤에는 설정이 그대로라 기존 규칙의 Show Rule을 남김.
- 감사: 1f10461..19c8741 차단 없음(N1~N8), 19c8741..b412f5d 차단 없음, b412f5d..4fda2bd 차단 없음. 마지막 버튼 크기 수정은 창을 이미지로 그려 확인했고 별도 감사는 하지 않음.
- AC-8 화면 확인: 첫 답은 1~7 pass이나 연관은 열 설정을 못 해 확인 불가(안내에 "열을 기준" 선택이 빠짐). 다시 확인한 답 "1. pass 2. pass 3. pass".
- AC-1: met
- AC-2: met
- AC-3: met
- AC-4: met
- AC-5: met
- AC-6: met
- AC-7: met
- AC-8: met
