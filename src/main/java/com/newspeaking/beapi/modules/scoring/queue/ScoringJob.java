package com.newspeaking.beapi.modules.scoring.queue;

import java.util.List;

public record ScoringJob(
        Long learnHistoryId,
        String audioKey,
        String keyword,
        List<String> words,
        String newsCategory
) {
}
