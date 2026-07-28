package com.newspeaking.beapi.modules.scoring.client;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

public record AiScoreResponse(
        @JsonProperty("category_similarity_score")
        Double categorySimilarityScore,

        @JsonProperty("grammar_score")
        Double grammarScore,

        @JsonProperty("keyword_usage_score")
        Double keywordUsageScore,

        @JsonProperty("pronunciation_score")
        Double pronunciationScore,

        @JsonProperty("reference_answer")
        String referenceAnswer,

        @JsonProperty("words_used")
        String wordsUsed,

        @JsonProperty("phonemes")
        Map<String, Double> phonemes
) {
}
