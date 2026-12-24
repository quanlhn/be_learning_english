package com.learningenglish.telegram;

import java.time.*;
import com.learningenglish.learning.LearningProblem;
import org.springframework.stereotype.Component;

@Component
public class TelegramTimes {
    /** Used until the learner saves a schedule with their own time zone. */
    static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public Instant next(TelegramDtos.ScheduleRequest request, Instant after) {
        if (!java.util.Set.of(1,3,4,5).contains(request.questionCount()) || request.time().getSecond() != 0
                || request.time().getNano() != 0 || request.daysOfWeek().size() > 7) {
            throw LearningProblem.invalid("schedule", "Use 1 or 3–5 questions and a time with minute precision.");
        }
        ZoneId zone;
        try { zone = ZoneId.of(request.timezone()); }
        catch (DateTimeException invalid) { throw LearningProblem.invalid("timezone", "Use a valid IANA timezone such as Asia/Ho_Chi_Minh."); }
        LocalDate day = after.atZone(zone).toLocalDate();
        for (int i=0; i<=8; i++) {
            LocalDate date = day.plusDays(i);
            if (request.daysOfWeek().contains(date.getDayOfWeek())) {
                // Gaps move forward; overlap uses the earlier offset, only once per local day.
                Instant candidate = ZonedDateTime.ofLocal(date.atTime(request.time()), zone, null).toInstant();
                if (candidate.isAfter(after)) { return candidate; }
            }
        }
        throw LearningProblem.invalid("daysOfWeek", "Choose at least one weekday.");
    }
}
