package com.newspeaking.beapi.modules.scoring.service;

import com.newspeaking.beapi.common.dto.ApiResponse;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.async.DeferredResult;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class ScoringWaitRegistry {

    private final Map<Long, List<Waiter>> waiters = new ConcurrentHashMap<>();

    private record Waiter(DeferredResult<ApiResponse<ScoringResultResponse>> deferred, String requestId) {
    }

    public void register(Long learnHistoryId, DeferredResult<ApiResponse<ScoringResultResponse>> deferred, String requestId) {
        Waiter waiter = new Waiter(deferred, requestId);
        waiters.computeIfAbsent(learnHistoryId, key -> new CopyOnWriteArrayList<>()).add(waiter);
        deferred.onCompletion(() -> unregister(learnHistoryId, waiter));
    }

    private void unregister(Long learnHistoryId, Waiter waiter) {
        waiters.computeIfPresent(learnHistoryId, (key, list) -> {
            list.remove(waiter);
            return list.isEmpty() ? null : list;
        });
    }

    public void complete(Long learnHistoryId, ScoringResultResponse response) {
        List<Waiter> waiting = waiters.remove(learnHistoryId);

        if (waiting == null) return;

        for (Waiter waiter : waiting) {
            waiter.deferred().setResult(ApiResponse.success(response, waiter.requestId()));
        }
    }
}
