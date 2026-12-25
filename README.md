# XM-Miner
Scenario based Data Mining (Machine Learning) Tool

## 1.	XM-Miner 개요
XM-Miner는 기존의 Mining Tool 과는 차별화 된 비즈니스 영역별, 도메인 중심적인 마이닝 도구로서 문제 중심적인 의사결정(Decision Making)과 CRM 전략(Strategy)을 수립하는데 매우 효과 적으로 사용될 수 있다.

### 1.1 개발 정보
+ 개발시기: 2000 ~ 2001년 초
+ 개발참여: 대우정보시스템, 연세대학교, 충북대학교

### 1.2 시스템 요구사항
+ JDK 21 (Gradle 툴체인이 Java 21을 씁니다)
+ 화면: Swing 데스크톱 앱이라 그래픽 화면이 있어야 합니다
+ Chart: JFreeChart 1.5.6 (Gradle이 Maven Central에서 받습니다)
+ DB: Oracle 19c만 지원합니다. JDBC 드라이버 ojdbc17 23.26.4.0.0을 Gradle이 Maven Central에서 받고, 배포본 `lib/`에 함께 들어갑니다. 접속 URL은 `jdbc:oracle:thin:@`로 시작해야 합니다(예: `jdbc:oracle:thin:@//127.0.0.1:1521/ORCL`)

+ 폴더구조  
![folder tree](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_folder.png?raw=true)

