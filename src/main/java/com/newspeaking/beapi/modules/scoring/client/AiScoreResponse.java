package com.newspeaking.beapi.modules.scoring.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.newspeaking.beapi.modules.scoring.domain.IpaCode;
import com.newspeaking.beapi.modules.scoring.domain.ScoreBreakdown;

import java.util.*;

public record AiScoreResponse(
        @JsonProperty("overall_score")
        Double overallScore,

        @JsonProperty("recognized_text")
        RecognizedText recognizedText,

        @JsonProperty("word_analysis")
        List<WordAnalysis> wordAnalysis,

        @JsonProperty("grammar_check")
        Check grammarCheck,

        @JsonProperty("context_check")
        Check contextCheck,

        @JsonProperty("reference_answer")
        ReferenceAnswer referenceAnswer,

        @JsonProperty("word_usage")
        WordUsage wordUsage,

        @JsonProperty("feedback")
        Feedback feedback
) {
        public record RecognizedText(String whisper, String wav2vec) {
        }

        public record WordAnalysis(String answer, String submit, Double score, String feedback, List<Phoneme> phonemes) {
        }

        public record Phoneme(String target, String actual, Double score, String feedback) {
        }

        public record Check(String original, String corrected, Double score, Integer errors, String feedback) {
        }

        public record ReferenceAnswer(String content, @JsonProperty("content_ko") String contentKo) {
        }

        public record WordUsage(
                @JsonProperty("usage_rate") Double usageRate,
                @JsonProperty("used_words") List<String> usedWords,
                @JsonProperty("unused_words") List<String> unusedWords,
                @JsonProperty("total_words") Integer totalWords
        ) {
        }

        public record Feedback(List<String> strengths, List<String> improvements) {
        }

        public ScoreBreakdown toScoreBreakdown() {
                return new ScoreBreakdown(
                        overallScore,
                        pronunciationAverage(),
                        contextCheck != null ? contextCheck.score() : null,
                        grammarCheck != null ? grammarCheck.score() : null,
                        wordUsage != null ? wordUsage.usageRate() : null);
        }

        public Map<IpaCode, Double> toIpaAverages() {
                Map<IpaCode, List<Double>> scoresByCode = new EnumMap<>(IpaCode.class);
                for (WordAnalysis wa : Optional.ofNullable(wordAnalysis).orElseGet(Collections::emptyList)) {
                        for (Phoneme p : Optional.ofNullable(wa.phonemes()).orElseGet(Collections::emptyList)) {
                                if (p.score() == null) {
                                        continue;
                                }
                                IpaCode.safeFromIpa(p.target()).ifPresent(code ->
                                        scoresByCode.computeIfAbsent(code, k -> new ArrayList<>()).add(p.score()));
                        }
                }

                Map<IpaCode, Double> averages = new EnumMap<>(IpaCode.class);
                scoresByCode.forEach((code, scores) ->
                        averages.put(code, scores.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
                return averages;
        }

        private Double pronunciationAverage() {
                if (wordAnalysis == null || wordAnalysis.isEmpty()) {
                        return 0.0;
                }
                return wordAnalysis.stream()
                        .mapToDouble(w -> w.score() != null ? w.score() : 0.0)
                        .average()
                        .orElse(0.0);
        }
}

