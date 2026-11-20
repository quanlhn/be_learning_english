package com.learningenglish.learning;

import org.springframework.http.HttpStatus;

public class LearningProblem extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String field;

    public LearningProblem(HttpStatus status, String code, String message, String field) {
        super(message);
        this.status = status;
        this.code = code;
        this.field = field;
    }

    public static LearningProblem conflict(String code, String message) {
        return new LearningProblem(HttpStatus.CONFLICT, code, message, null);
    }

    public static LearningProblem invalid(String field, String message) {
        return new LearningProblem(HttpStatus.BAD_REQUEST, "INVALID_ANSWER", message, field);
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
    public String getField() { return field; }
}
