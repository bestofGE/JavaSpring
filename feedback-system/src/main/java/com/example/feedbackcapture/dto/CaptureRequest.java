package com.example.feedbackcapture.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CaptureRequest {
    private String lectureId;
    private String userId;
    private String feedback;
    private String timestamp;
    private String screenshotBase64;
}
