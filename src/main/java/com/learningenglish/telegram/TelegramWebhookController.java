package com.learningenglish.telegram;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.*;

@RestController
public class TelegramWebhookController {
    private final TelegramService service;
    public TelegramWebhookController(TelegramService service) { this.service=service; }
    @PostMapping("/api/telegram/webhook") @SecurityRequirement(name="telegramWebhook")
    public TelegramDtos.WebhookAck webhook(@Valid @RequestBody TelegramDtos.Update update) {
        service.process(update);return new TelegramDtos.WebhookAck(true);
    }
}
