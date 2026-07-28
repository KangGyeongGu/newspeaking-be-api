package com.newspeaking.beapi.modules.scoring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "ai")
public record AiProperties(
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout
) {
}
