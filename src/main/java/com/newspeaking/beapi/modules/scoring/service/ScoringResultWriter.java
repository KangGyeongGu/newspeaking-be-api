package com.newspeaking.beapi.modules.scoring.service;

import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.domain.IpaScore;
import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;
import com.newspeaking.beapi.modules.scoring.domain.ScoringStatus;
import com.newspeaking.beapi.modules.scoring.repository.IpaScoreRepository;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class ScoringResultWriter {

    private final LearningHistoryRepository learningHistoryRepository;
    private final IpaScoreRepository ipaScoreRepository;

    @Transactional
    public void persist(Long learnHistoryId, AiScoreResponse ai) {
        LearningHistory history = learningHistoryRepository.findById(learnHistoryId).orElse(null);
        if (history == null || history.getStatus() != ScoringStatus.PENDING) return;

        history.complete(ai);
        IpaScore ipaScore = IpaScore.of(history.getId(), ai.phonemes());
        ipaScoreRepository.save(ipaScore);
        history.linkIpaScore(ipaScore.getId());
    }
}
