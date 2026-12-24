package com.learningenglish.dictionary;

import java.util.UUID;
import com.learningenglish.dictionary.DictionaryDtos.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dictionary")
@SecurityRequirement(name = "bearerAuth")
public class DictionaryController {
    private final DictionaryService service;
    public DictionaryController(DictionaryService service) { this.service = service; }

    @GetMapping("/search")
    public Search lookUp(@RequestParam @NotBlank @Size(max = 100) String q, @RequestParam(defaultValue = "ALL") Kind kind,
            @RequestParam(defaultValue = "20") @Min(1) @Max(20) int limit) {
        return service.search(q, kind, limit);
    }
    @GetMapping("/entries/{id}")
    public Entry entry(@PathVariable UUID id) { return service.entry(id); }
}
