package com.newspeaking.beapi.modules.scoring.domain;

public record ScoreBreakdown(
        Double overall,
        Double pronunciation,
        Double context,
        Double grammar,
        Double keywordUsage
) {
}
