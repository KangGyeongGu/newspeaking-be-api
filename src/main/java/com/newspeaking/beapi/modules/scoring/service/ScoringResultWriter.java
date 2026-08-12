package com.newspeaking.beapi.modules.scoring.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.domain.*;
import com.newspeaking.beapi.modules.scoring.event.ScoringCompletedEvent;
import com.newspeaking.beapi.modules.scoring.repository.IpaScoreRepository;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.modules.scoring.repository.WordEvaluationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Component
@RequiredArgsConstructor
public class ScoringResultWriter {

    private final LearningHistoryRepository learningHistoryRepository;
    private final IpaScoreRepository ipaScoreRepository;
    private final WordEvaluationRepository wordEvaluationRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void persist(Long learnHistoryId, AiScoreResponse ai, String audioKey, List<String> words) {
        LearningHistory history = learningHistoryRepository.findById(learnHistoryId).orElse(null);
        if (history == null) return;

        if (!history.complete(ai.toScoreBreakdown(), audioKey, serialize(ai))) return;

        IpaScore ipaScore = IpaScore.of(history.getId(), ai.toIpaAverages());
        ipaScoreRepository.save(ipaScore);
        history.linkIpaScore(ipaScore.getId());

        saveWordEvaluation(history.getId(), ai.wordAnalysis(), words);

        eventPublisher.publishEvent(new ScoringCompletedEvent(history.getId()));
    }

    private String serialize(AiScoreResponse ai) {
        try {
            return objectMapper.writeValueAsString(ai);
        } catch (Exception e) {
            throw new IllegalStateException("채점 결과 직렬화 실패", e);
        }
    }

    private void saveWordEvaluation(Long learnHistoryId, List<AiScoreResponse.WordAnalysis> analyses, List<String> words) {
        if (words == null || words.isEmpty()) {
            return;
        }

        Map<String, List<Double>> scoresByAnswer = new HashMap<>();
        for (AiScoreResponse.WordAnalysis wordAnalysis : Optional.ofNullable(analyses).orElseGet(Collections::emptyList)) {
            if (wordAnalysis.answer() == null || wordAnalysis.answer().isBlank()) continue;

            scoresByAnswer.computeIfAbsent(wordAnalysis.answer().trim().toLowerCase(Locale.ROOT), k -> new ArrayList<>())
                    .add(wordAnalysis.score() != null ? wordAnalysis.score() : 0.0);
        }
        if (scoresByAnswer.isEmpty()) return;


        List<WordEvaluation> evaluations = new ArrayList<>();
        for (String word : words) {
            if (word == null || word.isBlank()) continue;

            String normalized = word.trim();
            List<Double> scores = scoresByAnswer.get(normalized.toLowerCase(Locale.ROOT));
            if (scores == null) continue;

            for (Double score : scores) {
                evaluations.add(WordEvaluation.of(learnHistoryId, normalized, score));
            }
        }

        if (!evaluations.isEmpty()) {
            wordEvaluationRepository.saveAll(evaluations);
        }
    }
}