+ Release: [XM-Miner v1.0](https://github.com/wall72/XM-Miner/releases/tag/1.0)
+ Release: [XM-Miner v1.5](https://github.com/wall72/XM-Miner/releases/tag/1.5)
(화장품회사 적용 버전으로 일시적으로 NICE-Miner 라고 이름변경됨)

### 1.3 빌드와 실행
저장소 루트에서 Gradle 래퍼로 실행합니다. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 씁니다.

```sh
./gradlew build                      # 컴파일, 테스트, jar
./gradlew test                       # 테스트만
./gradlew :xm-client:run             # 앱 실행
./gradlew :xm-client:run -PminerDir=/path/to/home   # 다른 앱 홈으로 실행
./gradlew :xm-client:installDist     # 배포본 만들기
```

`:xm-client:installDist`는 `xm-client/build/install/xm-client/`에 배포본을 만듭니다. `bin/xm-client`(Windows는 `bin/xm-client.bat`)로 앱을 띄웁니다.

+ 화면 언어: 기본은 영문입니다. 한국어 메뉴로 띄우려면 `./gradlew :xm-client:run --args=1`처럼 인자 `1`을 넘깁니다(배포본은 `bin/xm-client 1`).
+ Linux에서는 화면 언어와 상관없이 한글 폰트가 있어야 합니다(예: Debian·Ubuntu의 `fonts-nanum` 패키지). 영문으로 띄워도 일부 대화상자에 아직 한글 문구가 남아 있어서, 폰트가 없으면 그 글자가 네모로 보입니다.
+ `-PminerDir`에 상대 경로를 주면 셸의 작업 폴더가 아니라 저장소 루트를 기준으로 풉니다.

### 1.4 앱 홈(사용자 데이터 폴더)
앱은 프로젝트, 작업 파일, 설정을 앱 홈에 둡니다. 기본 위치는 사용자 홈 아래 `.xmminer` 폴더(`~/.xmminer`)이고, 처음 실행할 때 없는 폴더와 파일만 만듭니다.

+ `~/.xmminer/xmfiles`: 분석할 CSV 파일을 여기에 둡니다. 파일 X노드 대화상자가 이 폴더를 보여 줍니다.
  CSV 인코딩은 UTF-8과 CP949(엑셀 'CSV(쉼표로 분리)') 중 하나를 자동으로 판별하고, 파일 앞의 UTF-8 BOM은 무시합니다.
+ `~/.xmminer/xmminer/user`: 프로젝트와 작업 파일
+ `~/.xmminer/xmminer/xmlib/xmlibmeta`: 라이브러리 메타 파일(앱에 든 파일을 복사)
+ `~/.xmminer/environment.properties`: 위 두 폴더(`DIR0`, `DIR1`) 설정

앱 홈을 바꾸려면 시스템 속성 `minerdir`를 넘깁니다. Gradle로 실행할 때는 `-PminerDir=<폴더>`, 배포본으로 실행할 때는 `JAVA_OPTS="-Dminerdir=<폴더>" bin/xm-client`처럼 씁니다. 앱 홈을 만들 수 없으면 경로와 원인을 알리고 종료 코드 1로 끝납니다.

DB Extract 노드에 저장하는 DB 비밀번호는 AES-256-GCM 암호문으로 프로젝트의 메타 파일에 씁니다. 키 파일은 앱 홈 밖의 `~/.xmminer-secret/secret.key`이고, 비밀번호를 처음 암호화할 때 만들며 소유자만 읽고 쓸 수 있습니다. 앱 홈을 바꿔도 키 파일 위치는 그대로입니다.

+ 막는 것: 메타 파일, 프로젝트 폴더, 앱 홈만 유출됐을 때 비밀번호가 읽히는 것
+ 못 막는 것: 같은 계정의 다른 프로그램, 관리자, 사용자 홈이나 디스크 전체의 유출, 앱과 Oracle 사이의 도청
+ 접속 URL과 로그인 ID는 평문입니다. `/mnt/c`처럼 POSIX 권한이 적용되지 않는 곳에서는 키 파일의 소유자 전용 권한이 보장되지 않습니다.
+ 키 파일을 잃거나 PC를 옮기면 저장한 비밀번호를 읽지 못합니다. 노드의 Properties를 열어 다시 로그인하면 됩니다.
+ 이전 판에서 평문으로 저장한 비밀번호는 그 프로젝트의 DB Extract 노드의 Properties를 열거나 실행할 때 암호문으로 바뀝니다. 그 전에 복사해 둔 사본에는 평문이 남으니, 걱정되면 DB 비밀번호를 바꿉니다.
+ 암호문으로 바뀐 프로젝트를 이전 판에서 열면 다시 로그인해야 합니다. 로그인 창에서 New를 눌러야 입력할 수 있고, 이때 선택해 둔 열은 초기화됩니다.

### 1.5 라이선스
XM-Miner는 MIT 라이선스(`LICENSE`)입니다. 차트에 쓰는 JFreeChart 1.5.6은 LGPL 라이브러리이고 고치지 않은 jar로 함께 배포합니다. 고지는 `NOTICE`, LGPL 원문은 `licenses/jfreechart-licence-LGPL.txt`에 있고, 배포본 루트에도 같은 파일이 들어갑니다. DB X노드가 쓰는 Oracle JDBC 드라이버(ojdbc17)도 고치지 않은 jar로 함께 배포하며, Oracle Free Use Terms and Conditions 원문은 `licenses/FUTC-ojdbc.txt`에 있습니다.

## 2. XM-Miner 구성

### 2.1 XM-Miner Architecture
XM-Miner는 JDK1.2.2, Swing, Visibroker 4.0 에 기반하여 만들어진 100% Pure Java Application으로서 현재 Windows NT, 98, 2000 상에서 작동한다. XM-Miner의 개발된 전체적인 아키텍쳐는 다음과 같다.

![architecture](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic00.png?raw=true)  

### 2.2	XM-Miner 의 메뉴 구성
XM-Miner의 메뉴 구성은 File, Edit, Draw, Run, Help등의 주 메뉴와 Draw에서는 Data의 마이닝을 초기화 하기위한 Data Extractor 부분과, Data Manager부분, 마이닝 알고리즘(Algorithm)으로 구성되어 있다.

![menu tree](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic01.png?raw=true)  

### 2.3 XM-MIner 주요 기능
#### 1) Data Access
+	DB Access 지원 (Oracle 19c, Oracle JDBC 드라이버 ojdbc17)
+	파일 데이터 Access 지원 (CSV 외에 기타 구분자로 분리되는 파일)

#### 2) Data preparation
+	Sampling: 데이터 샘플링 (Random Sampling : 샘플링 숫자와 퍼센트에 따른 샘플링 제공)
+	Partitioning: 데이터 분할 (Random Sampling : 데이터 수와 퍼센트에 따른 파티셔닝 제공)
+	Transform: 데이터 변환 (Unique Value Filtering, Binary Mapping, Date 타입 변환)
+	Column Computing: 계산된 컬럼 추가 (Computed Column, Summarization Column)

#### 3)  Mining Method
+	Decision Tree ( C4.5 Algorithm을 이용)
의사결정트리는 데이터의 클러스터링(Clustering)이나 분류(Classification), 결과 예측을 위해 자주 사용되는 알고리즘이다

+	Association Rules ( Apriori Algorithm을 이용 )
데이터베이스에서 알려져 있지 않는 숨겨진 패턴을 탐사하는 연구 중에서 연관 규칙에 대해 가장 많은 연구가 이뤄졌고, 이런 연관 규칙 알고리즘에 의해 새로운 패턴을 찾아내고 있다. 연관 규칙이란 한 항목 그룹과 다른 항목 그룹 사이에 존재하는 강한 연관성을 찾아내는 마이닝 기법을 말한다. 예를 들면 앞서 잠시 언급한 미국의 편의점 체인에서 아기 기저귀를 사러 온 아빠들은 맥주팩 6개를 함께 사는 경향이 있다는 것과 같은 패턴을 찾아내는 것을 말한다.

+	Neural Network ( Backpropagation )
매우 복잡한 구조를 가진 데이터들 사이의 관계나 패턴을 찾아내는 유연한 비선형 모형(Flexible nonlinear Model)의 하나로, 신경생리학과의 유사성 때문에 일반적으로 다른(통계적) 예측모형에 비해 흥미롭게 여겨지고 있다. 이러한 신경망 모형은 고객의 신용평가, 불량거래의 색출, 의료진단예측, 우량고객의 선정, 타겟 마케팅의 여러 주제(DM, TM)등을 비롯한 여러 분야에 적용될 수가 있는데, 주로 교사학습에 적용되어 목적변수(target)에 대한 예측(Prediction)이나 분류(Classification)를 목적으로 감춰진 패턴을 찾고 이를 일반화하는데 이용된다. XM-Miner 에선 역전파(Back Propagation) 알고리즘을 사용하였다.

+	Sequence Rules ( Sequence Rule Algorithm)
트렌드를 식별해 내기 위해 일정시간 동안의 레코드를 분석하여 순서 패턴을 찾아내는 데이터 마이닝 기법으로 Association Rule의 응용의 한가지이며, 역시 Apriori 알고리즘을 사용하였다.

+	Episode Rule Learning (Episode Rule Algorithm)
시간의 순서에 따라 발생한 이벤트 리스트를 일정한 순서로 자주 발생하는 순서 패턴을 찾아내는 데이터 마이닝 기법이다.

+	Regression
데이터들의 연속적인 수가 값을 가질 경우 이러한 데이터들을 선으로 연결하여 선상에 존재하는 값으로 존재하지 않는 데이터를 예측하는 통계 기법이다.

#### 4) Output Visualization
+	Chart
데이터 마이닝 결과를 쉽고 빠른 의사 결정을 위한 다양한 차트를 제공한다.

## 3. 주요 화면

![screenshot #01](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic02.png?raw=true)  

![screenshot #02](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic03.png?raw=true)  

![screenshot #03](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic04.png?raw=true)  

![screenshot #04](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic05.png?raw=true)  

![screenshot #05](https://github.com/wall72/wall72.github.io/blob/master/images/xmminer_pic06.png?raw=true)  
