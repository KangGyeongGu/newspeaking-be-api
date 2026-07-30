package com.newspeaking.beapi.modules.scoring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "newspeaking.audio-storage")
public record AudioStorageProperties(
        String bucket,
        String keyPrefix,
        S3 s3
) {
    public record S3(
            String endpoint,
            String region,
            String accessKey,
            String secretKey
    ) {
    }
}
