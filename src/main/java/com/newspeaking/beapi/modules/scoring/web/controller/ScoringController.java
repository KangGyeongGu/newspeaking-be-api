package com.newspeaking.beapi.modules.scoring.web.controller;

import com.newspeaking.beapi.common.dto.ApiResponse;
import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.common.filter.RequestIdFilter;
import com.newspeaking.beapi.common.util.SecurityUtil;
import com.newspeaking.beapi.modules.scoring.domain.ScoringStatus;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import com.newspeaking.beapi.modules.scoring.queue.ScoringJob;
import com.newspeaking.beapi.modules.scoring.queue.ScoringQueue;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import com.newspeaking.beapi.modules.scoring.service.ScoringWaitRegistry;
import com.newspeaking.beapi.modules.scoring.storage.AudioStorage;
import com.newspeaking.beapi.modules.scoring.web.request.SubmitScoreRequest;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import com.newspeaking.beapi.modules.scoring.web.response.SubmitAcceptedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/learning")
@RequiredArgsConstructor
public class ScoringController {

    private final ScoringService scoringService;
    private final ScoringQueue scoringQueue;
    private final AudioStorage audioStorage;
    private final ScoringWaitRegistry waitRegistry;

    private static final long WAIT_TIMEOUT_MS = 25_000L;

    @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmitAcceptedResponse submit(@Valid @ModelAttribute SubmitScoreRequest request) {
        MultipartFile audio = request.speechAnswer();
        Long memberId = Long.valueOf(SecurityUtil.getCurrentUserId());
        Long learnHistoryId = scoringService.createPending(request.newsCategory(), memberId);

        try {
            String audioKey = audioStorage.upload(learnHistoryId, audio.getBytes(), audio.getContentType(), audio.getOriginalFilename());
            scoringQueue.enqueue(new ScoringJob(learnHistoryId, audioKey, request.keyword(), request.words(), request.newsCategory()));
        } catch (Exception ex) {
            scoringService.fail(learnHistoryId);
            throw new BusinessException(ScoringErrorCode.QUEUE_UNAVAILABLE);
        }

        return new SubmitAcceptedResponse(learnHistoryId);
    }

    @GetMapping("/results/{learnHistoryId}")
    @ResponseStatus(HttpStatus.OK)
    public DeferredResult<ApiResponse<ScoringResultResponse>> result(@PathVariable Long learnHistoryId) {
        Long memberId = Long.valueOf(SecurityUtil.getCurrentUserId());
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        DeferredResult<ApiResponse<ScoringResultResponse>> deferred = new DeferredResult<>(WAIT_TIMEOUT_MS);

        ScoringResultResponse current = scoringService.getResult(learnHistoryId, memberId);
        if (!ScoringStatus.PENDING.name().equals(current.status())) {
            deferred.setResult(ApiResponse.success(current, requestId));
            return deferred;
        }

        deferred.onTimeout(() -> deferred.setResult(ApiResponse.success(current, requestId)));
        waitRegistry.register(learnHistoryId, deferred, requestId);

        ScoringResultResponse recheck = scoringService.getResult(learnHistoryId, memberId);
        if (!ScoringStatus.PENDING.name().equals(recheck.status())) {
            deferred.setResult(ApiResponse.success(recheck, requestId));
        }

        return deferred;
    }
}
