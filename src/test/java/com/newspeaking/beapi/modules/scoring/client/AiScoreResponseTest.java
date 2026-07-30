package com.newspeaking.beapi.modules.scoring.client;

import com.newspeaking.beapi.modules.scoring.domain.IpaCode;
import com.newspeaking.beapi.modules.scoring.domain.ScoreBreakdown;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AI 응답 → 도메인 변환 단위 테스트")
class AiScoreResponseTest {

    @Test
    @DisplayName("toScoreBreakdown은 점수를 매핑하고 발음은 단어 점수 평균으로 계산한다")
    void toScoreBreakdown_mapsAndAveragesPronunciation() {
        AiScoreResponse ai = new AiScoreResponse(
                88.0, null,
                List.of(word(80.0), word(90.0)),
                new AiScoreResponse.Check("o", "c", 92.0, 1, ""),   // grammarCheck
                new AiScoreResponse.Check("o", "c", 70.0, 0, ""),   // contextCheck
                null,
                new AiScoreResponse.WordUsage(75.0, List.of(), List.of(), 0),
                null);

        ScoreBreakdown b = ai.toScoreBreakdown();

        assertThat(b.overall()).isEqualTo(88.0);
        assertThat(b.pronunciation()).isEqualTo(85.0);
        assertThat(b.grammar()).isEqualTo(92.0);
        assertThat(b.context()).isEqualTo(70.0);
        assertThat(b.keywordUsage()).isEqualTo(75.0);
    }

    @Test
    @DisplayName("중첩 필드가 null이면 해당 점수는 null, 단어 분석이 비면 발음은 0")
    void toScoreBreakdown_withNulls_yieldsNullScoresAndZeroPronunciation() {
        AiScoreResponse ai = new AiScoreResponse(
                50.0, null, List.of(), null, null, null, null, null);

        ScoreBreakdown b = ai.toScoreBreakdown();

        assertThat(b.pronunciation()).isEqualTo(0.0);
        assertThat(b.context()).isNull();
        assertThat(b.grammar()).isNull();
        assertThat(b.keywordUsage()).isNull();
    }

    @Test
    @DisplayName("toIpaAverages는 음소를 IPA 코드로 매핑해 평균내고, 미지 IPA·null 점수는 제외한다")
    void toIpaAverages_mapsKnownAveragesAndSkipsUnknownOrNull() {
        AiScoreResponse ai = new AiScoreResponse(
                0.0, null,
                List.of(new AiScoreResponse.WordAnalysis("w", "w", 0.0, "",
                        List.of(
                                new AiScoreResponse.Phoneme("t", "t", 90.0, ""),
                                new AiScoreResponse.Phoneme("t", "t", 80.0, ""),
                                new AiScoreResponse.Phoneme("ɑ", "ɑ", 70.0, ""),
                                new AiScoreResponse.Phoneme("???", "x", 50.0, ""),
                                new AiScoreResponse.Phoneme("k", "k", null, "")
                        ))),
                null, null, null, null, null);

        Map<IpaCode, Double> averages = ai.toIpaAverages();

        assertThat(averages)
                .hasSize(2)
                .containsEntry(IpaCode.T, 85.0)
                .containsEntry(IpaCode.AA, 70.0)
                .doesNotContainKey(IpaCode.K);
    }

    private static AiScoreResponse.WordAnalysis word(double score) {
        return new AiScoreResponse.WordAnalysis("w", "w", score, "", List.of());
    }
}
