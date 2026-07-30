package com.newspeaking.beapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.redis.refresh-token")
public record RefreshTokenRedisProperties(
        String host,
        int port
) {
}
