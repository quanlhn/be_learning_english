package com.learningenglish.review;

import java.time.Instant;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@EnableConfigurationProperties(ReviewSchedulingProperties.class)
public class ReviewSchedule {
    private final ReviewSchedulingProperties properties;
    public ReviewSchedule(ReviewSchedulingProperties properties) { this.properties = properties; }
    public Next next(Instant at, int streak, ReviewOutcome outcome) {
        if (outcome == ReviewOutcome.WRONG) { return new Next(at.plus(properties.wrongDelay()), 0); }
        if (outcome == ReviewOutcome.ASSISTED_CORRECT) { return new Next(at.plus(properties.assistedDelay()), 0); }
        Duration delay = properties.initialCorrectDelay().multipliedBy(1L << Math.min(streak, 30));
        if (delay.compareTo(properties.maxCorrectDelay()) > 0) { delay = properties.maxCorrectDelay(); }
        return new Next(at.plus(delay), Math.min(streak + 1, 31));
    }
    public record Next(Instant dueAt, int streak) { }
}
