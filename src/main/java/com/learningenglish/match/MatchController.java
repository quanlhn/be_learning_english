package com.learningenglish.match;

import java.security.Principal;
import java.util.UUID;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/rooms")
@SecurityRequirement(name = "bearerAuth")
public class MatchController {
    private final MatchService service;
    public MatchController(MatchService service) { this.service = service; }
    @PostMapping
    public MatchDtos.Room create(Principal principal, @Valid @RequestBody MatchDtos.CreateRequest request) { return service.create(owner(principal), request); }
    @PostMapping("/join")
    public MatchDtos.Room join(Principal principal, @Valid @RequestBody MatchDtos.JoinRequest request) { return service.join(owner(principal), request); }
    @GetMapping("/{id}")
    public MatchDtos.Room get(Principal principal, @PathVariable UUID id) { return service.get(owner(principal), id); }
    @PutMapping("/{id}/configuration")
    public MatchDtos.Room config(Principal principal, @PathVariable UUID id, @Valid @RequestBody MatchDtos.Config config) { return service.configure(owner(principal), id, config); }
    @PutMapping("/{id}/ready")
    public MatchDtos.Room ready(Principal principal, @PathVariable UUID id, @Valid @RequestBody MatchDtos.ReadyRequest ready) { return service.ready(owner(principal), id, ready.ready()); }
    @PostMapping("/{id}/leave") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void leave(Principal principal, @PathVariable UUID id) { service.leave(owner(principal), id); }
    @PostMapping("/{id}/start")
    public MatchDtos.Room start(Principal principal, @PathVariable UUID id) { return service.start(owner(principal), id); }
    @PostMapping("/{id}/questions/{position}/answers")
    public MatchDtos.Receipt answer(Principal principal, @PathVariable UUID id, @PathVariable @Min(1) int position,
            @Valid @RequestBody MatchDtos.SubmitRequest request) { return service.submit(owner(principal), id, position, request); }
    @GetMapping("/{id}/leaderboard")
    public MatchDtos.Leaderboard leaderboard(Principal principal, @PathVariable UUID id) { return service.leaderboard(owner(principal), id); }
    @GetMapping("/{id}/me/mistakes")
    public MatchDtos.MyResult mistakes(Principal principal, @PathVariable UUID id) { return service.mistakes(owner(principal), id); }
    private UUID owner(Principal principal) { return UUID.fromString(principal.getName()); }
}
