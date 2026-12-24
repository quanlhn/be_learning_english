package com.learningenglish.telegram;

import java.net.URI;
import java.security.Principal;
import java.util.UUID;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/telegram") @SecurityRequirement(name="bearerAuth")
public class TelegramController {
    private final TelegramService service;
    public TelegramController(TelegramService service) { this.service=service; }
    @GetMapping("/settings")
    public TelegramDtos.Settings settings(Principal p) { return service.settings(owner(p)); }
    @PostMapping("/link-token")
    public ResponseEntity<TelegramDtos.LinkChallenge> link(Principal p) {
        return ResponseEntity.created(URI.create("/api/telegram/settings")).body(service.challenge(owner(p)));
    }
    @DeleteMapping("/link")
    public ResponseEntity<Void> disconnect(Principal p) { service.disconnect(owner(p));return ResponseEntity.noContent().build(); }
    @PutMapping("/schedule")
    public TelegramDtos.Settings schedule(Principal p,@Valid @RequestBody TelegramDtos.ScheduleRequest request) { return service.saveSchedule(owner(p),request); }
    @PostMapping("/schedule/pause")
    public TelegramDtos.Settings pause(Principal p) { return service.pause(owner(p)); }
    @GetMapping("/deliveries")
    public TelegramDtos.History history(Principal p,@RequestParam(defaultValue="0") @Min(0) @Max(100000) int page,
            @RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.history(owner(p),page,size); }
    @GetMapping("/deliveries/{id}")
    public TelegramDtos.DeliveryView delivery(Principal p,@PathVariable UUID id) { return service.delivery(owner(p),id); }
    @GetMapping("/statistics")
    public TelegramDtos.Statistics statistics(Principal p) { return service.statistics(owner(p)); }
    private UUID owner(Principal p) { return UUID.fromString(p.getName()); }
}
