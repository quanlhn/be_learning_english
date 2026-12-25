package com.learningenglish.listening;

import java.time.Instant;
import java.util.*;
import com.learningenglish.shadowing.ShadowingDtos.Progress;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

public final class ListeningDtos {
    private ListeningDtos() { }
    public record CreateSet(@NotNull UUID requestId, @NotBlank @Size(max=120) @Schema(example="A day off") String title,
            @NotNull @Pattern(regexp="en-US|en-GB") @Schema(example="en-US") String locale,
            @Size(max=160) @Schema(example="Microsoft Zira") String voiceName, @Schema(example="1") double playbackRate,
            @NotEmpty @Size(max=ListeningService.MAX_SENTENCES) List<@NotBlank @Size(max=ListeningService.MAX_SENTENCE) String> sentences) { }
    public record SetSummary(UUID id, String title, String locale, String voiceName, double playbackRate, Instant createdAt,
            int sentences, int practised, Instant lastPractisedAt) { }
    public record SetPage(List<SetSummary> items, int page, int size, long totalElements, int maxSets) { }
    public record Sentence(UUID id, int position, String text, Progress progress) { }
    public record SetDetail(UUID id, String title, String locale, String voiceName, double playbackRate, Instant createdAt, List<Sentence> sentences) { }
    /** Exactly one of segmentId and sentenceId. Without dictation counts it records speaking along. */
    public record PracticeRequest(@Schema(nullable=true) UUID segmentId, @Schema(nullable=true) UUID sentenceId,
            @Min(0) @Max(400) Integer dictationCorrect, @Min(1) @Max(400) Integer dictationTotal) { }
}
