package com.newspeaking.beapi.config;

import com.newspeaking.beapi.modules.scoring.queue.ScoringCompletionPublisher;
import com.newspeaking.beapi.modules.scoring.queue.ScoringCompletionSubscriber;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class ScoringConfig {

    @Bean
    public RedisMessageListenerContainer scoringWaitListenerContainer(
            @QueueRedis RedisConnectionFactory connectionFactory,
            ScoringCompletionSubscriber subscriber
    ) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(subscriber, new ChannelTopic(ScoringCompletionPublisher.CHANNEL));
        return container;
    }
}
