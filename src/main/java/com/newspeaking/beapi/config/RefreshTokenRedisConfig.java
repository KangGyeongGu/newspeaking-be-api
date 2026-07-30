package com.newspeaking.beapi.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@ConditionalOnProperty(name = "app.refresh-token.store", havingValue = "redis")
public class RefreshTokenRedisConfig {

    @Bean
    @RefreshTokenRedis
    public RedisConnectionFactory refreshTokenRedisConnectionFactory(RefreshTokenRedisProperties properties) {
        return new LettuceConnectionFactory(new RedisStandaloneConfiguration(properties.host(), properties.port()));
    }

    @Bean
    @RefreshTokenRedis
    public StringRedisTemplate refreshTokenStringRedisTemplate(@RefreshTokenRedis RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }
}
