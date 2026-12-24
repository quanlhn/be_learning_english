package com.learningenglish.telegram;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.*;

@RestController
public class TelegramWebhookController {
    private final TelegramUpdateService updates;
    public TelegramWebhookController(TelegramUpdateService updates) { this.updates=updates; }
    @PostMapping("/api/telegram/webhook") @SecurityRequirement(name="telegramWebhook")
    public TelegramDtos.WebhookAck webhook(@Valid @RequestBody TelegramDtos.Update update) {
        return updates.process(update);
    }
}
