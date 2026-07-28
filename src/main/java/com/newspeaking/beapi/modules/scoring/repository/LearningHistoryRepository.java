package com.newspeaking.beapi.modules.scoring.repository;

import com.newspeaking.beapi.modules.scoring.domain.LearningHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LearningHistoryRepository extends JpaRepository<LearningHistory, Long> {
}
