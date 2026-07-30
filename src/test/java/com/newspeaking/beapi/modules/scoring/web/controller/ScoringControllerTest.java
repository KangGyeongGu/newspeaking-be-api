package com.newspeaking.beapi.modules.scoring.web.controller;

import com.newspeaking.beapi.modules.scoring.queue.ScoringJob;
import com.newspeaking.beapi.modules.scoring.queue.ScoringQueue;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import com.newspeaking.beapi.modules.scoring.storage.AudioStorage;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ScoringController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("채점 컨트롤러 웹 슬라이스 테스트")
class ScoringControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ScoringService scoringService;
    @MockitoBean
    private ScoringQueue scoringQueue;
    @MockitoBean
    private AudioStorage audioStorage;

    @BeforeEach
    void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("1", null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockMultipartFile audio() {
        return new MockMultipartFile("speechAnswer", "a.webm", "audio/webm", new byte[]{1, 2, 3});
    }

    @Test
    @DisplayName("제출은 오디오를 저장·적재하고 202와 이력 id를 공통 응답 형식으로 돌려준다")
    void submit_returns202AndEnqueues() throws Exception {
        given(scoringService.createPending(any(), eq(1L))).willReturn(7L);
        given(audioStorage.upload(eq(7L), any(), any(), any())).willReturn("audio/7/a.webm");

        mockMvc.perform(multipart("/api/v1/learning/submit")
                        .file(audio())
                        .param("keyword", "technology")
                        .param("words", "technology")
                        .param("newsCategory", "tech"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.learnHistoryId").value(7))
                .andExpect(jsonPath("$.meta.serverTime").exists());

        then(scoringQueue).should().enqueue(any(ScoringJob.class));
    }

    @Test
    @DisplayName("큐 적재에 실패하면 이력을 FAILED로 보상하고 503을 돌려준다")
    void submit_whenEnqueueFails_compensatesAndReturns503() throws Exception {
        given(scoringService.createPending(any(), eq(1L))).willReturn(7L);
        given(audioStorage.upload(eq(7L), any(), any(), any())).willReturn("audio/7/a.webm");
        willThrow(new IllegalStateException("redis down")).given(scoringQueue).enqueue(any(ScoringJob.class));

        mockMvc.perform(multipart("/api/v1/learning/submit")
                        .file(audio())
                        .param("keyword", "technology")
                        .param("words", "technology")
                        .param("newsCategory", "tech"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("QUEUE_UNAVAILABLE"));

        then(scoringService).should().fail(7L);
    }

    @Test
    @DisplayName("음성 파일이 없으면 400으로 거부하고 이력을 만들지 않는다")
    void submit_withoutAudio_returns400() throws Exception {
        mockMvc.perform(multipart("/api/v1/learning/submit")
                        .param("keyword", "technology")
                        .param("words", "technology")
                        .param("newsCategory", "tech"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        then(scoringService).should(never()).createPending(any(), any());
        then(scoringQueue).should(never()).enqueue(any());
    }

    @Test
    @DisplayName("필수 필드가 비어 있으면 400으로 거부하고 이력을 만들지 않는다")
    void submit_withMissingFields_returns400() throws Exception {
        mockMvc.perform(multipart("/api/v1/learning/submit")
                        .file(audio()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        then(scoringService).should(never()).createPending(any(), any());
        then(scoringQueue).should(never()).enqueue(any());
    }

    @Test
    @DisplayName("결과 조회는 현재 사용자 기준으로 위임한다")
    void result_delegatesWithCurrentMember() throws Exception {
        given(scoringService.getResult(7L, 1L))
                .willReturn(new ScoringResultResponse(7L, "DONE", "{\"overall_score\":88.0}"));

        mockMvc.perform(get("/api/v1/learning/results/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.result.overall_score").value(88.0));
    }
}
