# 🏗️ 시스템 아키텍처

## 개요

실시간 강의 피드백 시스템은 **프론트엔드 중심 아키텍처**에서 **백엔드 중심 아키텍처**로 재설계되었습니다.

## 설계 원칙

### 1. 백엔드 중심 로직
- 비즈니스 로직은 최대한 백엔드에서 처리
- 프론트엔드는 UI 렌더링과 사용자 인터랙션만 담당
- 데이터 검증, 변환, 저장은 모두 백엔드에서 수행

### 2. 관심사의 분리
- **Controller**: HTTP 요청 처리 및 WebSocket 메시지 라우팅
- **Service**: 비즈니스 로직 및 파일 관리
- **DTO**: 데이터 전송 객체
- **Config**: 설정 및 인프라

### 3. 실시간 통신
- WebSocket (STOMP over SockJS)를 통한 양방향 통신
- Pub/Sub 패턴으로 효율적인 메시지 브로드캐스트

## 컴포넌트 다이어그램

```
┌─────────────────────────────────────────────────────────┐
│                     Frontend (Browser)                  │
├─────────────────────────────────────────────────────────┤
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐ │
│  │   index.html │  │    app.js    │  │  Tailwind    │ │
│  │   (View)     │  │ (Controller) │  │    CSS       │ │
│  └──────────────┘  └──────────────┘  └──────────────┘ │
│         │                  │                            │
│         │  ┌───────────────┴──────────────┐            │
│         │  │                               │            │
│         ▼  ▼                               ▼            │
│  ┌──────────────┐              ┌──────────────┐        │
│  │ Screen       │              │  WebSocket   │        │
│  │ Capture API  │              │  (SockJS)    │        │
│  └──────────────┘              └──────────────┘        │
└───────────┬─────────────────────────┬──────────────────┘
            │ HTTP POST               │ WebSocket
            │ (Base64 Image)          │ (JSON)
            ▼                         ▼
┌─────────────────────────────────────────────────────────┐
│                  Backend (Spring Boot)                  │
├─────────────────────────────────────────────────────────┤
│  ┌─────────────────────────────────────────────────┐   │
│  │           FeedbackController                    │   │
│  │  - handleFeedbackCapture() [REST]               │   │
│  │  - handleSignalMessage() [WebSocket]            │   │
│  └────────────────┬────────────────────────────────┘   │
│                   │                                     │
│  ┌────────────────┴────────────┐                       │
│  │                              │                       │
│  ▼                              ▼                       │
│  ┌──────────────┐     ┌──────────────────┐            │
│  │ Storage      │     │ SimpMessaging    │            │
│  │ Service      │     │ Template         │            │
│  │              │     │ (WebSocket)      │            │
│  └──────────────┘     └──────────────────┘            │
│         │                      │                        │
│         ▼                      ▼                        │
│  ┌──────────────┐     ┌──────────────────┐            │
│  │ File System  │     │ /topic/feedback  │            │
│  │ (PNG files)  │     │ (Broadcast)      │            │
│  └──────────────┘     └──────────────────┘            │
│                               │                         │
│  ┌────────────────────────────┴───────────────────┐   │
│  │          WebSocketConfig                       │   │
│  │  - STOMP over SockJS                           │   │
│  │  - /topic/feedback (broadcast)                 │   │
│  │  - /queue/errors (point-to-point)              │   │
│  └────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────┘
```

## 데이터 흐름

### 1. 피드백 전송 흐름

```
[학생 브라우저]
    │
    │ 1. 피드백 버튼 클릭
    ▼
[captureAndSend()]
    │
    │ 2. Canvas API로 현재 화면 캡처
    │    video → canvas → PNG Base64
    ▼
[fetch POST /api/feedback/capture]
    │
    │ 3. HTTP POST 요청
    │    {
    │      lectureId: "...",
    │      userId: "...",
    │      feedback: "👍 좋아요",
    │      timestamp: "2025-10-23T...",
    │      screenshotBase64: "data:image/png;base64,..."
    │    }
    ▼
[FeedbackController.handleFeedbackCapture()]
    │
    │ 4. 요청 검증 (lectureId, feedback, screenshot 필수)
    ▼
[StorageService.saveScreenshot()]
    │
    │ 5. Base64 디코딩
    │ 6. 파일명 생성: {lectureId}_{uuid}.png
    │ 7. 파일 시스템에 저장
    │ 8. URL 반환: /uploads/screenshots/{filename}
    ▼
[FeedbackController - calculateOffset()]
    │
    │ 9. 강의 시작 시간과 피드백 시간의 차이 계산
    │    offsetSeconds = feedbackTime - lectureStartTime
    ▼
[Create FeedbackNotification DTO]
    │
    │ 10. DTO 생성
    │     {
    │       feedback: "👍 좋아요",
    │       imageUrl: "/uploads/screenshots/...",
    │       timestamp: "2025-10-23T...",
    │       lectureId: "...",
    │       offsetSeconds: 125
    │     }
    ▼
[SimpMessagingTemplate.convertAndSend()]
    │
    │ 11. WebSocket을 통해 /topic/feedback으로 브로드캐스트
    ▼
[모든 구독자 (교수자 대시보드)]
    │
    │ 12. 메시지 수신
    ▼
[displayCapturedImage()]
    │
    │ 13. 피드백 카드 생성 및 화면에 표시
    │     - 피드백 타입
    │     - 이미지 (<img src="{backendUrl}{imageUrl}">)
    │     - 타임스탬프
    │     - 경과 시간
    ▼
[교수자 대시보드 업데이트]
```

