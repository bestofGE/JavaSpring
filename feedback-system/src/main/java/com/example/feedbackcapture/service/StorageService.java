package com.example.feedbackcapture.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.UUID;

@Slf4j
@Service
public class StorageService {

    @Value("${app.storage.path:uploads/screenshots}")
    private String storagePath;

    @Value("${app.storage.url-prefix:/uploads/screenshots}")
    private String urlPrefix;

    private Path storageLocation;

    @PostConstruct
    public void init() {
        try {
            storageLocation = Paths.get(storagePath);
            Files.createDirectories(storageLocation);
            log.info("Storage location initialized: {}", storageLocation.toAbsolutePath());
        } catch (IOException e) {
            log.error("Could not create upload directory!", e);
            throw new RuntimeException("Could not initialize storage", e);
        }
    }

    /**
     * Base64로 인코딩된 이미지를 파일로 저장하고 URL을 반환합니다.
     * @param base64Image Base64 인코딩된 이미지 데이터 (data:image/png;base64, 포함 가능)
     * @param lectureId 강의 ID (파일명에 포함)
     * @return 저장된 이미지의 URL 경로
     */
    public String saveScreenshot(String base64Image, String lectureId) {
        try {
            // "data:image/png;base64," 접두사 제거
            String base64Data = base64Image;
            if (base64Image.contains(",")) {
                base64Data = base64Image.split(",")[1];
            }

            // Base64 디코딩
            byte[] imageBytes = Base64.getDecoder().decode(base64Data);

            // 고유한 파일명 생성
            String filename = String.format("%s_%s.png", 
                lectureId, 
                UUID.randomUUID().toString().substring(0, 8));

            // 파일 저장
            Path targetLocation = storageLocation.resolve(filename);
            Files.write(targetLocation, imageBytes);

            log.info("Screenshot saved: {}", filename);

            // URL 반환
            return urlPrefix + "/" + filename;
        } catch (Exception e) {
            log.error("Failed to save screenshot", e);
            throw new RuntimeException("Failed to save screenshot: " + e.getMessage(), e);
        }
    }

    /**
     * 저장된 파일을 삭제합니다.
     * @param imageUrl 이미지 URL
     */
    public void deleteScreenshot(String imageUrl) {
        try {
            String filename = imageUrl.substring(imageUrl.lastIndexOf("/") + 1);
            Path fileToDelete = storageLocation.resolve(filename);
            Files.deleteIfExists(fileToDelete);
            log.info("Screenshot deleted: {}", filename);
        } catch (Exception e) {
            log.error("Failed to delete screenshot: {}", imageUrl, e);
        }
    }
}
