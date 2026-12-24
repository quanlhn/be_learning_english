package com.learningenglish.learning;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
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
            String status, Long latestAttemptId, Integer estimatedMinutes, boolean hasTheory,
            String topicTitle, String parentTopicTitle, LessonKind kind) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="VocabularyCategory")
    public record VocabularyCategory(String key, String title, long lessons, long completedLessons) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="VocabularyTopic")
    public record VocabularyTopic(String key, String title, long lessons, long completedLessons, List<VocabularyCategory> categories) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="VocabularyTopicGroup")
    public record VocabularyTopicGroup(String title, List<VocabularyTopic> topics) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="VocabularyLevelCount")
    public record VocabularyLevelCount(EnglishLevel level, long lessons) { }

    /** levels always counts every level of the kind; groups only holds the chosen level, or all when level is null. */
    @io.swagger.v3.oas.annotations.media.Schema(name="VocabularyOutline")
    public record VocabularyOutline(LessonKind kind, EnglishLevel level, List<VocabularyLevelCount> levels, List<VocabularyTopicGroup> groups) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="VocabularyLessons")
    public record VocabularyLessons(List<LessonSummary> items, int page, int size, long totalElements, int totalPages) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTheoryPoint")
    public record TheoryPoint(String title, String body) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTheoryExample")
    public record TheoryExample(String english, String vietnamese) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTheoryPitfall")
    public record TheoryPitfall(String wrong, String right, String reason) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTheoryWord")
    public record TheoryWord(String term, String ipa, String meaning,
            @JsonInclude(JsonInclude.Include.NON_NULL) String partOfSpeech, @JsonInclude(JsonInclude.Include.NON_NULL) String example) {
        public TheoryWord(String term, String ipa, String meaning) { this(term, ipa, meaning, null, null); }
    }

    /** Shown before practice. Every list may be empty; it never contains an answer key. */
    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTheory")
    public record Theory(List<TheoryPoint> points, List<TheoryExample> examples, List<TheoryPitfall> pitfalls,
            List<TheoryWord> words) {
        public Theory {
            points = points == null ? List.of() : List.copyOf(points);
            examples = examples == null ? List.of() : List.copyOf(examples);
            pitfalls = pitfalls == null ? List.of() : List.copyOf(pitfalls);
            words = words == null ? List.of() : List.copyOf(words);
        }
    }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningSourceCredit")
    public record SourceCredit(String title, String credit, String url) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningLessonTheory")
    public record LessonTheory(UUID lessonId, Theory theory, List<SourceCredit> sources) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningNoteRequest")
    public record NoteRequest(@NotNull @Size(max = 5000) String body) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningNote")
    public record Note(UUID lessonId, String body, Instant updatedAt) { }

    /** correctAnswers/gradedAnswers come from the newest finished attempt of each lesson in the topic. */
    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTopicProgress")
    public record TopicProgress(String key, String title, int lessons, int completedLessons, boolean inProgress,
            int gradedAnswers, int correctAnswers) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningTopicOutline")
    public record TopicOutline(StudyArea area, EnglishLevel selectedLevel, List<TopicProgress> topics) { }

    public enum RecommendationKind { CONTINUE, REVIEW, PRACTISE_AGAIN, NEXT }

    /** The counts explain why this was suggested; fields that do not apply to the kind are null. */
    @io.swagger.v3.oas.annotations.media.Schema(name="LearningRecommendation")
    public record Recommendation(RecommendationKind kind, StudyArea area, EnglishLevel level, UUID lessonId,
            String lessonTitle, String topicTitle, Long attemptId, Integer answeredQuestions, Integer totalQuestions,
            Integer gradedAnswers, Integer correctAnswers, Long dueItems, Instant lastPractisedAt) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningRecommendations")
    public record Recommendations(List<Recommendation> items) { }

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

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningLevelOverview")
    public record LevelOverview(StudyArea area, EnglishLevel level, long lessons, long completedLessons) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningOverview")
    public record Overview(List<LevelOverview> levels) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningAttemptSummary")
    public record AttemptSummary(long id, UUID lessonId, String lessonTitle, StudyArea area, EnglishLevel level,
            Instant startedAt, AttemptStatus status, int answeredQuestions, int totalQuestions,
            int gradedQuestions, int correctAnswers) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningAttemptHistory")
    public record AttemptHistory(List<AttemptSummary> items, int page, int size, long totalElements) { }

    @io.swagger.v3.oas.annotations.media.Schema(name="LearningLessonResult")
    public record LessonResult(long attemptId, UUID lessonId, String lessonTitle, int totalQuestions,
            int gradedQuestions, int correctAnswers, List<SubmissionResult> mistakes,
            List<SubmissionResult> activities, List<SubmissionResult> answers) { }
}
