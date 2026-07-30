package com.newspeaking.beapi.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class QueueRedisConfig {

    @Bean
    @QueueRedis
    public RedisConnectionFactory queueRedisConnectionFactory(QueueRedisProperties properties) {
        return new LettuceConnectionFactory(new RedisStandaloneConfiguration(properties.host(), properties.port()));
    }

    @Bean
    @QueueRedis
    public StringRedisTemplate queueStringRedisTemplate(@QueueRedis RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }
}
