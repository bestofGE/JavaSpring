# 변경 사항: 프론트엔드 중심 → 백엔드 중심 아키텍처

## 🎯 목표

HTML 파일의 로직을 최대한 백엔드로 이전하여 **백엔드 중심 아키텍처**를 구현합니다.

## 📋 주요 변경 사항

### 1. 프로젝트 구조화

#### Before (단일 HTML 파일)
```
feedback-prototype.html (5000+ lines)
├── HTML 마크업
├── CSS 스타일
├── JavaScript 로직
│   ├── WebSocket 연결
│   ├── 화면 캡처
│   ├── 데이터 처리
│   ├── 파일 관리
│   └── UI 업데이트
└── 인라인으로 모든 것 포함
```

#### After (구조화된 Spring Boot 프로젝트)
```
feedback-system/
├── src/main/java/              # 백엔드 로직
│   ├── config/                 # 설정 클래스
│   ├── controller/             # API 엔드포인트
│   ├── dto/                    # 데이터 전송 객체
│   └── service/                # 비즈니스 로직
├── src/main/resources/         # 리소스
│   ├── application.yml         # 애플리케이션 설정
│   └── static/                 # 정적 파일
│       ├── index.html          # UI만 담당
│       └── js/app.js           # 최소한의 프론트엔드 로직
└── pom.xml / build.gradle      # 의존성 관리
```

### 2. 책임 분리

#### 백엔드 (Spring Boot)가 담당
- ✅ **데이터 검증**: 요청 유효성 검사
- ✅ **파일 관리**: Base64 디코딩, 파일 저장, URL 생성
- ✅ **비즈니스 로직**: 강의 시간 계산, 오프셋 계산
- ✅ **상태 관리**: 강의 세션, 사용자 세션 관리
- ✅ **메시지 라우팅**: WebSocket 메시지 브로드캐스트
- ✅ **에러 처리**: 전역 예외 처리 및 로깅

#### 프론트엔드 (JavaScript)가 담당
- 📱 **UI 렌더링**: 화면 표시 및 업데이트
- 🖱️ **사용자 인터랙션**: 버튼 클릭, 입력 처리
- 📷 **화면 캡처**: Canvas API (브라우저에서만 가능)
- 🔌 **통신**: HTTP 요청, WebSocket 연결

### 3. 코드 비교

#### 이미지 저장 로직

**Before (프론트엔드)**
```javascript
// ❌ 프론트엔드에서 파일명 생성 및 저장 로직
function captureAndSend(feedbackType) {
    const pngDataUrl = canvas.toDataURL('image/png');
    const filename = `${lectureId}_${Date.now()}.png`;
    
    // 로컬 스토리지에 저장하거나 직접 서버에 전송
    localStorage.setItem(filename, pngDataUrl);
    
    // WebSocket으로 직접 전송
    stompClient.send('/app/feedback', {}, JSON.stringify({
        feedback: feedbackType,
        image: pngDataUrl,  // 큰 데이터를 WebSocket으로
        timestamp: new Date().toISOString()
    }));
}
```

**After (백엔드)**
```java
// ✅ 백엔드에서 파일 저장 로직 처리
@Service
public class StorageService {
    public String saveScreenshot(String base64Image, String lectureId) {
        // 1. Base64 디코딩
        byte[] imageBytes = Base64.getDecoder().decode(base64Data);
        
        // 2. 고유 파일명 생성
        String filename = String.format("%s_%s.png", 
            lectureId, UUID.randomUUID().toString());
        
        // 3. 파일 시스템에 저장
        Files.write(targetLocation, imageBytes);
        
        // 4. URL 반환
        return urlPrefix + "/" + filename;
    }
}
```

```javascript
// ✅ 프론트엔드는 단순하게
function captureAndSend(feedbackType) {
    const screenshotBase64 = canvas.toDataURL('image/png');
    
    // HTTP POST로 백엔드에 전송 (백엔드가 나머지 처리)
    fetch('/api/feedback/capture', {
        method: 'POST',
        body: JSON.stringify({
            lectureId, userId, feedback, 
            timestamp: new Date().toISOString(),
            screenshotBase64
        })
    });
}
```

#### 타임스탬프 계산

**Before (프론트엔드)**
```javascript
// ❌ 프론트엔드에서 계산 (클라이언트 시간에 의존)
let lectureStartTime = null;

function startLecture() {
    lectureStartTime = new Date();
}

function captureAndSend(feedback) {
    const now = new Date();
    const offsetMs = now - lectureStartTime;
    const offsetSeconds = Math.floor(offsetMs / 1000);
    // ... 전송
}
```

**After (백엔드)**
```java
// ✅ 백엔드에서 계산 (서버 시간 기준, 신뢰성 높음)
@RestController
public class FeedbackController {
    private final Map<String, Instant> lectureStartTimes = new ConcurrentHashMap<>();
    
    private long calculateOffset(String lectureId, String timestampStr) {
        Instant feedbackTime = Instant.parse(timestampStr);
        Instant startTime = lectureStartTimes.get(lectureId);
        return Duration.between(startTime, feedbackTime).getSeconds();
    }
}
```

