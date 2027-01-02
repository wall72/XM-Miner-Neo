# XM-Miner Neo

데이터를 읽고, 다듬고, 분석하는 과정을 화면에서 노드로 이어 실행하는 시나리오 기반 데이터 마이닝 데스크톱 도구입니다. 2000~2001년에 만든 Java 1.2/1.3 애플리케이션 XM-Miner를 Java 21과 Gradle로 옮겼습니다.

XM-Miner의 개요, 개발 배경, 당시 아키텍처와 메뉴 구성, 알고리즘 설명, 화면 이미지, 1.0·1.5 릴리스는 원본 저장소 **[wall72/XM-Miner](https://github.com/wall72/XM-Miner)** 에 있습니다.

사용 방법은 **[사용 설명서](docs/manual.ko.md)** 를 보세요.

## 1. 현재 상태

- 버전은 2.0.0-alpha.1이고, 정식 2.0.0 전의 사전 배포판입니다(원본 XM-Miner의 마지막 버전은 1.5). 배포본은 [Releases](https://github.com/wall72/XM-Miner-Neo/releases)에서 받습니다. 사용 설명서(`docs/manual.ko.md`)도 들어 있습니다.
- Swing 데스크톱 앱이 앱 안에서 Spring Boot REST 서버를 함께 띄웁니다. 서버는 `127.0.0.1`의 빈 포트에만 열리고, 따로 설치하거나 실행할 서버는 없습니다.
- 원본의 Visibroker(CORBA) 구성은 쓰지 않습니다.
- 차트는 JFreeChart, DB 접속은 Oracle JDBC 드라이버를 씁니다.

원본에 있던 결함 중 2.0.0에서 고친 주요 항목입니다.

- Sequence rule이 시각 순서를 따르지 않거나 규칙을 빠뜨리던 문제
- 노드 실행이 실패해도 안내가 없거나 성공 색으로 남던 문제
- CSV에 잘못된 줄이 있으면 추출한 행이 다른 행의 값으로 바뀔 수 있던 문제
- 다시 연 프로젝트에서 Data Query가 실행되지 않던 문제
- 프로젝트 저장이 실패해도 종료하거나 다른 프로젝트를 열던 문제

아직 남아 있는 문제와 확인하지 못한 항목은 [7장](#7-알려진-문제와-확인하지-못한-것)에 있습니다.

## 2. 기능

| 구분 | 노드 |
|---|---|
| 데이터 읽기 | Extract from file(CSV 등 구분자 파일), Extract from DB(Oracle) |
| 데이터 준비 | Partitioning, Sampling, Column Compute, Column Select, Data Query |
| 분석 | Regression, Association rule, Sequence rule, Episode rule, C4.5 의사결정나무, Neural network |
| 결과 | Data(표, 통계, 차트) |

`Draw > Add` 메뉴나 왼쪽 노드 도구 모음에서 노드를 놓고, Data 노드를 사이에 두어 연결한 뒤 `Run` 메뉴로 실행합니다. 작업은 `.xmf` 프로젝트 파일로 저장합니다. 노드별 설정과 주의할 점은 [사용 설명서](docs/manual.ko.md#5-노드별-사용법)에 있습니다.

## 3. 요구사항

- JDK 21
- 그래픽 화면(Swing)
- DB를 쓸 때는 Oracle 19c. 접속 URL은 `jdbc:oracle:thin:@`로 시작해야 합니다(예: `jdbc:oracle:thin:@//127.0.0.1:1521/ORCL`).
- Linux에서는 한글 폰트(예: Debian·Ubuntu의 `fonts-nanum`)

의존 라이브러리는 Gradle이 Maven Central에서 받습니다(버전은 `gradle/libs.versions.toml`).

## 4. 빌드와 실행

저장소 루트에서 Gradle 래퍼로 실행합니다. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 씁니다.

```sh
./gradlew build                      # 컴파일, 테스트, jar
./gradlew test                       # 테스트만
./gradlew :xm-client:run             # 앱 실행(영문 화면)
./gradlew :xm-client:run --args=ko   # 한글 화면으로 실행
./gradlew :xm-client:run -PminerDir=/path/to/home   # 다른 앱 홈으로 실행
./gradlew :xm-client:installDist     # 배포본 만들기
```

- `installDist`는 `xm-client/build/install/xm-client/`에 배포본을 만듭니다. `bin/xm-client`(Windows는 `bin/xm-client.bat`)로 띄우고, 한글 화면은 `bin/xm-client ko`입니다.
- 언어 인자는 `en`(기본값)과 `ko`입니다. 그 밖의 값은 사용법을 출력하고 영문으로 실행합니다.
- 화면 문구는 실행 언어를 따릅니다. 결과 테이블에 저장되는 문구, 매개변수명·통계 기호, 회귀분석 계산 단계의 진행 설명은 한글 화면에서도 영문입니다.
- 앱 홈(기본값 `~/.xmminer`)을 바꾸려면 시스템 속성 `minerdir`를 넘깁니다. Gradle에서는 `-PminerDir`를 쓰고, 상대 경로는 저장소 루트를 기준으로 풉니다. 배포본에서는 `JAVA_OPTS="-Dminerdir=<폴더>" bin/xm-client`처럼 씁니다.
- 로그는 파일로 저장하지 않고 앱을 실행한 콘솔에만 출력합니다. INFO는 표준 출력, WARN과 ERROR는 표준 오류로 나갑니다. 자세한 추적 로그(DEBUG)는 기본으로 꺼져 있고, 배포본을 `JAVA_OPTS="-Dxm.log.level=DEBUG" bin/xm-client`로 실행하면 표준 출력에 함께 나옵니다.

### 처음 실행

앱을 한 번 실행한 뒤 `xmfiles/`의 예제 CSV를 `~/.xmminer/xmfiles`에 복사합니다. 그다음 [따라 하기](docs/manual.ko.md#4-따라-하기-회귀분석)를 보면서 파일 읽기부터 회귀분석 결과 보기까지 해 볼 수 있습니다.

## 5. 모듈

| 모듈 | 내용 |
|---|---|
| `xm-core` | 테이블, 메타 파일 등 공용 데이터 구조 |
| `xm-api` | 클라이언트와 서버가 주고받는 형식 |
| `xm-server` | REST 서버와 마이닝 알고리즘 |
| `xm-client` | Swing 화면과 배포본 |

## 6. 데이터와 보안

- **앱 홈**: 프로젝트, 작업 파일, 설정은 앱 홈 `~/.xmminer`에 둡니다.
- **DB 비밀번호**: 암호화해서 저장합니다. 키 파일은 앱 홈 밖의 `~/.xmminer-secret/secret.key`입니다.
  - 막는 것: 메타 파일, 프로젝트 폴더, 앱 홈만 유출됐을 때 비밀번호가 읽히는 것
  - 못 막는 것: 같은 계정의 다른 프로그램, 관리자, 사용자 홈이나 디스크 전체의 유출, 앱과 Oracle 사이의 도청
  - 접속 URL과 로그인 ID는 평문으로 저장합니다.
- **프로젝트 파일**: 출처를 모르는 `.xmf` 파일은 열지 마세요. 열 때 하는 검사가 모든 위험을 막지는 못합니다.

폴더 구성, 키 파일을 잃었을 때 할 일, 이전 버전에서 저장한 비밀번호는 [사용 설명서](docs/manual.ko.md#6-프로젝트와-데이터-저장-위치)에 있습니다.

## 7. 알려진 문제와 확인하지 못한 것

### 확인하지 못한 것

- DB 기능은 실제 Oracle 19c에 접속해 확인한 적이 없습니다.

### 이전 버전에서 만든 프로젝트

- 이전 버전에서 실행한 Sequence rule의 규칙은 틀리거나 빠진 것이 있을 수 있습니다. 저장된 규칙은 자동으로 바뀌지 않으니 노드를 다시 실행해야 합니다.
- DATE 컬럼이 2개 이상인 파일을 이전 버전에서 추출했다면 뒤따르는 값이 깨져 읽힐 수 있습니다. 저장된 데이터는 자동으로 고쳐지지 않으니 파일 노드를 다시 실행해야 합니다.
- 컬럼 수나 값의 형식이 맞지 않는 줄이 있는 파일을 이전 버전에서 추출했다면 일부 행이나 모든 행이 다른 행의 값으로 저장되었을 수 있습니다. 파일 노드와 그 뒤의 노드를 다시 실행해야 합니다.
- 이전 버전에서 실행한 뒤 저장한 프로젝트 중 일부는 열리지 않을 수 있습니다. 이때 콘솔에 `Refused class: <이름>`이 남습니다.
- 이전 버전에서 저장한 프로젝트의 Data Query 노드에는 조건이 저장되어 있지 않습니다. 실행하면 안내하고 멈추니, 노드의 Properties를 열어 조건을 다시 입력하고 `Save`나 `Delete`(한글 화면에서는 `저장`, `삭제`)를 누릅니다.
- 반대로 Column Compute나 Episode rule 노드가 든 프로젝트는 그 노드가 없는 이전 버전에서 열리지 않습니다.

### 실행과 중지

- 다음 경우에는 노드를 실행해도 안내 없이 회색으로 남습니다. 설정을 저장했는지 확인하고 잠시 뒤에 다시 실행합니다.
  - 설정하지 않은 Association rule, Sequence rule, C4.5, Neural network
  - 이전 실행이 아직 끝나지 않은 Association rule, Sequence rule, C4.5, Regression, DB 추출
- 파일 추출이나 Data Query가 실패하거나 도중에 취소되면 출력 Data에 이전 결과와 새 결과가 섞여 있을 수 있습니다. 노드를 다시 실행해 끝까지 마칩니다.
- Sequence rule과 C4.5는 진행 창에서 `Cancel`(한글 화면에서는 `취소`)을 눌러도 계산이 멈추지 않습니다. C4.5는 취소해도 계산이 끝나면 성공으로 표시됩니다.
- 반복 구매가 많은 데이터에서는 Sequence rule이 길이 한도로 실패하기까지 오래 걸릴 수 있습니다.
- 파일 추출 진행 창을 X로 닫아도 추출은 백그라운드에서 계속됩니다. 취소하거나 닫은 직후 다시 실행하면 실행 오류가 날 수 있으니 잠시 뒤에 실행합니다.

### 프로젝트 저장

- 프로젝트를 열지 않은 상태에서 `File > Save as...`를 쓰면 저장되지 않고 안내도 뜨지 않습니다(콘솔에 예외만 남습니다). `File > New`나 `Open`으로 프로젝트를 먼저 엽니다.
- 프로젝트 저장은 기존 파일에 바로 덮어씁니다. 저장이 도중에 실패하면 파일이 손상될 수 있으니 중요한 프로젝트는 사본을 둡니다.

## 8. 라이선스

XM-Miner는 MIT 라이선스(`LICENSE`)입니다. JFreeChart(LGPL)와 Oracle JDBC 드라이버 ojdbc17(Oracle Free Use Terms and Conditions)은 고치지 않은 jar로 함께 배포합니다. 고지는 `NOTICE`, 라이선스 원문은 `licenses/`에 있고, 배포본에도 같은 파일이 들어갑니다.
