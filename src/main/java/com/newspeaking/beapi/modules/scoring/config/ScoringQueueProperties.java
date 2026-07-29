package com.newspeaking.beapi.modules.scoring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "scoring.queue")
public record ScoringQueueProperties(
        int workers,
        int maxDelivery,
        long reclaimIdleMs,
        boolean consumerEnabled
) {
}
