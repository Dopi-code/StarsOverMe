# Stars Over Me

> 오늘 밤, 별이 가장 잘 보이는 곳을 찾아 주는 천체 관측 서비스

멋쟁이사자처럼 백엔드 27기 2차 프로젝트 · 2팀 아스트로코드

## 프로젝트 소개

별을 보러 가려면 날씨, 달의 밝기, 도시 불빛, 관측 장소를 각각 다른 곳에서 확인해야 합니다.
Stars Over Me는 이 정보를 모아 0~100점의 **관측지수**로 보여 주고, 밤하늘 사진을 기록하고 나누는 커뮤니티를 함께 제공합니다.

| 기능 | 내용 |
|---|---|
| 지도와 관측지수 | 지역별 관측지수와 인기 사진을 지도에서 확인 |
| 관측 명소 | 명소 검색, 주변 게시글 보기, 관심 관측지 등록 |
| 천문 정보 | 월령, 월출·월몰, 이달의 천문현상 |
| 커뮤니티 | 촬영 게시글, 댓글, 좋아요, 팔로우, 신고 |
| 채팅과 알림 | 1:1 실시간 채팅, 실시간 알림, 이메일 |
| 구독 | 월 4,900원 정기 결제, 결제 내역 조회, 해지 |
| 관리자 | 회원 정지, 신고 처리, 관측지수 수동 산정 |

## 차별화 기능

### 1. 7가지 데이터를 점수 하나로 바꾼 관측지수

| 구름량 | 광공해 | 월령 | 강수확률 | 습도 | 미세먼지 | 초미세먼지 |
|:---:|:---:|:---:|:---:|:---:|:---:|:---:|
| 30 | 20 | 15 | 15 | 10 | 5 | 5 |

- 날씨를 수집한 뒤 3시간마다 다시 계산합니다.
- 강수확률이 60% 이상이면 다른 조건이 좋아도 최대 20점으로 제한합니다.

### 2. 조건이 좋아지면 먼저 알려 주는 맞춤 알림 (유료)

- **관심 관측지**: 밤 8시~새벽 4시에 관측지수가 60점 이상이면 하룻밤에 한 번 알립니다.
- **천문현상**: 국내에서 볼 수 있는 유성우, 일식, 월식을 7일 전과 하루 전에 알립니다.

### 3. 사진으로 만드는 나만의 촬영 지도 (유료)

- 게시글에 올린 사진이 촬영 위치에 표시됩니다.
- 지도 공개 범위(전체, 팔로워, 비공개)와 사진별 표시 여부를 정할 수 있습니다.

### 4. 따라 찍을 수 있는 촬영 설정값 공유 (유료)

- 카메라, 렌즈, ISO, 조리개, 노출 값을 게시글과 함께 기록합니다.
- 설정값은 작성자와 유료회원에게만 보입니다.

## 기술 스택

### FE

| 구분 | 기술 |
|---|---|
| 화면 | Thymeleaf, HTML, CSS, JavaScript |
| 실시간 통신 | SockJS, STOMP, EventSource(SSE) |
| 외부 SDK | 카카오맵, 토스페이먼츠 |

### BE

| 구분 | 기술 |
|---|---|
| 언어, 프레임워크 | Java 25, Spring Boot 4.2.1 |
| 인증 | Spring Security, JWT(HttpOnly 쿠키) |
| 데이터 | Spring Data JPA, MySQL |
| 메시징, 실시간 | RabbitMQ, WebSocket(STOMP), SSE |
| API 문서 | springdoc-openapi(Swagger UI) |
| 테스트 | JUnit, Spring Boot Test |
| 배포, 모니터링 | Docker, Jenkins, Prometheus, Grafana |

### 외부 API

| 제공처 | 용도 |
|---|---|
| 기상청 | 기온, 습도, 강수확률 등 단기예보 |
| Open-Meteo | 구름량 |
| 에어코리아 | 미세먼지, 초미세먼지 |
| 한국천문연구원 | 월령, 월출·월몰, 천문현상 |
| Light Pollution Map | 광공해 |
| 한국관광공사 TourAPI | 관측 명소 |
| 토스페이먼츠 | 정기 결제 |
| Gmail SMTP | 인증 메일, 알림 메일 |

## 개발환경

박도영(본인)의 로컬 환경 기준입니다.

| 항목 | 버전 |
|---|---|
| OS | Windows 11 Pro |
| IDE | IntelliJ IDEA 2026.2.1 |
| JDK | Amazon Corretto 25 |
| 빌드 | Maven Wrapper (Maven 3.10.2) |
| DB | MySQL 26.7 |
| 메시지 브로커 | RabbitMQ 4 (Docker `rabbitmq:4-management`) |
| Docker | 29.10.1 |

## 실행 방법

JDK 25, MySQL 8.0 이상, Docker가 필요합니다. 명령어는 Windows PowerShell 기준입니다.

### 1. 프로젝트 내려받기

```powershell
git clone https://github.com/likelion-backendschool-10th/BEJV27-2st-2TEAM.git
cd BEJV27-2st-2TEAM
```

### 2. 환경변수 설정

```powershell
Copy-Item .envSample .env
```

`.env`에 값을 채웁니다. 이 파일은 Git에 올리지 않습니다.

