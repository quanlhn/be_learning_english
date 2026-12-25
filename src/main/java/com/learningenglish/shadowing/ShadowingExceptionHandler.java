package com.learningenglish.shadowing;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice(basePackages={"com.learningenglish.shadowing","com.learningenglish.authoring","com.learningenglish.listening"})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ShadowingExceptionHandler {
    @ExceptionHandler(ShadowingProblem.class)
    ProblemDetail handle(ShadowingProblem failure) {
        var problem=ProblemDetail.forStatusAndDetail(failure.status(),failure.getMessage());
        problem.setProperty("code",failure.code()); return problem;
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge() {
        var problem=ProblemDetail.forStatusAndDetail(org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE,"Recording exceeds the upload limit.");
        problem.setProperty("code","AUDIO_TOO_LARGE"); return problem;
    }
}
