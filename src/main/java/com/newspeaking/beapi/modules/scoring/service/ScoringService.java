package com.newspeaking.beapi.modules.scoring.service;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.client.AiScoringClient;
import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;
import com.newspeaking.beapi.modules.scoring.event.ScoringCompletedEvent;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import com.newspeaking.beapi.modules.scoring.queue.ScoringJob;
import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.modules.scoring.storage.AudioStorage;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScoringService {

    private final AiScoringClient aiScoringClient;
    private final LearningHistoryRepository learningHistoryRepository;
    private final ScoringResultWriter scoringResultWriter;
    private final AudioStorage audioStorage;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public Long createPending(String newsCategory, Long memberId) {
        LearningHistory history = LearningHistory.pending(memberId, newsCategory);
        learningHistoryRepository.save(history);
        return history.getId();
    }

    public void complete(ScoringJob job) {
        boolean processable = learningHistoryRepository.findById(job.learnHistoryId())
                .filter(LearningHistory::isPending)
                .isPresent();

        if (!processable) {
            log.info("[SCORING] 재처리 건너뜀 learnHistoryId={}", job.learnHistoryId());
            return;
        }

        byte[] audio = audioStorage.download(job.audioKey());
        AiScoreResponse ai = aiScoringClient.evaluate(audio, audioStorage.filenameOf(job.audioKey()), job.words(), job.keyword());
        String storedKey = archiveOrKeep(job.audioKey());
        scoringResultWriter.persist(job.learnHistoryId(), ai, storedKey, job.words());
    }

    @Transactional
    public void fail(Long learnHistoryId) {
        learningHistoryRepository.findById(learnHistoryId).ifPresent(history -> {
            history.fail();
            eventPublisher.publishEvent(new ScoringCompletedEvent(learnHistoryId));
        });
    }

    @Transactional(readOnly = true)
    public ScoringResultResponse getResult(Long learnHistoryId, Long memberId) {
        LearningHistory history = learningHistoryRepository.findById(learnHistoryId)
                .filter(h -> h.getMemberId().equals(memberId))
                .orElseThrow(() -> new BusinessException(ScoringErrorCode.RESULT_NOT_FOUND));
        return new ScoringResultResponse(history.getId(), history.getStatus().name(), history.getResultJson());
    }

    private String archiveOrKeep(String audioKey) {
        try {
            return audioStorage.archive(audioKey);
        } catch (Exception ex) {
            log.warn("[SCORING] 오디오 아카이브 실패, 원본 유지 audioKey={}: {}", audioKey, ex.toString());
            return audioKey;
        }
    }
}
