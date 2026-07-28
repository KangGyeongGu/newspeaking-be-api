package com.newspeaking.beapi.modules.scoring.exception;

import com.newspeaking.beapi.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ScoringErrorCode implements ErrorCode {
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI 채점 서버를 일시적으로 사용할 수 없습니다. 잠시 후 다시 시도해주세요."),

    RESULT_NOT_FOUND(HttpStatus.NOT_FOUND, "채점 결과를 찾을 수 없습니다."),

    QUEUE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "채점 요청을 접수할 수 없습니다. 잠시 후 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String defaultMessage;


    @Override
    public String getCode() {
        return this.name();
    }
}
