package com.newspeaking.beapi.modules.scoring.web.request;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = NotEmptyFileValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NotEmptyFile {

    String message() default "파일이 필요합니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