### 4. WebSocket 메시지 흐름 개선

#### Before
```
[프론트엔드] --WebSocket--> [백엔드]
                                │
                                ▼
                           [그대로 브로드캐스트]
                                │
                                ▼
                          [다른 클라이언트]
```
- 검증 없음
- 데이터 변환 없음
- 비즈니스 로직 없음

#### After
```
[프론트엔드] --HTTP POST--> [백엔드 Controller]
                                   │
                                   ▼
                            [데이터 검증]
                                   │
                                   ▼
                            [파일 저장 Service]
                                   │
                                   ▼
                            [비즈니스 로직]
                                   │
                                   ▼
                            [DTO 생성]
                                   │
                                   ▼
                        [WebSocket 브로드캐스트]
                                   │
                                   ▼
                          [구독 중인 클라이언트들]
```

### 5. 설정 관리

#### Before
```javascript
// ❌ 하드코딩된 설정
const backendUrl = "http://localhost:8080";
const storagePath = "./screenshots/";
```

#### After
```yaml
# ✅ 설정 파일로 관리 (application.yml)
server:
  port: 8080

app:
  storage:
    path: uploads/screenshots
    url-prefix: /uploads/screenshots
```

```java
// ✅ 설정 주입
@Service
public class StorageService {
    @Value("${app.storage.path}")
    private String storagePath;
    
    @Value("${app.storage.url-prefix}")
    private String urlPrefix;
}
```

### 6. 에러 처리

#### Before
```javascript
// ❌ 기본적인 try-catch
try {
    captureAndSend(feedback);
} catch (err) {
    console.error("Error:", err);
    alert('피드백 전송 실패');
}
```

#### After
```java
// ✅ 체계적인 예외 처리
@PostMapping("/api/feedback/capture")
public ResponseEntity<String> handleFeedbackCapture(@RequestBody CaptureRequest request) {
    try {
        validateRequest(request);  // 검증
        // ... 처리
        return ResponseEntity.ok("성공");
    } catch (IllegalArgumentException e) {
        log.warn("Invalid request: {}", e.getMessage());
        return ResponseEntity.badRequest().body(e.getMessage());
    } catch (Exception e) {
        log.error("Error processing feedback", e);
        return ResponseEntity.internalServerError()
                .body("처리 중 오류: " + e.getMessage());
    }
}
```

### 7. 로깅

#### Before
```javascript
// ❌ console.log만 사용
console.log('Feedback sent:', feedback);
```

#### After
```java
// ✅ 구조화된 로깅
@Slf4j
@RestController
public class FeedbackController {
    public ResponseEntity<?> handleFeedbackCapture(CaptureRequest request) {
        log.info("Feedback captured: lectureId={}, userId={}, feedback={}, offset={}s",
                request.getLectureId(), request.getUserId(), 
                request.getFeedback(), offsetSeconds);
    }
}
```

로그 파일: `logs/feedback-system.log`

## 📊 개선 효과

### 코드 품질
- ✅ **관심사 분리**: 각 계층이 명확한 책임
- ✅ **재사용성**: Service 클래스를 다른 곳에서도 사용 가능
- ✅ **테스트 용이성**: 단위 테스트 작성 가능
- ✅ **유지보수성**: 코드 변경 시 영향 범위 최소화

### 성능
- ✅ **서버 사이드 처리**: 강력한 CPU/메모리 활용
- ✅ **최적화 가능**: 캐싱, 비동기 처리 적용 용이
- ✅ **확장성**: 수평 확장 가능 (로드 밸런서 + 다중 인스턴스)

### 보안
- ✅ **입력 검증**: 서버에서 모든 입력 검증
- ✅ **민감 정보 보호**: 설정 파일에서 관리 (환경 변수로 외부화 가능)
- ✅ **CORS 설정**: 체계적인 CORS 관리

### 모니터링
- ✅ **로그 집계**: 중앙화된 로그 관리
- ✅ **메트릭 수집**: Spring Actuator 통합 가능
- ✅ **에러 추적**: 스택 트레이스 및 컨텍스트 정보

## 🚀 다음 단계

### 단기 (1-2주)
- [ ] 데이터베이스 통합 (JPA + H2/PostgreSQL)
- [ ] Spring Security 인증/인가
- [ ] 단위 테스트 작성

### 중기 (1개월)
- [ ] Redis 세션 스토어
- [ ] AWS S3 이미지 저장소
- [ ] Docker 컨테이너화

### 장기 (3개월)
- [ ] Kubernetes 배포
- [ ] 모니터링 (Prometheus + Grafana)
- [ ] CI/CD 파이프라인

## 📚 참고 자료

- [Spring Boot WebSocket 공식 문서](https://spring.io/guides/gs/messaging-stomp-websocket/)
- [STOMP Protocol](https://stomp.github.io/)
- [WebRTC Screen Capture API](https://developer.mozilla.org/en-US/docs/Web/API/Screen_Capture_API)

---

**변경 완료일**: 2025-10-23  
**아키텍처**: 프론트엔드 중심 → 백엔드 중심  
**프레임워크**: Vanilla HTML/JS → Spring Boot + Vanilla JS
