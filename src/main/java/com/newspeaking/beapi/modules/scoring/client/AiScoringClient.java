package com.newspeaking.beapi.modules.scoring.client;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.modules.scoring.config.AiProperties;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import com.newspeaking.beapi.modules.scoring.web.request.SubmitScoreRequest;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
public class AiScoringClient {

    private final RestClient restClient;

    public AiScoringClient(AiProperties aiProperties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(aiProperties.connectTimeout());
        requestFactory.setReadTimeout(aiProperties.readTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(aiProperties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Retry(name = "aiScoring", fallbackMethod = "evaluateFallback")
    @CircuitBreaker(name = "aiScoring")
    public AiScoreResponse evaluate(SubmitScoreRequest request) {
        return restClient.post()
                .uri("/evaluation")
                .body(request)
                .retrieve()
                .body(AiScoreResponse.class);
    }

    private AiScoreResponse evaluateFallback(SubmitScoreRequest request, Throwable t) {
        log.warn("[SCORING] AI 채점 호출 실패 - fallback: {}", t.toString());
        throw new BusinessException(ScoringErrorCode.AI_UNAVAILABLE);
    }

}
