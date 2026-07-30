package com.newspeaking.beapi.modules.scoring.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.domain.*;
import com.newspeaking.beapi.modules.scoring.repository.IpaScoreRepository;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.modules.scoring.repository.WordEvaluationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
@DisplayName("채점 결과 영속 단위 테스트")
class ScoringResultWriterTest {

    private static AiScoreResponse ai() {
        return new AiScoreResponse(
                88.0,
                new AiScoreResponse.RecognizedText("technology", "teknology"),
                List.of(new AiScoreResponse.WordAnalysis("technology", "teknology", 85.0, "",
                        List.of(new AiScoreResponse.Phoneme("t", "t", 97.5, ""),
                                new AiScoreResponse.Phoneme("ɑ", "ɑ", 85.0, "")))),
                new AiScoreResponse.Check("o", "c", 92.0, 1, ""),
                new AiScoreResponse.Check("o", "c", 88.0, 0, ""),
                new AiScoreResponse.ReferenceAnswer("ref", "참조"),
                new AiScoreResponse.WordUsage(75.0, List.of("technology"), List.of(), 1),
                new AiScoreResponse.Feedback(List.of(), List.of()));
    }

    @Mock
    private LearningHistoryRepository learningHistoryRepository;
    @Mock
    private IpaScoreRepository ipaScoreRepository;
    @Mock
    private WordEvaluationRepository wordEvaluationRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private ScoringResultWriter resultWriter;

    @Test
    @DisplayName("대기 중인 이력에 점수·음소·단어 평가를 함께 저장한다")
    void persist_withPending_savesScoresAndIpaAndWords() {
        LearningHistory history = LearningHistory.pending(1L, "tech");
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.of(history));
        given(ipaScoreRepository.save(any(IpaScore.class))).willAnswer(inv -> inv.getArgument(0));

        resultWriter.persist(5L, ai(), "audio/5/a.webm", List.of("technology"));

        assertThat(history.getStatus()).isEqualTo(ScoringStatus.DONE);
        assertThat(history.getGrammarScore()).isEqualTo(92.0);
        assertThat(history.getPronunciationScore()).isEqualTo(85.0);

        ArgumentCaptor<IpaScore> ipaCaptor = ArgumentCaptor.forClass(IpaScore.class);
        then(ipaScoreRepository).should().save(ipaCaptor.capture());
        assertThat(ipaCaptor.getValue().getTScore()).isEqualTo(97.5);   // "t"
        assertThat(ipaCaptor.getValue().getAaScore()).isEqualTo(85.0);  // "ɑ" → AA

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<WordEvaluation>> wordsCaptor = ArgumentCaptor.forClass(List.class);
        then(wordEvaluationRepository).should().saveAll(wordsCaptor.capture());
        assertThat(wordsCaptor.getValue()).singleElement().satisfies(word -> {
            assertThat(word.getWord()).isEqualTo("technology");
            assertThat(word.getScore()).isEqualTo(85.0);
        });
    }

    @Test
    @DisplayName("이미 처리된 이력에는 다시 저장하지 않는다")
    void persist_withNonPending_skips() {
        LearningHistory done = LearningHistory.pending(1L, "tech");
        done.complete(new ScoreBreakdown(88.0, 85.0, 88.0, 92.0, 75.0), "audio/5/a.webm", "{}");
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.of(done));

        resultWriter.persist(5L, ai(), "audio/5/a.webm", List.of("technology"));

        then(ipaScoreRepository).should(never()).save(any());
        then(wordEvaluationRepository).should(never()).saveAll(any());
    }

    @Test
    @DisplayName("존재하지 않는 이력에는 저장하지 않는다")
    void persist_withMissingHistory_skips() {
        given(learningHistoryRepository.findById(5L)).willReturn(Optional.empty());

        resultWriter.persist(5L, ai(), "audio/5/a.webm", List.of("technology"));

        then(ipaScoreRepository).should(never()).save(any());
    }
}
