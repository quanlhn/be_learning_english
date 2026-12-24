package com.learningenglish.authoring;

import java.time.Instant;
import java.util.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class AuthoringDtos {
    private AuthoringDtos() { }
    public enum Status { DRAFT, PENDING_REVIEW, APPROVED, REJECTED }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminTemplate")
    public record Template(String key,StudyArea area,QuestionType type,String title,String instruction,String help) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminSegment")
    public record Segment(@Min(0) int startMs,@Min(1) int endMs,@Size(max=1000) String text,@Size(max=400) String focusNote) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminQuestionInput")
    public record QuestionInput(@NotNull StudyArea area,@NotNull EnglishLevel level,@NotBlank @Size(max=80) String templateKey,
            @NotBlank @Size(max=160) String title,@NotBlank @Size(max=120) String knowledgeKey,
            @NotBlank @Size(max=200) String knowledgeTitle,@NotNull @Valid QuestionDefinition definition,
            UUID mediaId,@Size(max=12) String locale,@Size(max=50) List<@Valid Segment> segments,UUID vocabularySenseId) {
        public QuestionInput { segments=segments==null?List.of():List.copyOf(segments); }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminSaveQuestion")
    public record SaveQuestion(@Min(0) int version,@NotNull @Valid QuestionInput content) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminReview")
    public record Review(@Min(0) int version,@Size(max=2000) String note) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminCopy")
    public record Copy(boolean revision) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminPreviewRequest")
    public record PreviewRequest(@NotNull @Valid QuestionInput content,@Valid LearningDtos.Answer answer) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminPreview")
    public record Preview(QuestionDefinition definition,QuestionGrader.Grade grade) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminDraft")
    public record Draft(UUID id,String questionKey,Status status,int version,QuestionInput content,UUID createdBy,UUID updatedBy,
            Instant createdAt,Instant updatedAt,String reviewNote,UUID reviewedBy,Instant reviewedAt,UUID publishedVersionId) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminEvent")
    public record Event(UUID id,UUID actorId,String action,int version,String note,Instant createdAt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminDraftPage")
    public record DraftPage(List<Draft> items,int page,int size,long totalElements) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminMedia")
    public record Media(UUID id,String title,String sourceCredit,int durationMs,int sizeBytes) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminLessonInput")
    public record LessonInput(@NotBlank @Size(max=160) String title,@NotBlank @Size(max=2000) String objective,
            @NotNull StudyArea area,@NotNull EnglishLevel level,@NotBlank @Pattern(regexp="[a-z0-9-]{1,80}") String topicKey,
            @NotBlank @Size(max=160) String topicTitle,@NotEmpty @Size(max=50) List<@NotNull UUID> questionIds) {
        public LessonInput { questionIds=questionIds==null?List.of():List.copyOf(questionIds); }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminSaveLesson")
    public record SaveLesson(@Min(0) int version,@NotNull @Valid LessonInput content) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminLesson")
    public record Lesson(UUID id,int version,String status,LessonInput content,UUID publishedLessonId,Instant updatedAt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminBulkRequest")
    public record BulkRequest(@NotEmpty @Size(max=100) List<@NotNull UUID> ids) { }
    /** code is null on success; otherwise a stable reason the client can explain. */
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminBulkItem")
    public record BulkItem(UUID id,String title,boolean success,String code) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminBulkResult")
    public record BulkResult(int succeeded,int failed,List<BulkItem> items) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminUsedSource")
    public record UsedSource(String kind,String key,String title,String credit,String url,UUID lessonId,String lessonTitle,
            StudyArea area,EnglishLevel level,Instant usedAt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminUsedSourcePage")
    public record SourcePage(List<UsedSource> items,int page,int size,long totalElements) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="AdminLessonPage")
    public record LessonPage(List<Lesson> items,int page,int size,long totalElements) { }
}
