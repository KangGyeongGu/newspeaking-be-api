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

    @Column(name = "news_category")
    private String newsCategory;

    @Column(name = "audio_object_key")
    private String audioObjectKey;

    @Column(name = "overall_score")
    private Double overallScore;

    @Column(name = "pronunciation_score")
    private Double pronunciationScore;

    @Column(name = "context_check_score")
    private Double contextCheckScore;

    @Column(name = "grammar_score")
    private Double grammarScore;

    @Column(name = "keyword_usage_score")
    private Double keywordUsageScore;

    @Column(name = "result_json", columnDefinition = "text")
    private String resultJson;

    public static LearningHistory pending(Long memberId, String newsCategory) {
        LearningHistory history = new LearningHistory();
        history.status = ScoringStatus.PENDING;
        history.memberId = memberId;
        history.newsCategory = newsCategory;
        return history;
    }

    public boolean complete(ScoreBreakdown scores, String audioObjectKey, String resultJson) {
        if (this.status != ScoringStatus.PENDING) {
            return false;
        }
        this.overallScore = scores.overall();
        this.pronunciationScore = scores.pronunciation();
        this.contextCheckScore = scores.context();
        this.grammarScore = scores.grammar();
        this.keywordUsageScore = scores.keywordUsage();
        this.audioObjectKey = audioObjectKey;
        this.resultJson = resultJson;
        this.status = ScoringStatus.DONE;
        return true;
    }

    public boolean isPending() {
        return this.status == ScoringStatus.PENDING;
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
}

