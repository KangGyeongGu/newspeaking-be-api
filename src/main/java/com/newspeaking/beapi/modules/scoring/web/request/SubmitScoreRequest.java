package com.newspeaking.beapi.modules.scoring.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SubmitScoreRequest(
        @NotBlank @Size(max = 5000)
        String responseText,

        @Size(max = 100)
        String newsCategory,

        @Size(max = 50)
        String level,

        @Size(max = 255)
        String keyword,

        @Size(max = 100)
        List<@Size(max = 100) String> words
) {
}
