package com.newspeaking.beapi.modules.scoring.repository;

import com.newspeaking.beapi.modules.scoring.domain.IpaScore;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IpaScoreRepository extends JpaRepository<IpaScore, Long> {
}
