package com.learningenglish.review;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ReviewSchedulePolicyTest {
    private final ReviewSchedulingProperties settings = new ReviewSchedulingProperties(Duration.ofMinutes(15),
            Duration.ofHours(6), Duration.ofDays(1), Duration.ofDays(30));
    private final ReviewSchedulePolicy policy = new ReviewSchedulePolicy(settings);
    private final Instant now = Instant.parse("2030-01-01T00:00:00Z");
    @Test void independentSuccessIsLaterThanHintedOrWrongUnderSameConditions() {
        assertThat(policy.next(now, 0, ReviewOutcome.INDEPENDENT_CORRECT).dueAt()).isAfter(policy.next(now, 0, ReviewOutcome.ASSISTED_CORRECT).dueAt());
        assertThat(policy.next(now, 0, ReviewOutcome.ASSISTED_CORRECT).dueAt()).isAfter(policy.next(now, 0, ReviewOutcome.WRONG).dueAt());
    }
    @Test void successIntervalsGrowButRemainCapped() {
        assertThat(policy.next(now, 1, ReviewOutcome.INDEPENDENT_CORRECT).dueAt()).isEqualTo(now.plus(Duration.ofDays(2)));
        assertThat(policy.next(now, 30, ReviewOutcome.INDEPENDENT_CORRECT).dueAt()).isEqualTo(now.plus(Duration.ofDays(30)));
    }
    @Test void wrongAndHintedAnswersResetTheStreak() {
        assertThat(policy.next(now, 9, ReviewOutcome.WRONG).streak()).isZero();
        assertThat(policy.next(now, 9, ReviewOutcome.ASSISTED_CORRECT).streak()).isZero();
    }
    @Test void rejectsPoliciesThatCouldRewardHintsMoreThanIndependentAnswers() {
        assertThatThrownBy(() -> new ReviewSchedulingProperties(Duration.ZERO, Duration.ofHours(6), Duration.ofDays(1), Duration.ofDays(30)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReviewSchedulingProperties(Duration.ofHours(7), Duration.ofHours(6), Duration.ofDays(1), Duration.ofDays(30)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
