package com.newspeaking.beapi.modules.scoring.web.response;

import com.fasterxml.jackson.annotation.JsonRawValue;

public record ScoringResultResponse(
        Long learnHistoryId,
        String status,
        @JsonRawValue String result
) {
}
