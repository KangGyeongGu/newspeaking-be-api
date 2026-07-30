package com.newspeaking.beapi.modules.scoring.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("LearningHistory 상태 전이 단위 테스트")
class LearningHistoryTest {

    private static ScoreBreakdown scores(double pronunciation) {
        return new ScoreBreakdown(88.0, pronunciation, 88.0, 92.0, 75.0);
    }

    @Test
    @DisplayName("완료된 이력은 다시 완료하거나 실패시킬 수 없다")
    void doneHistory_ignoresCompleteAndFail() {
        LearningHistory history = LearningHistory.pending(1L, "tech");
        assertThat(history.complete(scores(85.0), "audio/1/a.webm", "{}")).isTrue();

        assertThat(history.complete(scores(0.0), "audio/1/b.webm", "{}")).isFalse();
        history.fail();

        assertThat(history.getStatus()).isEqualTo(ScoringStatus.DONE);
        assertThat(history.getPronunciationScore()).isEqualTo(85.0);
    }

    @Test
    @DisplayName("실패한 이력은 다시 완료될 수 없다")
    void failedHistory_ignoresComplete() {
        LearningHistory history = LearningHistory.pending(1L, "tech");
        history.fail();

        assertThat(history.complete(scores(85.0), "audio/1/a.webm", "{}")).isFalse();

        assertThat(history.getStatus()).isEqualTo(ScoringStatus.FAILED);
        assertThat(history.getPronunciationScore()).isNull();
    }
}
