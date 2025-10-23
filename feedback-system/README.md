# 🎓 실시간 강의 피드백 시스템

Spring Boot + WebSocket 기반의 실시간 강의 피드백 수집 및 대시보드 시스템입니다.

## 📋 주요 기능

### 학생 화면
- 🎥 **화면 공유**: 강의 화면을 실시간으로 공유
- 💬 **실시간 피드백**: 4가지 타입의 피드백 전송
  - 👍 좋아요
  - 🤔 모르겠어요  
  - ❓ 질문 있어요
  - 🤯 어려워요
- 📸 **자동 스크린샷**: 피드백 전송 시 자동으로 화면 캡처

### 교수자 대시보드
- 📊 **실시간 모니터링**: WebSocket을 통한 실시간 피드백 수신
- 🖼️ **스크린샷 확인**: 학생들이 보낸 화면 캡처 이미지 확인
- ⏱️ **타임스탬프**: 강의 시작 후 경과 시간 자동 계산
- 📈 **피드백 히스토리**: 모든 피드백 내역 확인

## 🛠️ 기술 스택

### Backend
- **Spring Boot 2.7.18**
- **Spring WebSocket** (STOMP over WebSocket)
- **SockJS** (WebSocket 폴백 지원)
- **Lombok**

### Frontend
- **Vanilla JavaScript** (ES6+)
- **Tailwind CSS**
- **WebRTC API** (Screen Capture)
- **STOMP.js + SockJS Client**

## 📁 프로젝트 구조

```
feedback-system/
├── src/
│   ├── main/
│   │   ├── java/com/example/feedbackcapture/
│   │   │   ├── FeedbackCaptureApplication.java    # 메인 애플리케이션
│   │   │   ├── config/
│   │   │   │   ├── WebSocketConfig.java           # WebSocket 설정
│   │   │   │   └── WebConfig.java                 # Web MVC 설정
│   │   │   ├── controller/
│   │   │   │   └── FeedbackController.java        # 피드백 API 컨트롤러
│   │   │   ├── dto/
│   │   │   │   ├── CaptureRequest.java            # 피드백 요청 DTO
│   │   │   │   └── FeedbackNotification.java      # 피드백 알림 DTO
│   │   │   └── service/
│   │   │       └── StorageService.java            # 파일 저장 서비스
│   │   └── resources/
│   │       ├── application.yml                     # 애플리케이션 설정
│   │       └── static/
│   │           ├── index.html                      # 메인 화면
│   │           └── js/
│   │               └── app.js                      # 프론트엔드 로직
│   └── test/
├── pom.xml                                         # Maven 설정
├── build.gradle                                    # Gradle 설정 (선택)
└── README.md
```

## 🚀 시작하기

### 1. 사전 요구사항
- **Java 11** 이상
- **Maven 3.6+** 또는 **Gradle 7.0+**
- 최신 웹 브라우저 (Chrome, Firefox, Edge 등)

### 2. 프로젝트 클론 및 빌드

```bash
# 프로젝트 디렉토리로 이동
cd feedback-system

# Maven 사용 시
mvn clean install

# Gradle 사용 시  
./gradlew build
```

### 3. 애플리케이션 실행

```bash
# Maven
mvn spring-boot:run

# Gradle
./gradlew bootRun

# 또는 JAR 파일 직접 실행
java -jar target/feedback-capture-1.0.0.jar
```

### 4. 브라우저에서 접속

```
http://localhost:8080
```

## 📖 사용 방법

### 학생 화면에서 피드백 보내기

1. **강의 ID 입력**: 강의 식별자를 입력합니다 (예: `LECTURE-2025-001`)
2. **화면 공유 시작**: "화면 공유 시작" 버튼 클릭
3. **공유할 화면 선택**: 브라우저에서 공유할 화면/탭/창 선택
4. **피드백 전송**: 4가지 피드백 버튼 중 하나를 클릭하여 피드백 전송

### 교수자 대시보드에서 확인

- 학생이 피드백을 보내면 **자동으로 대시보드에 표시**됩니다
- 각 피드백 카드에는 다음 정보가 포함됩니다:
  - 피드백 타입 (이모지)
  - 전송 시간
  - 스크린샷 이미지
  - 강의 경과 시간
  - 강의 ID

## 🔧 설정

