package com.example.feedbackcapture.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.storage.path:uploads/screenshots}")
    private String storagePath;

    @Value("${app.storage.url-prefix:/uploads/screenshots}")
    private String urlPrefix;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 개발 환경용 CORS 설정, 프로덕션에서는 특정 도메인으로 제한
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 업로드된 파일을 정적 리소스로 서빙
        registry.addResourceHandler(urlPrefix + "/**")
                .addResourceLocations("file:" + storagePath + "/");
    }
}
