package com.learningenglish.listening;

import java.security.Principal;
import java.util.UUID;
import com.learningenglish.listening.ListeningDtos.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/listening")
@SecurityRequirement(name="bearerAuth")
public class ListeningController {
    private final ListeningService service;
    public ListeningController(ListeningService service) { this.service=service; }
    @PostMapping("/sets")
    @ResponseStatus(HttpStatus.CREATED)
    public SetDetail create(Principal p,@Valid @RequestBody CreateSet request) { return service.create(owner(p),request); }
    @GetMapping("/sets")
    public SetPage list(Principal p,@RequestParam(defaultValue="0") @Min(0) @Max(1000) int page,
            @RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.list(owner(p),page,size); }
    @GetMapping("/sets/{id}")
    public SetDetail get(Principal p,@PathVariable UUID id) { return service.get(owner(p),id); }
    @DeleteMapping("/sets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal p,@PathVariable UUID id) { service.delete(owner(p),id); }
    @PutMapping("/practice")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void practise(Principal p,@Valid @RequestBody PracticeRequest request) { service.practise(owner(p),request); }
    private static UUID owner(Principal p) { return UUID.fromString(p.getName()); }
}
