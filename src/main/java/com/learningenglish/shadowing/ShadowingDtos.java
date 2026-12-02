package com.learningenglish.shadowing;

import java.time.Instant;
import java.util.*;

public final class ShadowingDtos {
    private ShadowingDtos() { }
    public enum Mode { LISTEN_REPEAT, SHADOWING }
    public record Segment(UUID id, int position, int startMs, int endMs, String text, String focusNote) { }
    public record Exercise(UUID questionVersionId, String text, String locale, String audioUrl,
            String sourceCredit, List<Segment> segments, boolean assessmentEnabled, int maxDurationSeconds,
            int maxBytes, int retentionDays) { }
    public record Take(UUID id, long attemptId, int questionPosition, UUID questionVersionId, UUID segmentId,
            String referenceText, Mode mode, double playbackRate, int durationMs, Instant createdAt,
            Instant expiresAt, boolean available, Assessment assessment) { }
    public record TakePage(List<Take> items, int page, int size, long totalElements, boolean assessmentEnabled) { }
    public record Phoneme(String phoneme, Double accuracy) { }
    public record Word(String word, Double accuracy, String errorType, long offsetMs, long durationMs, List<Phoneme> phonemes) { }
    public record Scores(Double overall, Double accuracy, Double fluency, Double completeness, Double prosody,
            String recognizedText, List<Word> words) { }
    public record Assessment(UUID id, UUID takeId, String status, String errorCode, Scores scores, Instant updatedAt) { }
}