### application.yml

```yaml
server:
  port: 8080

app:
  storage:
    path: uploads/screenshots        # 스크린샷 저장 경로
    url-prefix: /uploads/screenshots # URL 접두사
```

### 환경별 설정

프로덕션 환경에서는 다음 설정을 조정하세요:

1. **CORS 설정** (`WebConfig.java`):
   ```java
   .allowedOriginPatterns("*")  // 특정 도메인으로 제한
   ```

2. **WebSocket 허용 Origin** (`WebSocketConfig.java`):
   ```java
   .setAllowedOriginPatterns("*")  // 특정 도메인으로 제한
   ```

3. **파일 저장 경로**: 영구 스토리지 경로로 변경

## 🏗️ 아키텍처

### 데이터 흐름

```
[학생 브라우저]
    ↓ (화면 공유)
    ↓ (피드백 버튼 클릭)
    ↓ (Canvas API로 캡처)
    ↓ (Base64 인코딩)
    ↓
[HTTP POST] → [Spring Boot Backend]
                ↓
                ↓ (이미지 저장: StorageService)
                ↓ (타임스탬프 계산)
                ↓
[WebSocket STOMP] → [/topic/feedback]
                        ↓
                        ↓ (구독 중인 클라이언트)
                        ↓
                    [교수자 대시보드]
```

### WebSocket 통신

1. **연결**: 클라이언트가 `/ws` 엔드포인트로 SockJS 연결
2. **구독**: `/topic/feedback` 채널 구독
3. **발행**: 서버가 새로운 피드백을 모든 구독자에게 브로드캐스트
4. **수신**: 교수자 대시보드에서 실시간으로 피드백 표시

## 📊 API 엔드포인트

### REST API

| 메서드 | 경로 | 설명 |
|--------|------|------|
| `POST` | `/api/feedback/capture` | 피드백 및 스크린샷 전송 |
| `GET` | `/api/lectures/active` | 진행 중인 강의 목록 조회 |
| `GET` | `/api/lectures/{lectureId}` | 특정 강의 정보 조회 |

### WebSocket Endpoints

| 타입 | 경로 | 설명 |
|------|------|------|
| `CONNECT` | `/ws` | WebSocket 연결 |
| `SUBSCRIBE` | `/topic/feedback` | 피드백 알림 구독 |
| `SUBSCRIBE` | `/queue/errors` | 개인 오류 메시지 구독 |

## 🔍 트러블슈팅

### 화면 공유가 안 될 때
- **HTTPS 필요**: 로컬 환경(`localhost`)이 아닌 경우 HTTPS가 필요합니다
- **브라우저 권한**: 화면 공유 권한이 허용되었는지 확인
- **브라우저 지원**: Chrome, Firefox, Edge 등 최신 브라우저 사용

### WebSocket 연결 실패
- **백엔드 서버 확인**: 서버가 8080 포트에서 실행 중인지 확인
- **방화벽/프록시**: WebSocket 연결이 차단되지 않았는지 확인
- **브라우저 콘솔**: 개발자 도구에서 에러 메시지 확인

### 이미지가 표시되지 않을 때
- **저장 경로 확인**: `uploads/screenshots` 디렉토리 존재 여부
- **권한 확인**: 서버가 해당 디렉토리에 쓰기 권한이 있는지 확인
- **URL 경로**: 브라우저 개발자 도구에서 이미지 URL 확인

## 🧪 테스트

### 로컬 테스트

1. 서버 실행: `mvn spring-boot:run`
2. 브라우저 2개 탭 열기
3. 첫 번째 탭: 학생 화면에서 피드백 전송
4. 두 번째 탭: 교수자 대시보드에서 실시간 확인

## 📝 로그

로그 파일은 `logs/feedback-system.log`에 저장됩니다.

로그 레벨 조정 (`application.yml`):
```yaml
logging:
  level:
    com.example.feedbackcapture: DEBUG
    org.springframework.messaging: DEBUG
```

## 🤝 기여

기여는 언제나 환영합니다! Pull Request를 보내주세요.

## 📄 라이선스

이 프로젝트는 MIT 라이선스 하에 있습니다.

## 📧 문의

문제가 발생하거나 질문이 있으시면 이슈를 등록해주세요.

---

**Made with ❤️ for better education**
