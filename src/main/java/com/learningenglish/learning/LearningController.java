package com.learningenglish.learning;

import java.security.Principal;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/learning")
@SecurityRequirement(name = "bearerAuth")
public class LearningController {
    private final LearningService service;
    private final LearningGuideService guide;
    private final LessonNoteService notes;
    public LearningController(LearningService service, LearningGuideService guide, LessonNoteService notes) {
        this.service = service; this.guide = guide; this.notes = notes;
    }

    @GetMapping("/lessons")
    public Catalog catalog(Principal principal, @RequestParam StudyArea area,
            @RequestParam(required = false) EnglishLevel level,
            @RequestParam(required = false) @Pattern(regexp = "[a-z0-9-]{1,80}") String topic,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.catalog(owner(principal), area, level, topic, page, size);
    }
    @GetMapping("/overview")
    public Overview overview(Principal principal) { return service.overview(owner(principal)); }
    @GetMapping("/attempts")
    public AttemptHistory history(Principal principal, @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.history(owner(principal), page, size);
    }
    @GetMapping("/topics")
    public TopicOutline topics(Principal principal, @RequestParam StudyArea area,
            @RequestParam(required = false) EnglishLevel level) {
        return guide.topics(owner(principal), area, level);
    }
    @GetMapping("/vocabulary/topics")
    public VocabularyOutline vocabularyTopics(Principal principal, @RequestParam(defaultValue = "WORD") LessonKind kind,
            @RequestParam(required = false) EnglishLevel level) {
        return service.vocabularyOutline(owner(principal), kind, level);
    }
    @GetMapping("/vocabulary/lessons")
    public VocabularyLessons vocabularyLessons(Principal principal, @RequestParam(defaultValue = "WORD") LessonKind kind,
            @RequestParam(required = false) EnglishLevel level,
            @RequestParam(required = false) @Pattern(regexp = "[a-z0-9-]{1,80}") String topic,
            @RequestParam(required = false) @Pattern(regexp = "[a-z0-9-]{1,80}") String category,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.vocabularyLessons(owner(principal), kind, level, topic, category, q, page, size);
    }
    @GetMapping("/recommendations")
    public Recommendations recommendations(Principal principal) { return guide.recommendations(owner(principal)); }
    @GetMapping("/lessons/{lessonId}/theory")
    public LessonTheory theory(@PathVariable UUID lessonId) { return guide.theory(lessonId); }
    @GetMapping("/lessons/{lessonId}/note")
    public Note note(Principal principal, @PathVariable UUID lessonId) { return notes.get(owner(principal), lessonId); }
    @PutMapping("/lessons/{lessonId}/note")
    public Note saveNote(Principal principal, @PathVariable UUID lessonId, @Valid @RequestBody NoteRequest request) {
        return notes.save(owner(principal), lessonId, request.body());
    }
    @GetMapping("/lessons/{lessonId}")
    public LessonSummary lesson(Principal principal, @PathVariable UUID lessonId) {
        return service.lesson(owner(principal), lessonId);
    }
    @PostMapping("/lessons/{lessonId}/attempts")
    public AttemptView start(Principal principal, @PathVariable UUID lessonId, @Valid @RequestBody StartRequest request) {
        return service.start(owner(principal), lessonId, request.requestId());
    }
    @GetMapping("/lessons/{lessonId}/continue")
    public AttemptView resume(Principal principal, @PathVariable UUID lessonId) {
        return service.resume(owner(principal), lessonId);
    }
    @GetMapping("/attempts/{attemptId}")
    public AttemptView attempt(Principal principal, @PathVariable @Min(1) long attemptId) {
        return service.attempt(owner(principal), attemptId);
    }
    @GetMapping("/continue")
    public AttemptView continueLatest(Principal principal) {
        return service.continueLatest(owner(principal));
    }
    @GetMapping("/attempts/{attemptId}/questions/{position}")
    public QuestionView question(Principal principal, @PathVariable @Min(1) long attemptId,
            @PathVariable @Min(1) int position) {
        return service.question(owner(principal), attemptId, position);
    }
    @PostMapping("/attempts/{attemptId}/questions/{position}/submissions")
    public SubmissionResult submit(Principal principal, @PathVariable @Min(1) long attemptId,
            @PathVariable @Min(1) int position, @Valid @RequestBody SubmitRequest request) {
        return service.submit(owner(principal), attemptId, position, request);
    }
    @GetMapping("/attempts/{attemptId}/result")
    public LessonResult result(Principal principal, @PathVariable @Min(1) long attemptId) {
        return service.result(owner(principal), attemptId);
    }
    private UUID owner(Principal principal) { return UUID.fromString(principal.getName()); }
}
