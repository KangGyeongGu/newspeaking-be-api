package com.newspeaking.beapi.modules.auth.web.response;

import com.newspeaking.beapi.modules.auth.domain.Member;

public record MemberResponse(
        Long id,
        String email,
        String username,
        String role
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getEmail(),
                member.getUsername(),
                member.getRole().name()
        );
    }
}
