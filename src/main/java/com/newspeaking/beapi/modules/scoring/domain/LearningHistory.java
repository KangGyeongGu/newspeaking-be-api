package com.newspeaking.beapi.modules.scoring.domain;
import com.newspeaking.beapi.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import com.newspeaking.beapi.modules.scoring.client.AiScoreResponse;
import com.newspeaking.beapi.modules.scoring.web.request.SubmitScoreRequest;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Entity
@Table(name = "learning_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LearningHistory extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "learn_history_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ScoringStatus status;

    @Column(name = "ipa_score_id", unique = true)
    private Long ipaScoreId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "category_similarity_score")
    private Double categorySimilarityScore;

    @Column(name = "grammar_score")
    private Double grammarScore;

    @Column(name = "keyword_usage_score")
    private Double keywordUsageScore;

    @Column(name = "pronunciation_score")
    private Double pronunciationScore;

    @Column(name = "keyword")
    private String keyword;

    @Column(name = "level")
    private String level;

    @Column(name = "news_category")
    private String newsCategory;

    @Column(name = "reference_answer")
    private String referenceAnswer;

    @Column(name = "response_text")
    private String responseText;

    @Column(name = "words")
    private String words;

    @Column(name = "words_used")
    private String wordsUsed;

    public static LearningHistory pending(Long memberId, SubmitScoreRequest request) {
        LearningHistory history = new LearningHistory();
        history.status = ScoringStatus.PENDING;
        history.memberId = memberId;
        history.keyword = request.keyword();
        history.level = request.level();
        history.newsCategory = request.newsCategory();
        history.responseText = request.responseText();
        history.words = joinWords(request.words());
        return history;
    }

    public void complete(AiScoreResponse ai) {
        if (this.status != ScoringStatus.PENDING) {
            return;
        }
        this.categorySimilarityScore = ai.categorySimilarityScore();
        this.grammarScore = ai.grammarScore();
        this.keywordUsageScore = ai.keywordUsageScore();
        this.pronunciationScore = ai.pronunciationScore();
        this.referenceAnswer = ai.referenceAnswer();
        this.wordsUsed = ai.wordsUsed();
        this.status = ScoringStatus.DONE;
    }

    public void fail() {
        if (this.status != ScoringStatus.PENDING) {
            return;
        }
        this.status = ScoringStatus.FAILED;
    }

    public void linkIpaScore(Long ipaScoreId) {
        this.ipaScoreId = ipaScoreId;
    }

    private static String joinWords(List<String> words) {
        return words == null ? null : String.join(",", words);
    }
}
