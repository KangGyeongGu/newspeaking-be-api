package com.newspeaking.beapi.modules.scoring.client;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.modules.scoring.config.AiProperties;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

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
    public AiScoreResponse evaluate(byte[] audio, String filename, List<String> words, String keyword) {
        MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", new ByteArrayResource(audio) {
            @Nullable
            @Override
            public String getFilename() {
                return filename;
            }
        });

        if (words != null) {
            for (String word : words) {
                body.part("words", word);
            }
        }

        body.part("keyword", keyword == null ? "" : keyword);

        return restClient.post()
                .uri("/evaluation")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body.build())
                .retrieve()
                .body(AiScoreResponse.class);
    }

    private AiScoreResponse evaluateFallback(byte[] audio, String filename, List<String> words, String keyword, Throwable t) {
        log.warn("[SCORING] AI 채점 호출 실패 - fallback: {}", t.toString());
        throw new BusinessException(ScoringErrorCode.AI_UNAVAILABLE);
    }

}
