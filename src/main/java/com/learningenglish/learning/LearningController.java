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
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/learning")
@SecurityRequirement(name = "bearerAuth")
public class LearningController {
    private final LearningService service;
    public LearningController(LearningService service) { this.service = service; }

    @GetMapping("/lessons")
    public Catalog catalog(Principal principal, @RequestParam StudyArea area,
            @RequestParam(required = false) EnglishLevel level,
            @RequestParam(required = false) @Pattern(regexp = "[a-z0-9-]{1,80}") String topic,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.catalog(owner(principal), area, level, topic, page, size);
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
