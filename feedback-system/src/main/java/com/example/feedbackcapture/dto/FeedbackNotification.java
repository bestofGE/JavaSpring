package com.example.feedbackcapture.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackNotification {
    private String feedback;
    private String imageUrl;
    private String timestamp;
    private String lectureId;
    private long offsetSeconds;
    
    // 교수자 대시보드에 표시될 메시지
    public String getMessage() {
        if (offsetSeconds >= 0) {
            long minutes = offsetSeconds / 60;
            long seconds = offsetSeconds % 60;
            return String.format("강의 시작 후 %d분 %d초", minutes, seconds);
        }
        return "타임스탬프 정보 없음";
    }
}
