package com.newspeaking.beapi.modules.scoring.client;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.modules.scoring.config.AiProperties;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import io.github.resilience4j.springboot3.fallback.autoconfigure.FallbackConfigurationOnMissingBean;
import io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SpringBootTest(
        classes = AiScoringClient.class,
        properties = {
                "ai.base-url=http://localhost:1",
                "ai.connect-timeout=200ms",
                "ai.read-timeout=200ms",
                "resilience4j.retry.instances.aiScoring.max-attempts=2",
                "resilience4j.retry.instances.aiScoring.wait-duration=10ms"
        })
@ImportAutoConfiguration({
        AopAutoConfiguration.class,
        FallbackConfigurationOnMissingBean.class,
        CircuitBreakerAutoConfiguration.class,
        RetryAutoConfiguration.class
})
@EnableConfigurationProperties(AiProperties.class)
@DisplayName("AI 클라이언트 내결함성 슬라이스 테스트")
class AiScoringClientResilienceTest {

    @Autowired
    private AiScoringClient client;
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeEach
    void resetCircuitBreaker() {
        circuitBreakerRegistry.circuitBreaker("aiScoring").reset();
    }

    @Test
    @DisplayName("AI 호출이 계속 실패하면 재시도 소진 후 도메인 예외로 변환한다")
    void evaluate_whenAiUnreachable_throwsAiUnavailableAfterRetry() {
        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> client.evaluate(new byte[]{1, 2, 3}, "a.webm", List.of("technology"), "technology"))
                .satisfies(ex -> assertThat(ex.getErrorCode()).isEqualTo(ScoringErrorCode.AI_UNAVAILABLE));
    }
}
