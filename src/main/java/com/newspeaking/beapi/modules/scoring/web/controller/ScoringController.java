package com.newspeaking.beapi.modules.scoring.web.controller;

import com.newspeaking.beapi.common.exception.BusinessException;
import com.newspeaking.beapi.common.util.SecurityUtil;
import com.newspeaking.beapi.modules.scoring.exception.ScoringErrorCode;
import com.newspeaking.beapi.modules.scoring.queue.ScoringQueue;
import com.newspeaking.beapi.modules.scoring.service.ScoringService;
import com.newspeaking.beapi.modules.scoring.web.request.SubmitScoreRequest;
import com.newspeaking.beapi.modules.scoring.web.response.ScoringResultResponse;
import com.newspeaking.beapi.modules.scoring.web.response.SubmitAcceptedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/learning")
@RequiredArgsConstructor
public class ScoringController {

    private final ScoringService scoringService;
    private final ScoringQueue scoringQueue;

    @PostMapping("/submit")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmitAcceptedResponse submit(@Valid @RequestBody SubmitScoreRequest request) {
        Long memberId = Long.valueOf(SecurityUtil.getCurrentUserId());
        Long learnHistoryId = scoringService.createPending(request, memberId);

        try {
            scoringQueue.enqueue(learnHistoryId, request);
        } catch (Exception ex) {
            scoringService.fail(learnHistoryId);
            throw new BusinessException(ScoringErrorCode.QUEUE_UNAVAILABLE);
        }

        return new SubmitAcceptedResponse(learnHistoryId);
    }

    @GetMapping("/results/{learnHistoryId}")
    @ResponseStatus(HttpStatus.OK)
    public ScoringResultResponse result(@PathVariable Long learnHistoryId) {
        Long memberId = Long.valueOf(SecurityUtil.getCurrentUserId());
        return scoringService.getResult(learnHistoryId, memberId);
    }
}
