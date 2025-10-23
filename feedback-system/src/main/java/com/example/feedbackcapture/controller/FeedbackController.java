package com.example.feedbackcapture.controller;

import com.example.feedbackcapture.dto.CaptureRequest;
import com.example.feedbackcapture.dto.FeedbackNotification;
import com.example.feedbackcapture.service.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@RestController
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class FeedbackController {

    private final SimpMessagingTemplate messagingTemplate;
    private final StorageService storageService;

    // 강의별 시작 시간 (key: lectureId, value: startTime)
    private final Map<String, Instant> lectureStartTimes = new ConcurrentHashMap<>();

    // 강의별 강사 세션 ID (key: lectureId, value: instructorSessionId)
    private final Map<String, String> lectureInstructors = new ConcurrentHashMap<>();

    // 세션별 역할 (key: sessionId, value: role)
    private final Map<String, String> sessionRoles = new ConcurrentHashMap<>();

    // 학생 세션별 강의 ID (key: studentSessionId, value: lectureId)
    private final Map<String, String> sessionLectures = new ConcurrentHashMap<>();

    /**
     * 피드백 캡처 API (HTTP POST)
     * 프론트엔드는 피드백 버튼 클릭 시 캡처한 이미지를 이 엔드포인트로 전송
     */
    @PostMapping("/api/feedback/capture")
    public ResponseEntity<String> handleFeedbackCapture(@RequestBody CaptureRequest request) {
        try {
            validateRequest(request);

            // 1. 이미지 저장
            String imageUrl = storageService.saveScreenshot(
                request.getScreenshotBase64(), 
                request.getLectureId()
            );

            // 2. 강의 경과시간 계산
            long offsetSeconds = calculateOffset(request.getLectureId(), request.getTimestamp());

            // 3. 피드백 알림 메시지 생성
            FeedbackNotification notification = new FeedbackNotification(
                request.getFeedback(),
                imageUrl,
                request.getTimestamp(),
                request.getLectureId(),
                offsetSeconds
            );

            // 4. WebSocket을 통해 교수자에게 실시간 전송
            messagingTemplate.convertAndSend("/topic/feedback", notification);

            log.info("Feedback captured: lectureId={}, userId={}, feedback={}, offset={}s",
                    request.getLectureId(), request.getUserId(), request.getFeedback(), offsetSeconds);

            return ResponseEntity.ok("피드백이 성공적으로 전송되었습니다.");
            
        } catch (IllegalArgumentException e) {
            log.warn("Invalid request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            log.error("Error processing feedback capture", e);
            return ResponseEntity.internalServerError()
                    .body("피드백 처리 중 오류가 발생했습니다: " + e.getMessage());
        }
    }

    /**
     * 현재 진행 중인 강의 목록 조회
     */
    @GetMapping("/api/lectures/active")
    public ResponseEntity<?> getActiveLectures() {
        return ResponseEntity.ok(Map.of(
            "lectures", lectureStartTimes.keySet(),
            "count", lectureStartTimes.size()
        ));
    }

    /**
     * 특정 강의 정보 조회
     */
    @GetMapping("/api/lectures/{lectureId}")
    public ResponseEntity<?> getLectureInfo(@PathVariable String lectureId) {
        Instant startTime = lectureStartTimes.get(lectureId);
        if (startTime == null) {
            return ResponseEntity.notFound().build();
        }

        long elapsedSeconds = Duration.between(startTime, Instant.now()).getSeconds();
        return ResponseEntity.ok(Map.of(
            "lectureId", lectureId,
            "startTime", startTime.toString(),
            "elapsedSeconds", elapsedSeconds,
            "isActive", true
        ));
    }

    /**
     * WebRTC 시그널링 메시지 처리
     */
    @MessageMapping("/signal")
    public void handleSignalMessage(
            @Payload Map<String, Object> message,
            SimpMessageHeaderAccessor headerAccessor) {

        String senderSessionId = headerAccessor.getSessionId();
        if (senderSessionId == null) {
            log.warn("Received signal without session ID");
            return;
        }

        String type = (String) message.get("type");
        log.debug("Signal received: type={}, session={}", type, senderSessionId);

        try {
            switch (type) {
                case "start-lecture":
                    handleStartLecture(message, senderSessionId);
                    break;
                case "stop-lecture":
                    handleStopLecture(message, senderSessionId);
                    break;
                case "join":
                    handleJoin(message, senderSessionId);
                    break;
                case "offer":
                    handleOffer(message, senderSessionId);
                    break;
                case "answer":
                    handleAnswer(message, senderSessionId);
                    break;
                case "candidate":
                    handleCandidate(message, senderSessionId);
                    break;
                default:
                    log.warn("Unknown signal type: {}", type);
            }
        } catch (Exception e) {
            log.error("Error handling signal: type={}, session={}", type, senderSessionId, e);
            sendErrorToUser(senderSessionId, "Signal processing failed: " + e.getMessage());
        }
    }

    /**
     * WebSocket 연결 해제 이벤트 처리
     */
    @EventListener
    public void handleWebSocketDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        log.info("WebSocket disconnected: {}", sessionId);

        String role = sessionRoles.remove(sessionId);

        if ("instructor".equals(role)) {
            cleanupInstructorSession(sessionId);
        } else if ("student".equals(role)) {
            cleanupStudentSession(sessionId);
        }
    }

    // ==================== Private Methods ====================

    private void validateRequest(CaptureRequest request) {
        if (request.getLectureId() == null || request.getLectureId().isEmpty()) {
            throw new IllegalArgumentException("Lecture ID is required");
        }
        if (request.getFeedback() == null || request.getFeedback().isEmpty()) {
            throw new IllegalArgumentException("Feedback is required");
        }
        if (request.getScreenshotBase64() == null || request.getScreenshotBase64().isEmpty()) {
            throw new IllegalArgumentException("Screenshot is required");
        }
    }

    private long calculateOffset(String lectureId, String timestampStr) {
        try {
            Instant feedbackTime = Instant.parse(timestampStr);
            Instant startTime = lectureStartTimes.get(lectureId);

            if (startTime != null) {
                return Duration.between(startTime, feedbackTime).getSeconds();
            }

            log.warn("Lecture start time not found for: {}", lectureId);
            return -1;
        } catch (Exception e) {
            log.error("Error calculating offset", e);
            return -1;
        }
    }

    private void handleStartLecture(Map<String, Object> message, String sessionId) {
        String lectureId = (String) message.get("lectureId");
        String startTimeStr = (String) message.get("startTime");

        if (lectureId == null || startTimeStr == null) {
            throw new IllegalArgumentException("lectureId and startTime are required");
        }

        Instant startTime = Instant.parse(startTimeStr);

        lectureStartTimes.put(lectureId, startTime);
        lectureInstructors.put(lectureId, sessionId);
        sessionRoles.put(sessionId, "instructor");

        log.info("Lecture started: id={}, instructor={}, startTime={}", 
                lectureId, sessionId, startTime);
        
        messagingTemplate.convertAndSend("/topic/lectures", message);
    }

    private void handleStopLecture(Map<String, Object> message, String sessionId) {
        String lectureId = (String) message.get("lectureId");

        if (lectureId == null) {
            log.warn("Stop lecture request without lectureId from {}", sessionId);
            return;
        }

        String instructorSessionId = lectureInstructors.get(lectureId);
        if (!sessionId.equals(instructorSessionId)) {
            log.warn("Unauthorized stop lecture attempt for {} by {}", lectureId, sessionId);
            return;
        }

        log.info("Stopping lecture: {} by instructor {}", lectureId, sessionId);

        lectureStartTimes.remove(lectureId);
        lectureInstructors.remove(lectureId);

        notifyLectureEnd(lectureId);
    }

    private void handleJoin(Map<String, Object> message, String sessionId) {
        String role = (String) message.get("role");
        String lectureId = (String) message.get("lectureId");

        if (role == null || lectureId == null) {
            throw new IllegalArgumentException("role and lectureId are required");
        }

        sessionRoles.put(sessionId, role);
        sessionLectures.put(sessionId, lectureId);

        String instructorSessionId = lectureInstructors.get(lectureId);

        if (instructorSessionId != null) {
            log.info("Student joined: session={}, lecture={}", sessionId, lectureId);
            messagingTemplate.convertAndSendToUser(
                    instructorSessionId,
                    "/queue/signal",
                    Map.of("type", "viewer-joined", "viewerSessionId", sessionId)
            );
        } else {
            log.warn("Student attempted to join non-existent lecture: {}", lectureId);
            sendErrorToUser(sessionId, "Lecture not found: " + lectureId);
        }
    }

    private void handleOffer(Map<String, Object> message, String sessionId) {
        String viewerSessionId = (String) message.get("viewerSessionId");

        if (viewerSessionId == null) {
            throw new IllegalArgumentException("viewerSessionId is required");
        }

        log.debug("Sending offer: instructor={} -> student={}", sessionId, viewerSessionId);
        messagingTemplate.convertAndSendToUser(viewerSessionId, "/queue/signal", message);
    }

    private void handleAnswer(Map<String, Object> message, String sessionId) {
        String studentLectureId = sessionLectures.get(sessionId);

        if (studentLectureId == null) {
            throw new IllegalArgumentException("Student not associated with any lecture");
        }

        String instructorSessionId = lectureInstructors.get(studentLectureId);

        if (instructorSessionId == null) {
            throw new IllegalArgumentException("Instructor not found for lecture: " + studentLectureId);
        }

        message.put("viewerSessionId", sessionId);
        log.debug("Sending answer: student={} -> instructor={}", sessionId, instructorSessionId);
        messagingTemplate.convertAndSendToUser(instructorSessionId, "/queue/signal", message);
    }

    private void handleCandidate(Map<String, Object> message, String sessionId) {
        String senderRole = sessionRoles.get(sessionId);
        String targetSessionId = null;

        if ("instructor".equals(senderRole)) {
            targetSessionId = (String) message.get("viewerSessionId");
        } else if ("student".equals(senderRole)) {
            String studentLectureId = sessionLectures.get(sessionId);
            if (studentLectureId != null) {
                targetSessionId = lectureInstructors.get(studentLectureId);
                message.put("viewerSessionId", sessionId);
            }
        }

        if (targetSessionId != null) {
            log.debug("Sending candidate: {} -> {}", sessionId, targetSessionId);
            messagingTemplate.convertAndSendToUser(targetSessionId, "/queue/signal", message);
        } else {
            log.warn("Could not determine target for ICE candidate from {}", sessionId);
        }
    }

    private void cleanupInstructorSession(String sessionId) {
        lectureInstructors.entrySet().removeIf(entry -> {
            if (entry.getValue().equals(sessionId)) {
                String lectureId = entry.getKey();
                log.info("Cleaning up lecture: {}", lectureId);

                lectureStartTimes.remove(lectureId);
                notifyLectureEnd(lectureId);
                return true;
            }
            return false;
        });
    }

    private void cleanupStudentSession(String sessionId) {
        String lectureId = sessionLectures.remove(sessionId);

        if (lectureId != null) {
            String instructorSessionId = lectureInstructors.get(lectureId);

            if (instructorSessionId != null) {
                log.info("Notifying instructor about student disconnect: {}", sessionId);
                messagingTemplate.convertAndSendToUser(
                        instructorSessionId,
                        "/queue/signal",
                        Map.of("type", "viewer-left", "viewerSessionId", sessionId)
                );
            }
        }
    }

    private void notifyLectureEnd(String lectureId) {
        log.info("Broadcasting lecture end: {}", lectureId);
        messagingTemplate.convertAndSend(
                "/topic/lectures",
                Map.of("type", "lecture-ended", "lectureId", lectureId)
        );
    }

    private void sendErrorToUser(String sessionId, String errorMessage) {
        messagingTemplate.convertAndSendToUser(
                sessionId,
                "/queue/errors",
                Map.of("error", errorMessage)
        );
    }
}
