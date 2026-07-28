package com.newspeaking.beapi.modules.auth.domain;

public enum Role {
    USER,
    ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}
