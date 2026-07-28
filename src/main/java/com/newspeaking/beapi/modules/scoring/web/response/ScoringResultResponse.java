package com.newspeaking.beapi.modules.scoring.web.response;

import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;

public record ScoringResultResponse(
        Long learnHistoryId,
        String status,
        Double categorySimilarityScore,
        Double grammarScore,
        Double keywordUsageScore,
        Double pronunciationScore
) {
    public static ScoringResultResponse from(LearningHistory history) {
        return new ScoringResultResponse(
                history.getId(),
                history.getStatus().name(),
                history.getCategorySimilarityScore(),
                history.getGrammarScore(),
                history.getKeywordUsageScore(),
                history.getPronunciationScore()
        );
    }
}
