package com.newspeaking.beapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.redis.queue")
public record QueueRedisProperties(
        String host,
        int port
) {
}
