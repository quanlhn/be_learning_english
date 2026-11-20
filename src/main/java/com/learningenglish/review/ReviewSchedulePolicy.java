package com.learningenglish.review;

import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class ReviewSchedulePolicy {
    private final ReviewSchedulingProperties settings;
    public ReviewSchedulePolicy(ReviewSchedulingProperties settings) { this.settings = settings; }
    public Next next(Instant at, int streak, ReviewOutcome outcome) {
        if (outcome == ReviewOutcome.WRONG) { return new Next(at.plus(settings.wrongDelay()), 0); }
        if (outcome == ReviewOutcome.ASSISTED_CORRECT) { return new Next(at.plus(settings.assistedDelay()), 0); }
        Duration interval = settings.initialCorrectDelay().multipliedBy(1L << Math.min(streak, 30));
        if (interval.compareTo(settings.maxCorrectDelay()) > 0) { interval = settings.maxCorrectDelay(); }
        return new Next(at.plus(interval), Math.min(streak + 1, 31));
    }
    public record Next(Instant dueAt, int streak) { }
}
