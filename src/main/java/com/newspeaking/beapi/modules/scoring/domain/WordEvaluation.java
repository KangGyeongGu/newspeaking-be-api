package com.newspeaking.beapi.modules.scoring.domain;

import com.newspeaking.beapi.common.domain.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "word_evaluation")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WordEvaluation extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "word_evaluation_id")
    private Long id;

    @Column(name = "learning_history_id", nullable = false)
    private Long learningHistoryId;

    @Column(nullable = false)
    private String word;

    @Column
    private Double score;

    @Builder(access = AccessLevel.PRIVATE)
    private WordEvaluation(Long learningHistoryId, String word, Double score) {
        this.learningHistoryId = learningHistoryId;
        this.word = word;
        this.score = score;
    }

    public static WordEvaluation of(Long learningHistoryId, String word, Double score) {
        return WordEvaluation.builder()
                .learningHistoryId(learningHistoryId)
                .word(word)
                .score(score)
                .build();
    }
}
