package com.newspeaking.beapi.modules.auth.repository;

import com.newspeaking.beapi.modules.auth.domain.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {
}
