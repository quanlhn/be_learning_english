package com.learningenglish.learning;

import java.util.List;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = {"com.learningenglish.learning", "com.learningenglish.review", "com.learningenglish.match", "com.learningenglish.telegram", "com.learningenglish.shadowing", "com.learningenglish.authoring"})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LearningExceptionHandler {

    @ExceptionHandler(LearningProblem.class)
    ProblemDetail handle(LearningProblem exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.getStatus(), exception.getMessage());
        problem.setTitle(exception.getStatus().getReasonPhrase());
        problem.setProperty("code", exception.getCode());
        if (exception.getField() != null) {
            problem.setProperty("errors", List.of(new FieldError(exception.getField(), exception.getMessage())));
        }
        return problem;
    }

    public record FieldError(String field, String message) { }
}
