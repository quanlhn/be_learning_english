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
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewStartRequest")
    public record StartRequest(@NotNull UUID requestId, @Min(1) @Max(50) Integer limit, StudyArea area, EnglishLevel level) {
        public StartRequest { limit = limit == null ? 20 : limit; }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewSubmitRequest")
    public record SubmitRequest(@NotNull UUID requestId, @NotNull @Valid Answer answer) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewQuestion")
    public record Question(int position, UUID reviewItemId, UUID questionVersionId, UUID lessonId, QuestionType type,
            Prompt prompt, boolean hintAvailable, boolean hintUsed, String hint) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewResult")
    public record Result(UUID requestId, long sessionId, int position, UUID reviewItemId, UUID questionVersionId,
            UUID lessonId, Answer answer, Instant submittedAt, boolean correct, boolean hintUsed, ReviewOutcome outcome,
            Feedback feedback, Instant nextDueAt, int answeredCount, String sessionStatus) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewSession")
    public record Session(long id, Instant startedAt, int totalCount, int answeredCount, String status,
            Question currentQuestion, List<Result> answers) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewSummary")
    public record Summary(long sessionId, int reviewedItems, long independentCorrect, long assistedCorrect, long wrong,
            List<Result> answers, List<AnsweredPrompt> prompts) { }
    /** Prompt is null when the question version is no longer visible to learners. */
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewAnsweredPrompt")
    public record AnsweredPrompt(int position, Prompt prompt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="ReviewHint")
    public record Hint(int position, String hint, boolean hintUsed) { }
}
