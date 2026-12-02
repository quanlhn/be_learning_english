package com.learningenglish.shadowing;

import org.springframework.http.HttpStatus;

public class ShadowingProblem extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    public ShadowingProblem(HttpStatus status, String code, String detail) { super(detail); this.status=status; this.code=code; }
    public HttpStatus status() { return status; }
    public String code() { return code; }
    public static ShadowingProblem invalid(String detail) { return new ShadowingProblem(HttpStatus.BAD_REQUEST,"INVALID_AUDIO",detail); }
    public static ShadowingProblem missing() { return new ShadowingProblem(HttpStatus.NOT_FOUND,"SHADOWING_NOT_FOUND","Shadowing resource was not found."); }
    public static ShadowingProblem conflict(String code, String detail) { return new ShadowingProblem(HttpStatus.CONFLICT,code,detail); }
}
