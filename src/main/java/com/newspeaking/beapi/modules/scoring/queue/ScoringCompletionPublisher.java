package com.newspeaking.beapi.modules.scoring.queue;

import com.newspeaking.beapi.config.QueueRedis;
import com.newspeaking.beapi.modules.scoring.event.ScoringCompletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ScoringCompletionPublisher {

    public static final String CHANNEL = "scoring:done";

    @QueueRedis private final StringRedisTemplate redisTemplate;

    @TransactionalEventListener
    public void onCompleted(ScoringCompletedEvent event) {
        redisTemplate.convertAndSend(CHANNEL, String.valueOf(event.learnHistoryId()));
    }
}
