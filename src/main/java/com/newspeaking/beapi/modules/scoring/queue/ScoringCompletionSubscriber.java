package com.newspeaking.beapi.modules.scoring.queue;

import com.newspeaking.beapi.modules.scoring.repository.LearningHistoryRepository;
import com.newspeaking.beapi.modules.scoring.service.ScoringWaitRegistry;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScoringCompletionSubscriber implements MessageListener {

    private final LearningHistoryRepository learningHistoryRepository;
    private final ScoringWaitRegistry waitRegistry;

    @Override
    public void onMessage(Message message, @Nullable byte[] pattern) {
        try {
            Long learnHistoryId = Long.valueOf(new String(message.getBody(), StandardCharsets.UTF_8));
            learningHistoryRepository.findById(learnHistoryId)
                    .map(history -> new ScoringResultResponse(history.getId(), history.getStatus().name(), history.getResultJson()))
                    .ifPresent(response -> waitRegistry.complete(learnHistoryId, response));
        } catch (Exception ex) {
            log.warn("[SCORING] 완료 시그널 처리 실패: {}", ex.toString());
        }
    }
}
