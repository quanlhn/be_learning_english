package com.learningenglish.review;

import java.security.Principal;
import java.util.UUID;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/review")
@SecurityRequirement(name = "bearerAuth")
public class ReviewController {
    private final ReviewSessionService service;
    private final ReviewInboxService inbox;
    public ReviewController(ReviewSessionService service, ReviewInboxService inbox) { this.service = service; this.inbox = inbox; }
    @GetMapping("/summary")
    public ReviewInboxService.DueSummary summary(Principal principal) { return inbox.summary(owner(principal)); }
    @GetMapping("/items/{id}/history")
    public ReviewInboxService.HistoryPage history(Principal principal, @PathVariable UUID id,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) { return inbox.history(owner(principal), id, page, size); }
    @PostMapping("/sessions")
    public ReviewDtos.Session start(Principal principal, @Valid @RequestBody ReviewDtos.StartRequest request) { return service.start(owner(principal), request); }
    @GetMapping("/sessions/continue")
    public ReviewDtos.Session resume(Principal principal) { return service.resume(owner(principal)); }
    @GetMapping("/sessions/{id}")
    public ReviewDtos.Session get(Principal principal, @PathVariable @Min(1) long id) { return service.get(owner(principal), id); }
    @PostMapping("/sessions/{id}/questions/{position}/hint")
    public ReviewDtos.Hint hint(Principal principal, @PathVariable @Min(1) long id, @PathVariable @Min(1) int position) { return service.hint(owner(principal), id, position); }
    @PostMapping("/sessions/{id}/questions/{position}/responses")
    public ReviewDtos.Result submit(Principal principal, @PathVariable @Min(1) long id, @PathVariable @Min(1) int position,
            @Valid @RequestBody ReviewDtos.SubmitRequest request) { return service.submit(owner(principal), id, position, request); }
    @GetMapping("/sessions/{id}/result")
    public ReviewDtos.Summary result(Principal principal, @PathVariable @Min(1) long id) { return service.result(owner(principal), id); }
    private UUID owner(Principal principal) { return UUID.fromString(principal.getName()); }
}
