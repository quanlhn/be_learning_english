package com.learningenglish.telegram;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.telegram")
public record TelegramProperties(@DefaultValue("false") boolean enabled, @DefaultValue("") String botToken,
        @DefaultValue("") String botUsername, @DefaultValue("") String webhookSecret,
        @DefaultValue("10m") Duration linkTtl) {
    public TelegramProperties {
        if (linkTtl == null || linkTtl.isZero() || linkTtl.isNegative() || linkTtl.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException("Telegram link TTL must be positive and at most one hour.");
        }
        if (enabled && (botToken == null || !botToken.matches("[0-9]+:[A-Za-z0-9_-]{20,}" )
                || botUsername == null || !botUsername.matches("[A-Za-z0-9_]{5,32}")
                || webhookSecret == null || !webhookSecret.matches("[A-Za-z0-9_-]{32,256}"))) {
            throw new IllegalArgumentException("Enabled Telegram requires a bot token, bot username and 32–256 character webhook secret.");
        }
    }
    @Override public String toString() { return "TelegramProperties[enabled=" + enabled + ", credentials=REDACTED]"; }
}
