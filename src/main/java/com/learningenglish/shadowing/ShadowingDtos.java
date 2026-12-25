package com.learningenglish.shadowing;

import java.time.Instant;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;

public final class ShadowingDtos {
    private ShadowingDtos() { }
    public enum Mode { LISTEN_REPEAT, SHADOWING }
    public record Segment(UUID id, int position, int startMs, int endMs, String text, String focusNote) { }
    public record Exercise(UUID questionVersionId, String text, String locale, String audioUrl,
            String sourceCredit, List<Segment> segments, boolean assessmentEnabled, int maxDurationSeconds,
            int maxBytes, int retentionDays) { }
    /** attemptId, questionPosition and segmentId are null for practice outside a lesson attempt or on a learner-made sentence. */
    public record Take(UUID id, Long attemptId, Integer questionPosition, UUID questionVersionId, UUID segmentId, UUID listeningSentenceId,
            String referenceText, Mode mode, double playbackRate, int durationMs, Instant createdAt,
            Instant expiresAt, boolean available, Assessment assessment) { }
    public record TakePage(List<Take> items, int page, int size, long totalElements, boolean assessmentEnabled) { }
    /** Exactly one of: attemptId+position+segmentId, segmentId, sentenceId. */
    public record TakeSource(Long attemptId, Integer position, UUID segmentId, UUID sentenceId) { }
    public record Progress(Instant lastShadowedAt, Integer dictationCorrect, Integer dictationTotal, Instant dictationAt) { }
    public record LibraryLesson(UUID id, String title, String level, int segments, int practised, int durationMs, Instant lastPractisedAt) { }
    public record Library(List<String> levels, List<LibraryLesson> lessons, LibraryLesson resume) { }
    public record LibrarySegment(UUID id, int position, int startMs, int endMs, String text, String focusNote, Progress progress) { }
    public record LibraryPart(UUID questionVersionId, String locale, String audioUrl, String sourceCredit, List<LibrarySegment> segments) { }
    public record LibraryDetail(UUID id, String title, String objective, String level, List<LibraryPart> parts) { }
    public enum ConsentPurpose { ASSESSMENT }
    public record ConsentRequest(@Schema(example="1") @Min(1) int noticeVersion) { }
    /** provider and region are null when automatic assessment is off. */
    public record Capabilities(boolean assessmentEnabled, String provider, String region, int noticeVersion, boolean consented,
            int maxDurationSeconds, int maxBytes, int retentionDays, int maxStoredMb) { }
    public record Phoneme(String phoneme, Double accuracy) { }
    public record Word(String word, Double accuracy, String errorType, long offsetMs, long durationMs, List<Phoneme> phonemes) { }
    public record Scores(Double overall, Double accuracy, Double fluency, Double completeness, Double prosody,
            String recognizedText, List<Word> words) { }
    public record Assessment(UUID id, UUID takeId, String status, String errorCode, Scores scores, Instant updatedAt) { }
}
