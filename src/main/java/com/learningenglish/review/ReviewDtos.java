package com.learningenglish.review;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.LearningDtos.Feedback;
import com.learningenglish.learning.QuestionDefinition.Prompt;
import com.learningenglish.learning.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class ReviewDtos {
    private ReviewDtos() { }
    public record StartRequest(@NotNull UUID requestId, @Min(1) @Max(50) Integer limit, StudyArea area, EnglishLevel level) {
        public StartRequest { limit = limit == null ? 20 : limit; }
    }
    public record SubmitRequest(@NotNull UUID requestId, @NotNull @Valid Answer answer) { }
    public record Question(int position, UUID reviewItemId, UUID questionVersionId, UUID lessonId, QuestionType type,
            Prompt prompt, boolean hintAvailable, boolean hintUsed, String hint) { }
    public record Result(UUID requestId, long sessionId, int position, UUID reviewItemId, UUID questionVersionId,
            UUID lessonId, Answer answer, Instant submittedAt, boolean correct, boolean hintUsed, ReviewOutcome outcome,
            Feedback feedback, Instant nextDueAt, int answeredCount, String sessionStatus) { }
    public record Session(long id, Instant startedAt, int totalCount, int answeredCount, String status,
            Question currentQuestion, List<Result> answers) { }
    public record Summary(long sessionId, int reviewedItems, long independentCorrect, long assistedCorrect, long wrong,
            List<Result> answers) { }
    public record Hint(int position, String hint, boolean hintUsed) { }
}
