package com.learningenglish.shadowing;

import com.learningenglish.shadowing.ShadowingDtos.Scores;

public interface PronunciationAssessmentGateway {
    Scores assess(byte[] wav,String referenceText,String locale);
    class Failure extends RuntimeException {
        public final String code;
        public final boolean retryable;
        public Failure(String code,boolean retryable) { super(code);this.code=code;this.retryable=retryable; }
    }
}
