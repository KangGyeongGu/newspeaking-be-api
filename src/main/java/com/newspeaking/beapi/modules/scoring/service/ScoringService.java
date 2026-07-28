package com.newspeaking.beapi.modules.scoring.service;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.client.AiScoringClient;
import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;
import com.newspeaking.beapi.modules.scoring.domain.ScoringStatus;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.modules.scoring.web.request.SubmitScoreRequest;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScoringService {

    private final AiScoringClient aiScoringClient;
    private final LearningHistoryRepository learningHistoryRepository;
    private final ScoringResultWriter scoringResultWriter;

    @Transactional
    public Long createPending(SubmitScoreRequest request, Long memberId) {
        LearningHistory history = LearningHistory.pending(memberId, request);
        learningHistoryRepository.save(history);
        return history.getId();
    }

    public void complete(Long learnHistoryId, SubmitScoreRequest request) {
        ScoringStatus status = learningHistoryRepository.findById(learnHistoryId)
                .map(LearningHistory::getStatus)
                .orElse(null);

        if (status != ScoringStatus.PENDING) {
            log.info("[SCORING] 재처리 건너뜀. learnHistoryId={} status={}", learnHistoryId, status);
            return;
        }

        AiScoreResponse ai = aiScoringClient.evaluate(request);
        scoringResultWriter.persist(learnHistoryId, ai);
    }

    @Transactional
    public void fail(Long learnHistoryId) {
        learningHistoryRepository.findById(learnHistoryId).ifPresent(LearningHistory::fail);
    }

    @Transactional(readOnly = true)
    public ScoringResultResponse getResult(Long learnHistoryId, Long memberId) {
        LearningHistory history = learningHistoryRepository.findById(learnHistoryId)
                .filter(h -> h.getMemberId().equals(memberId))
                .orElseThrow(() -> new BusinessException(ScoringErrorCode.RESULT_NOT_FOUND));
        return ScoringResultResponse.from(history);
    }
}
