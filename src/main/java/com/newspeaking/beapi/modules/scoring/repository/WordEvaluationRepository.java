package com.newspeaking.beapi.modules.scoring.repository;

import com.newspeaking.beapi.modules.scoring.domain.WordEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WordEvaluationRepository extends JpaRepository<WordEvaluation, Long> {
}
