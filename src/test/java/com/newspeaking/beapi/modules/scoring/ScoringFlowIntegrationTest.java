package com.newspeaking.beapi.modules.scoring;

import com.newspeaking.beapi.common.security.JwtTokenProvider;
import com.newspeaking.beapi.config.QueueRedis;
import com.newspeaking.beapi.modules.auth.domain.Member;
import com.newspeaking.beapi.modules.auth.repository.MemberRepository;
import com.newspeaking.beapi.modules.scoring.domain.IpaScore;
import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;
import com.newspeaking.beapi.modules.scoring.domain.ScoringStatus;
import com.newspeaking.beapi.modules.scoring.repository.IpaScoreRepository;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.support.IntegrationTestSupport;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("채점 플로우 통합 테스트")
class ScoringFlowIntegrationTest extends IntegrationTestSupport {

    private static final String AI_JSON = """
            {"overall_score":88.0,
             "recognized_text":{"whisper":"technology","wav2vec":"teknology"},
             "word_analysis":[{"answer":"technology","submit":"teknology","score":85.0,"feedback":"",
               "phonemes":[{"target":"t","actual":"t","score":97.5,"feedback":""},
                           {"target":"ɑ","actual":"ɑ","score":85.0,"feedback":""}]}],
             "grammar_check":{"original":"o","corrected":"c","score":92.0,"errors":1,"feedback":""},
             "context_check":{"original":"o","corrected":"c","score":88.0,"errors":0,"feedback":""},
             "reference_answer":{"content":"ref","content_ko":"참조"},
             "word_usage":{"usage_rate":75.0,"used_words":["technology"],"unused_words":[],"total_words":1},
             "feedback":{"strengths":[],"improvements":[]}}
            """;

    private static final HttpServer MOCK_AI;
    private static volatile boolean aiDown = false;

    static {
        try {
            MOCK_AI = HttpServer.create(new InetSocketAddress(0), 0);
            MOCK_AI.createContext("/evaluation", exchange -> {
                if (aiDown) {
                    exchange.sendResponseHeaders(500, -1);
                    exchange.close();
                    return;
                }
                byte[] body = AI_JSON.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            MOCK_AI.setExecutor(Executors.newFixedThreadPool(4));
            MOCK_AI.start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void scoringProperties(DynamicPropertyRegistry registry) {
        registry.add("ai.base-url", () -> "http://localhost:" + MOCK_AI.getAddress().getPort());
        registry.add("scoring.queue.consumer-enabled", () -> "true");
        registry.add("scoring.queue.reclaim-idle-ms", () -> "1000");
        registry.add("scoring.queue.max-delivery", () -> "0");
    }

    @Autowired
    private JwtTokenProvider jwtTokenProvider;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private LearningHistoryRepository learningHistoryRepository;
    @Autowired
    private IpaScoreRepository ipaScoreRepository;
    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;
    @Autowired
    @QueueRedis
    private StringRedisTemplate queueRedis;

    @BeforeEach
    void resetScoringState() {
        circuitBreakerRegistry.circuitBreaker("aiScoring").reset();
        queueRedis.delete("scoring:jobs:dlq");
    }

    @Test
    @DisplayName("제출한 음성은 워커가 채점해 DONE으로 조회되고 음소 점수가 저장된다")
    void submit_thenWorkerScores_andPollingReturnsDone() throws Exception {
        aiDown = false;
        String token = tokenForNewMember();

        Long id = submit(token);
        awaitStatus(id, ScoringStatus.DONE, 15_000);

        mockMvc.perform(get("/api/v1/learning/results/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));

        LearningHistory history = learningHistoryRepository.findById(id).orElseThrow();
        assertThat(history.getPronunciationScore()).isEqualTo(85.0);

        IpaScore ipaScore = ipaScoreRepository.findById(history.getIpaScoreId()).orElseThrow();
        assertThat(ipaScore.getTScore()).isEqualTo(97.5);
        assertThat(ipaScore.getLearningHistoryId()).isEqualTo(id);
    }

    @Test
    @DisplayName("AI가 계속 실패하면 작업은 DLQ로 격리되고 이력은 FAILED가 된다")
    void submit_whenAiKeepsFailing_movesToDlqAndFails() throws Exception {
        aiDown = true;
        try {
            String token = tokenForNewMember();

            Long id = submit(token);
            awaitStatus(id, ScoringStatus.FAILED, 30_000);

            mockMvc.perform(get("/api/v1/learning/results/" + id)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("FAILED"));
        } finally {
            aiDown = false;
        }
    }

    private String tokenForNewMember() {
        Member member = memberRepository.save(Member.create(null, "scorer"));
        return jwtTokenProvider.createAccessToken(String.valueOf(member.getId()), List.of("ROLE_USER"));
    }

    private Long submit(String token) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/learning/submit")
                        .file(new MockMultipartFile("speechAnswer", "a.webm", "audio/webm", "audio-bytes".getBytes(StandardCharsets.UTF_8)))
                        .param("keyword", "technology")
                        .param("words", "technology")
                        .param("newsCategory", "tech")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.learnHistoryId").isNumber())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("learnHistoryId").asLong();
    }

    private void awaitStatus(Long id, ScoringStatus expected, long timeoutMillis) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (System.currentTimeMillis() < deadline) {
            ScoringStatus status = learningHistoryRepository.findById(id)
                    .map(LearningHistory::getStatus)
                    .orElse(null);
            if (status == expected) {
                return;
            }
            Thread.sleep(200);
        }
        fail("이력 %d 가 %d ms 안에 %s 로 전이되지 않았다".formatted(id, timeoutMillis, expected));
    }
}
