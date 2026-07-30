package com.newspeaking.beapi.modules.scoring.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public record SubmitScoreRequest(
        @NotBlank String newsCategory,
        @NotBlank String keyword,
        @NotEmpty List<@NotBlank String> words,
        @NotEmptyFile MultipartFile speechAnswer
) {
}