### 2. WebSocket 연결 흐름

```
[클라이언트]
    │
    │ 1. 페이지 로드
    ▼
[connectWebSocket()]
    │
    │ 2. SockJS 연결 생성
    │    new SockJS('/ws')
    ▼
[Stomp.over(socket)]
    │
    │ 3. STOMP 프로토콜 래핑
    ▼
[stompClient.connect()]
    │
    │ 4. 서버 연결 시도
    ▼
[WebSocketConfig - /ws endpoint]
    │
    │ 5. 연결 수락
    │    - SockJS 폴백 지원
    │    - CORS 설정 적용
    ▼
[onConnect callback]
    │
    │ 6. 연결 성공
    ▼
[stompClient.subscribe('/topic/feedback')]
    │
    │ 7. 피드백 토픽 구독
    │    - 서버가 이 토픽으로 메시지를 보내면 자동 수신
    ▼
[대기 상태]
    │
    │ 8. 메시지 수신 대기
    │    - 서버에서 새 피드백 발생 시 자동으로 콜백 호출
```

## 백엔드 중심 설계 전략

### 이전 (프론트엔드 중심)
```javascript
// ❌ 프론트엔드에서 많은 로직 처리
function captureAndSend(feedback) {
    const canvas = document.createElement('canvas');
    // ... 캡처 로직
    
    // 프론트엔드에서 타임스탬프 계산
    const offset = calculateLocalOffset();
    
    // 프론트엔드에서 파일명 생성
    const filename = generateFilename();
    
    // 직접 WebSocket으로 전송
    stompClient.send('/app/feedback', {}, JSON.stringify(data));
}
```

### 현재 (백엔드 중심)
```javascript
// ✅ 프론트엔드는 단순하게
function captureAndSend(feedbackType) {
    // 1. 캡처만 수행 (브라우저에서만 가능)
    const screenshotBase64 = canvas.toDataURL('image/png');
    
    // 2. 백엔드로 전송 (나머지는 백엔드가 처리)
    fetch('/api/feedback/capture', {
        method: 'POST',
        body: JSON.stringify({
            lectureId, userId, feedback, timestamp, screenshotBase64
        })
    });
    
    // 3. 백엔드가 검증, 저장, 브로드캐스트까지 모두 처리
}
```

### 백엔드에서 처리하는 것들

1. **데이터 검증**
   ```java
   private void validateRequest(CaptureRequest request) {
       if (request.getLectureId() == null || request.getLectureId().isEmpty()) {
           throw new IllegalArgumentException("Lecture ID is required");
       }
       // ... 더 많은 검증
   }
   ```

2. **비즈니스 로직**
   ```java
   private long calculateOffset(String lectureId, String timestampStr) {
       Instant feedbackTime = Instant.parse(timestampStr);
       Instant startTime = lectureStartTimes.get(lectureId);
       return Duration.between(startTime, feedbackTime).getSeconds();
   }
   ```

3. **파일 관리**
   ```java
   public String saveScreenshot(String base64Image, String lectureId) {
       // Base64 디코딩
       // 파일명 생성
       // 파일 저장
       // URL 반환
   }
   ```

4. **메시지 브로드캐스트**
   ```java
   messagingTemplate.convertAndSend("/topic/feedback", notification);
   ```

## 확장성 고려사항

### 1. 수평 확장 (Scale Out)
현재는 인메모리 저장소 사용:
```java
private final Map<String, Instant> lectureStartTimes = new ConcurrentHashMap<>();
```

프로덕션 환경:
- **Redis**: 세션 및 강의 정보 저장
- **RabbitMQ/Kafka**: 메시지 브로커
- **S3/MinIO**: 이미지 저장소

### 2. 데이터베이스 통합
```java
// 향후 추가
@Entity
public class Feedback {
    @Id
    private Long id;
    private String lectureId;
    private String userId;
    private String feedbackType;
    private Instant timestamp;
    private String imageUrl;
}
```

### 3. 인증/인가
```java
// 향후 추가
@PreAuthorize("hasRole('INSTRUCTOR')")
public ResponseEntity<?> getActiveLectures() {
    // ...
}
```

## 성능 최적화

### 1. 이미지 압축
```java
// StorageService에 추가 가능
private byte[] compressImage(byte[] imageBytes) {
    // WebP 변환 또는 JPEG 압축
}
```

### 2. 캐싱
```java
@Cacheable("lectures")
public LectureInfo getLectureInfo(String lectureId) {
    // ...
}
```

### 3. 비동기 처리
```java
@Async
public CompletableFuture<String> saveScreenshotAsync(String base64, String lectureId) {
    // 파일 저장을 비동기로
}
```

## 보안 고려사항

1. **CSRF 보호**: Spring Security 통합
2. **Input Validation**: JSR-303 Bean Validation
3. **Rate Limiting**: Bucket4j 등
4. **파일 업로드 제한**: 최대 크기, 파일 타입 검증
5. **HTTPS 강제**: 프로덕션 환경

## 모니터링

### 로깅
```java
log.info("Feedback captured: lectureId={}, userId={}, feedback={}", 
         lectureId, userId, feedback);
```

### 메트릭 (향후)
- Micrometer + Prometheus
- 피드백 수신 빈도
- 평균 응답 시간
- WebSocket 연결 수

---

**이 아키텍처는 유지보수성, 확장성, 테스트 용이성을 고려하여 설계되었습니다.**
