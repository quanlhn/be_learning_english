package com.learningenglish.review;

import java.security.Principal;
import java.util.UUID;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/review/items")
@SecurityRequirement(name = "bearerAuth")
public class ReviewInboxController {
    private final ReviewInboxService service;
    public ReviewInboxController(ReviewInboxService service) { this.service = service; }

    @GetMapping
    public ReviewInboxService.Inbox list(Principal principal,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.list(UUID.fromString(principal.getName()), page, size);
    }
}
