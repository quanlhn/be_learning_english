package com.learningenglish.learning;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class LearningDtos {
    private LearningDtos() { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningStartRequest")
    public record StartRequest(@NotNull UUID requestId) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningSubmitRequest")
    public record SubmitRequest(@NotNull UUID requestId, @NotNull @Valid Answer answer) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningAnswer")
    public record Answer(@Size(max = 80) String optionId, @Size(max = 2000) String text,
            @Size(max = 50) List<@NotBlank @Size(max = 80) String> tileIds,
            @Size(max = 80) String segmentId, @Size(max = 80) String evidenceId, ActivityStatus activityStatus) {
        public Answer { tileIds = tileIds == null ? List.of() : List.copyOf(tileIds); }
    }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTopic")
    public record Topic(String key, String title) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningLessonSummary")
    public record LessonSummary(UUID id, String title, String objective, String example,
            String topicKey, StudyArea area, EnglishLevel level, int questionCount,
            String status, Long latestAttemptId) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningCatalog")
    public record Catalog(StudyArea area, EnglishLevel selectedLevel, List<Topic> topics,
            List<LessonSummary> items, int page, int size, long totalElements, int totalPages) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningProgress")
    public record Progress(AttemptStatus status, int answeredQuestions, int totalQuestions, Integer currentPosition) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningFeedback")
    public record Feedback(List<String> correctOptionIds, List<String> acceptedText,
            List<List<String>> acceptedOrders, List<String> correctEvidenceIds, String errorSegmentId,
            String explanation, String example, String transcript) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningSubmissionResult")
    public record SubmissionResult(UUID requestId, long attemptId, int position, UUID questionVersionId,
            Answer answer, Instant submittedAt, boolean graded, Boolean correct, Boolean answerCorrect,
            Boolean evidenceCorrect, Boolean segmentCorrect, Feedback feedback, boolean reviewQueued, Progress progress) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningQuestionView")
    public record QuestionView(int position, UUID questionVersionId, QuestionType type,
            QuestionDefinition.Prompt prompt, SubmissionResult submission) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningAttemptView")
    public record AttemptView(long id, UUID lessonId, String lessonTitle, StudyArea area, EnglishLevel level,
            Instant startedAt, Progress progress, QuestionView currentQuestion, List<SubmissionResult> answers) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningLessonResult")
    public record LessonResult(long attemptId, UUID lessonId, String lessonTitle, int totalQuestions,
            int gradedQuestions, int correctAnswers, List<SubmissionResult> mistakes,
            List<SubmissionResult> activities, List<SubmissionResult> answers) { }
}