| 변수 | 설명 | 비워 두면 |
|---|---|---|
| `DB_USERNAME`, `DB_PASSWORD` | MySQL 계정 | DB 연결 실패 |
| `PORT` | 서버 포트 (예: `8080`) | 포트를 직접 지정해야 함 |
| `JWT_SECRET` | JWT 서명 키, 영문 기준 32자 이상 | 서버가 켜지지 않음 |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Gmail 주소와 앱 비밀번호 | 인증 메일 발송 실패로 회원가입 불가 |
| `KAKAO_JAVASCRIPT_KEY` | 카카오맵 JavaScript 키 | 지도가 표시되지 않음 |
| `DATA_GO_KR_API_KEY` | 공공데이터포털 키 (기상청, 에어코리아) | 날씨 수집 불가 |
| `DATA_GO_KR_MOON_API_KEY` | 공공데이터포털 키 (천문연구원) | 월령, 천문현상 수집 불가 |
| `LIGHT_POLLUTION_API_KEY` | Light Pollution Map 키 | 광공해 값 갱신 불가 |
| `TOUR_API_KEY` | 한국관광공사 TourAPI 키 | 관측 명소 수집 불가 |
| `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY` | 토스페이먼츠 테스트 키 | 구독 결제 불가 |

카카오 개발자 콘솔에는 실행 주소(예: `http://localhost:8080`)를 등록해야 지도가 나옵니다.

### 3. 데이터베이스 준비

> **주의**: 두 파일 모두 `stars_over_me` DB의 기존 데이터를 지웁니다.

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source docs/db/schema.sql"
mysql -u root -p --default-character-set=utf8mb4 -e "source docs/db/dummy_data.sql"
```

지역 정보가 `dummy_data.sql`에 들어 있어서, 이 파일을 실행해야 날씨와 관측지수가 수집됩니다.
테스트 계정도 이 파일에서 확인할 수 있습니다. 게시글 사진 파일은 Git에 포함되어 있지 않습니다.

### 4. RabbitMQ 실행

채팅은 STOMP 플러그인과 `61613` 포트를 사용합니다.

```powershell
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 -p 61613:61613 rabbitmq:4-management
docker exec rabbitmq rabbitmq-plugins enable rabbitmq_stomp
```

### 5. 서버 실행

```powershell
.\mvnw.cmd spring-boot:run
```

- 서비스: `http://localhost:8080`
- API 문서: `http://localhost:8080/swagger-ui.html`

### 6. 테스트

실제 DB가 필요한 `StarsovermeApplicationTests`를 제외하고 실행합니다.

```powershell
.\mvnw.cmd test "-Dtest=!StarsovermeApplicationTests"
```

## 팀원과 역할

| 이름 | 담당 |
|---|---|
| 조성식 (팀장) | 구독, 정기 결제(토스페이먼츠), 결제 내역 |
| 박도영 | 회원, 인증(JWT, 이메일), 마이페이지, 관리자, 달·천문현상 데이터, 배포와 모니터링 |
| 박재범 | 댓글, 1:1 채팅, 관측 명소 |
| 박지훈 | 게시글, 좋아요, 신고, 날씨 데이터 |
| 정몽현 | 지도, 개인 촬영 지도 |
| 정현환 | 실시간 알림(SSE), 메일(RabbitMQ), 팔로우, 광공해, 관측지수 |

## 화면캡처

<!-- 캡처를 README.md 와 같은 폴더에 넣고, "준비 중"을 ![메인](메인페이지.png) 형식으로 바꿔 주세요. 파일 이름의 공백은 %20 으로 적습니다. -->

| 화면 | 경로 | 캡처 |
|---|---|---|
| 메인 (지도, 관측지수) | `/` | ![메인 (지도, 관측지수)](메인페이지.png) |
| 메인 지역 필터 | `/` | ![메인 지역 필터](메인페이지_지역필터.png) |
| 회원가입 | `/signup` | ![회원가입](회원가입.png) |
| 로그인 | `/login` | ![로그인](로그인.png) |
| 게시글 목록 | `/posts` | ![게시글 목록](게시판.png) |
| 게시글 상세 (촬영 설정값) | `/posts/{postId}` | ![게시글 상세 (촬영 설정값)](게시글%20상세.png) |
| 내 촬영 지도 | `/map` | ![내 촬영 지도](내%20지도.png) |
| 내 촬영 지도 (관심 관측지) | `/map` | ![내 촬영 지도 (관심 관측지)](내%20지도_관심%20관측지.png) |
| 관측 명소 상세 (근처 게시글) | `/spots/{spotId}` | ![관측 명소 상세 (근처 게시글)](명소와%20근처%20게시글.png) |
| 실시간 알림 | 모든 화면 상단 | ![실시간 알림](알림창.png) |
| 1:1 채팅 | `/chat-rooms/{chatRoomId}` | ![1:1 채팅](채팅.png) |
| 구독 | `/subscription` | ![구독](결제.png) |
| 카드 등록 | `/subscription` | ![카드 등록](카드등록.png) |
| 마이페이지 | `/mypage` | 준비 중 |
| 관리자 회원 관리 | `/admin/users` | ![관리자 회원 관리](관리자%20회원%20관리.png) |
| 관리자 신고 관리 | `/admin/reports` | ![관리자 신고 관리](관리자%20페이지.png) |
| 관리자 신고 게시글 확인 | `/admin/reports` | ![관리자 신고 게시글 확인](관리자%20게시글%20관리.png) |
| 관리자 API 관리 | `/admin/apis` | ![관리자 API 관리](관리자%20API%20관리.png) |
