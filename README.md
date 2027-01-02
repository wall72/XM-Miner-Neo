# XM-Miner Neo

시나리오 기반 데이터 마이닝 데스크톱 도구입니다. 2000~2001년에 만든 Java 1.2/1.3 애플리케이션 XM-Miner를 Java 21과 Gradle로 옮긴 저장소입니다.

XM-Miner의 개요, 개발 배경, 당시 아키텍처와 메뉴 구성, 알고리즘 설명, 화면 이미지, 1.0·1.5 릴리스는 원본 저장소 **[wall72/XM-Miner](https://github.com/wall72/XM-Miner)** 에 있습니다.

## 1. 현재 상태

- 버전은 2.0.0입니다(원본 XM-Miner의 마지막 버전은 1.5).
- Swing 데스크톱 앱이 앱 안에서 Spring Boot REST 서버를 함께 띄웁니다. 서버는 `127.0.0.1`의 빈 포트에만 열리고, 따로 설치하거나 실행할 서버는 없습니다.
- 원본의 Visibroker(CORBA) 구성은 쓰지 않습니다.
- 차트는 JFreeChart, DB 접속은 Oracle JDBC 드라이버를 씁니다.
- 알려진 문제와 확인하지 못한 항목은 [6장](#6-알려진-문제와-확인하지-못한-것)에 있습니다.

원본에 있던 결함 중 2.0.0에서 고친 주요 항목입니다.

- Sequence Rule이 시각 순서를 따르지 않거나 규칙을 빠뜨리던 문제
- 노드 실행이 실패해도 안내가 없거나 성공 색으로 남던 문제
- 프로젝트 저장이 실패해도 종료하거나 다른 프로젝트를 열던 문제

## 2. 기능

`Draw > Add` 메뉴나 왼쪽 노드 도구 모음에서 노드를 놓고 연결해 분석 흐름을 만듭니다.

| 구분 | 노드 |
|---|---|
| 데이터 읽기 | Extract from File(CSV 등 구분자 파일), Extract from DB(Oracle) |
| 데이터 준비 | Partitioning, Sampling, Column Compute, Column Select, Data Query |
| 분석 | Regression, Association Rule, Sequence Rule, C4.5 의사결정나무, Neural Network |
| 결과 | Data(표, 통계, 차트) |

차트 창의 우클릭 메뉴에는 속성 편집(Properties) 항목이 없습니다.

실행은 `Run` 메뉴의 `Run`, `Rerun`, `Run to here`, `Run alone`을 씁니다. 작업은 `.xmf` 프로젝트 파일로 저장합니다.

### CSV의 따옴표

Extract from File 노드는 구분 문자로 나눈 필드 전체를 감싼 `"`를 벗겨 읽습니다. 컬럼명, 값, 헤더 파일의 컬럼명과 Enumeration 값에 같은 규칙을 씁니다.

- 따옴표 안의 구분 문자는 자르지 않고, `""`는 `"` 한 글자입니다. 예: `"a,b",c`는 `a,b`와 `c`입니다.
- 짝이 맞지 않거나 필드 일부만 감싼 `"`는 그대로 둡니다. 여러 줄에 걸친 따옴표 필드는 지원하지 않습니다.
- 표와 통계를 CSV로 내보낼 때는 구분 문자, `"`, 개행이 든 값만 다시 `"`로 감쌉니다.

이전 판에서 저장한 프로젝트에 따옴표가 든 이름이나 값이 남아 있으면 다시 설정해야 합니다.

- 저장한 Enumeration 값 목록에 `"`가 있으면 벗겨 읽은 값과 맞지 않아 그 행이 오류 행(`.err`)으로 빠집니다. 컬럼 정보 창에서 값 목록을 고치거나 모두 지웁니다. 모두 지우면 추출하면서 데이터에서 다시 모읍니다.
- 아래쪽 노드가 `"age"`처럼 따옴표가 든 컬럼명을 기억하면, 다시 추출한 뒤 그 노드의 설정을 다시 합니다.

### Column Compute의 수식

Column Compute 노드는 수식으로 계산한 실수(REAL) 컬럼 하나를 입력 표의 끝에 더합니다. 예: `(age*3)`

- 사칙연산, 괄호와 설정 창에 있는 함수를 씁니다. 글자·숫자·`_`로만 되고 숫자로 시작하지 않는 컬럼명은 그대로, 그 밖의 컬럼명은 `[컬럼명]`으로 씁니다.
- 문자(STRING) 컬럼의 값도 숫자로 읽어 계산합니다. 빈 셀, 숫자가 아닌 값, 0으로 나누기처럼 계산할 수 없는 행은 새 컬럼만 빈 셀로 둡니다.
- 새 컬럼에 빈 셀이 있으면 데이터 노드의 통계와 Regression이 실패합니다.
- 이름이나 수식을 바꿔 저장하면 이 노드의 이전 결과가 지워집니다. 노드를 다시 실행해야 합니다.

## 3. 요구사항

- JDK 21
- 그래픽 화면(Swing)
- DB를 쓸 때는 Oracle 19c. 접속 URL은 `jdbc:oracle:thin:@`로 시작해야 합니다(예: `jdbc:oracle:thin:@//127.0.0.1:1521/ORCL`).
- Linux에서는 한글 폰트(예: Debian·Ubuntu의 `fonts-nanum`). 화면 문구는 실행 언어를 따릅니다. 결과 테이블에 저장되는 문구, 매개변수명·통계 기호, 회귀분석 계산 단계의 진행 설명은 한글 화면에서도 영문입니다.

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
- `-PminerDir`의 상대 경로는 저장소 루트를 기준으로 풉니다.

처음 써 볼 때는 `xmfiles/`의 예제 CSV를 `~/.xmminer/xmfiles`에 복사합니다. 그다음 Extract from File 노드를 놓고 데이터 노드와 분석 노드를 연결합니다.

파일 노드의 설정을 바꾼 뒤에는 **아래쪽 노드의 Properties를 한 번 연 다음** 실행합니다. 그러지 않으면 `Crtical change found at …` 안내가 뜨고 실행되지 않을 수 있습니다.

### 모듈

| 모듈 | 내용 |
|---|---|
| `xm-core` | 테이블, 메타 파일 등 공용 데이터 구조 |
| `xm-api` | 클라이언트와 서버가 주고받는 형식 |
| `xm-server` | REST 서버와 마이닝 알고리즘 |
| `xm-client` | Swing 화면과 배포본 |

## 5. 데이터와 보안

### 앱 홈

앱은 프로젝트, 작업 파일, 설정을 앱 홈에 둡니다. 기본 위치는 `~/.xmminer`이고, 처음 실행할 때 없는 폴더와 파일만 만듭니다.

- `~/.xmminer/xmfiles`: 분석할 CSV 파일. UTF-8과 CP949를 자동으로 판별하고 UTF-8 BOM은 무시합니다.
- `~/.xmminer/xmminer/user`: 프로젝트와 작업 파일
- `~/.xmminer/xmminer/xmlib/xmlibmeta`: 라이브러리 메타 파일
- `~/.xmminer/environment.properties`: 위 두 폴더(`DIR0`, `DIR1`) 설정

앱 홈을 바꾸려면 시스템 속성 `minerdir`를 넘깁니다. 배포본에서는 `JAVA_OPTS="-Dminerdir=<폴더>" bin/xm-client`처럼 씁니다. 앱 홈을 만들 수 없으면 경로와 원인을 알리고 종료 코드 1로 끝납니다.

### DB 비밀번호

Extract from DB 노드에 저장하는 비밀번호는 AES-256-GCM 암호문으로 프로젝트의 메타 파일에 씁니다. 키 파일은 앱 홈 밖의 `~/.xmminer-secret/secret.key`이고, 비밀번호를 처음 암호화할 때 만들며 소유자만 읽고 쓸 수 있습니다. 앱 홈을 바꿔도 키 파일 위치는 그대로입니다.

- 막는 것: 메타 파일, 프로젝트 폴더, 앱 홈만 유출됐을 때 비밀번호가 읽히는 것
- 못 막는 것: 같은 계정의 다른 프로그램, 관리자, 사용자 홈이나 디스크 전체의 유출, 앱과 Oracle 사이의 도청
- 접속 URL과 로그인 ID는 평문입니다. `/mnt/c`처럼 POSIX 권한이 적용되지 않는 곳에서는 키 파일의 소유자 전용 권한이 보장되지 않습니다.
- 키 파일을 잃거나 PC를 옮기면 저장한 비밀번호를 읽지 못합니다. 노드의 Properties를 열어 다시 로그인합니다.
- 이전 판에서 평문으로 저장한 비밀번호는 그 노드의 Properties를 열거나 실행할 때 암호문으로 바뀝니다. 그 전에 복사해 둔 사본에는 평문이 남으니, 걱정되면 DB 비밀번호를 바꿉니다.
- 암호문으로 바뀐 프로젝트를 이전 판에서 열면 다시 로그인해야 합니다. 로그인 창에서 New(한글 화면에서는 `신규`)를 눌러야 입력할 수 있고, 이때 선택해 둔 열은 초기화됩니다.

### 프로젝트 파일

`.xmf`는 Java 직렬화 파일이라, 열 때 허용 목록에 있는 클래스만 읽습니다. 목록에 없는 클래스가 있으면 열지 않고 콘솔에 `Refused class: <이름>`을 남깁니다. 이 검사가 모든 위험을 막지는 않으므로, 출처를 모르는 프로젝트 파일은 열지 마세요.

## 6. 알려진 문제와 확인하지 못한 것

- 이전 판에서 실행한 Sequence Rule의 규칙은 틀리거나 빠진 것이 있을 수 있습니다. 저장된 규칙은 자동으로 바뀌지 않으니 다시 실행해야 합니다.
- DATE 컬럼이 2개 이상인 파일을 이전 판에서 추출했다면 뒤따르는 값이 깨져 읽힐 수 있습니다. 저장된 데이터는 자동으로 고쳐지지 않으니 파일 노드를 다시 실행해야 합니다.
- DB 기능은 실제 Oracle 19c에 접속해 확인한 적이 없습니다.
- 반복 구매가 많은 데이터에서는 Sequence Rule이 길이 한도로 실패하기까지 오래 걸릴 수 있습니다. Sequence Rule과 C4.5의 Stop은 계산을 멈추지 못합니다.
- 데이터 준비 노드(Partitioning, Sampling, Column Select, Data Query)의 실행 실패는 안내 없이 지나갈 수 있습니다. Column Compute는 실패를 안내합니다.
- 파일 추출을 중지하거나 진행 창을 닫은 직후 바로 다시 실행하면 콘솔 예외가 날 수 있습니다. 잠시 뒤에 실행합니다.
- 프로젝트를 열지 않은 상태의 File > Save As는 콘솔 예외만 남깁니다.
- 프로젝트 저장은 기존 파일에 바로 덮어씁니다. 저장이 도중에 실패하면 파일이 손상될 수 있으니 중요한 프로젝트는 사본을 둡니다.
- 이전 판에서 실행한 뒤 저장한 프로젝트 중 일부는 `Refused class:`로 열리지 않을 수 있습니다.

## 7. 라이선스

XM-Miner는 MIT 라이선스(`LICENSE`)입니다. JFreeChart(LGPL)와 Oracle JDBC 드라이버 ojdbc17(Oracle Free Use Terms and Conditions)은 고치지 않은 jar로 함께 배포합니다. 고지는 `NOTICE`, 라이선스 원문은 `licenses/`에 있고, 배포본에도 같은 파일이 들어갑니다.
