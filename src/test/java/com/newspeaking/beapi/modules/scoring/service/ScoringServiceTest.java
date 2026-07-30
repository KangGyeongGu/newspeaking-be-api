package com.newspeaking.beapi.modules.scoring.service;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.client.AiScoringClient;
import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;
import com.newspeaking.beapi.modules.scoring.domain.ScoreBreakdown;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import com.newspeaking.beapi.modules.scoring.queue.ScoringJob;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.modules.scoring.storage.AudioStorage;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
@DisplayName("채점 서비스 단위 테스트")
class ScoringServiceTest {

    private static final ScoringJob JOB =
            new ScoringJob(5L, "audio/5/a.webm", "technology", List.of("technology"), "tech");

    private static AiScoreResponse ai() {
        return new AiScoreResponse(
                88.0,
                new AiScoreResponse.RecognizedText("technology", "teknology"),
                List.of(new AiScoreResponse.WordAnalysis("technology", "teknology", 85.0, "",
                        List.of(new AiScoreResponse.Phoneme("t", "t", 97.5, "")))),
                new AiScoreResponse.Check("o", "c", 92.0, 1, ""),
                new AiScoreResponse.Check("o", "c", 88.0, 0, ""),
                new AiScoreResponse.ReferenceAnswer("ref", "참조"),
                new AiScoreResponse.WordUsage(75.0, List.of("technology"), List.of(), 1),
                new AiScoreResponse.Feedback(List.of(), List.of()));
    }

    @Mock
    private AiScoringClient aiScoringClient;
    @Mock
    private AudioStorage audioStorage;
    @Mock
    private LearningHistoryRepository learningHistoryRepository;
    @Mock
    private ScoringResultWriter resultWriter;

    @InjectMocks
    private ScoringService scoringService;

    @Test
    @DisplayName("대기 중인 이력은 오디오를 내려받아 AI로 채점하고 결과를 영속·아카이브한다")
    void complete_withPending_evaluatesAndPersists() {
        AiScoreResponse ai = ai();
        given(learningHistoryRepository.findById(5L))
                .willReturn(Optional.of(LearningHistory.pending(1L, "tech")));
        given(audioStorage.download("audio/5/a.webm")).willReturn(new byte[]{1, 2, 3});
        given(audioStorage.archive("audio/5/a.webm")).willReturn("audio/processed/a.webm");
        given(aiScoringClient.evaluate(any(), any(), eq(List.of("technology")), eq("technology"))).willReturn(ai);

        scoringService.complete(JOB);

        then(audioStorage).should().archive("audio/5/a.webm");
        then(resultWriter).should().persist(5L, ai, "audio/processed/a.webm", List.of("technology"));
    }

    @Test
    @DisplayName("이미 처리된 이력은 오디오 다운로드도 AI 호출도 하지 않는다")
    void complete_withNonPending_skips() {
        LearningHistory done = LearningHistory.pending(1L, "tech");
        done.complete(new ScoreBreakdown(88.0, 85.0, 88.0, 92.0, 75.0), "audio/5/a.webm", "{}");
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.of(done));

        scoringService.complete(JOB);

        then(audioStorage).should(never()).download(any());
        then(aiScoringClient).should(never()).evaluate(any(), any(), any(), any());
        then(resultWriter).should(never()).persist(any(), any(), any(), any());
    }

    @Test
    @DisplayName("존재하지 않는 이력은 처리하지 않는다")
    void complete_withMissingHistory_skips() {
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.empty());

        scoringService.complete(JOB);

        then(audioStorage).should(never()).download(any());
    }

    @Test
    @DisplayName("본인 이력의 결과를 상태·결과와 함께 돌려준다")
    void getResult_withOwner_returnsResult() {
        LearningHistory history = LearningHistory.pending(1L, "tech");
        history.complete(new ScoreBreakdown(88.0, 85.0, 88.0, 92.0, 75.0), "audio/5/a.webm", "{\"overall_score\":88.0}");
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.of(history));

        ScoringResultResponse result = scoringService.getResult(5L, 1L);

        assertThat(result.status()).isEqualTo("DONE");
        assertThat(result.result()).isNotNull();
    }

    @Test
    @DisplayName("타인의 이력 조회는 결과 없음으로 거부한다")
    void getResult_withOtherMember_throwsNotFound() {
        given(learningHistoryRepository.findById(5L))
                .willReturn(Optional.of(LearningHistory.pending(1L, "tech")));

        BusinessException ex = catchThrowableOfType(
                BusinessException.class, () -> scoringService.getResult(5L, 2L));

        assertThat(ex.getErrorCode()).isEqualTo(ScoringErrorCode.RESULT_NOT_FOUND);
    }

    @Test
    @DisplayName("존재하지 않는 이력 조회는 결과 없음으로 거부한다")
    void getResult_withMissingHistory_throwsNotFound() {
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.empty());

        BusinessException ex = catchThrowableOfType(
                BusinessException.class, () -> scoringService.getResult(5L, 1L));

        assertThat(ex.getErrorCode()).isEqualTo(ScoringErrorCode.RESULT_NOT_FOUND);
    }
}
