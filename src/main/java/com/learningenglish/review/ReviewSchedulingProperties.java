package com.learningenglish.review;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.review")
public record ReviewSchedulingProperties(@DefaultValue("15m") Duration wrongDelay,
        @DefaultValue("6h") Duration assistedDelay, @DefaultValue("1d") Duration initialCorrectDelay,
        @DefaultValue("30d") Duration maxCorrectDelay) {
    public ReviewSchedulingProperties {
        if (wrongDelay == null || assistedDelay == null || initialCorrectDelay == null || maxCorrectDelay == null
                || wrongDelay.isNegative() || wrongDelay.isZero() || wrongDelay.compareTo(assistedDelay) >= 0
                || assistedDelay.compareTo(initialCorrectDelay) >= 0 || initialCorrectDelay.compareTo(maxCorrectDelay) > 0
                || maxCorrectDelay.compareTo(Duration.ofDays(365)) > 0) {
            throw new IllegalArgumentException("Review delays must satisfy 0 < wrong < assisted < initialCorrect <= max <= 365 days.");
        }
    }
}
