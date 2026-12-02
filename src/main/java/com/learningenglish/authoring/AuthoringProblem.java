package com.learningenglish.authoring;

import com.learningenglish.learning.LearningProblem;
import org.springframework.http.HttpStatus;

public final class AuthoringProblem {
    private AuthoringProblem() { }
    public static LearningProblem invalid(String message) { return new LearningProblem(HttpStatus.BAD_REQUEST,"INVALID_CONTENT",message,"content"); }
    public static LearningProblem conflict() { return LearningProblem.conflict("DRAFT_CHANGED","The draft changed or is no longer editable. Reload before continuing."); }
    public static void require(boolean condition,String message) { if(!condition) { throw invalid(message); } }
}
