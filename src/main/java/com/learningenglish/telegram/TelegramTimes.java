package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import com.learningenglish.learning.LearningProblem;
import org.springframework.stereotype.Component;

@Component
public class TelegramTimes {
    /** Used until the learner saves a schedule with their own time zone. */
    static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int MAX_QUESTIONS = 10, MAX_TIMES = 6;

    /** First run after the given moment, over all chosen weekdays and times. */
    public Instant next(TelegramDtos.ScheduleRequest request, Instant after) {
        ZoneId zone = check(request);
        LocalDate day = after.atZone(zone).toLocalDate();
        for (int i=0; i<=8; i++) {
            LocalDate date = day.plusDays(i);
            if (request.daysOfWeek().contains(date.getDayOfWeek())) {
                // Gaps move forward; overlap uses the earlier offset, only once per local day.
                // A moved time can pass a later one, so compare moments instead of taking the first time.
                var first = request.times().stream().map(time -> ZonedDateTime.ofLocal(date.atTime(time), zone, null).toInstant())
                        .filter(candidate -> candidate.isAfter(after)).min(Comparator.naturalOrder());
                if (first.isPresent()) { return first.get(); }
            }
        }
        throw LearningProblem.invalid("daysOfWeek", "Choose at least one weekday.");
    }

    /** When the quiet hours around this moment end; empty outside them. The end itself is no longer quiet. */
    public Optional<Instant> quietEnd(TelegramDtos.ScheduleRequest request, Instant now) {
        ZonedDateTime local = now.atZone(ZoneId.of(request.timezone()));
        if (!quiet(request, local.toLocalTime())) { return Optional.empty(); }
        for (int i=0; i<=2; i++) {
            ZonedDateTime end = ZonedDateTime.ofLocal(local.toLocalDate().plusDays(i).atTime(request.quietTo()), local.getZone(), null);
            for (var candidate : List.of(end, end.withLaterOffsetAtOverlap())) { if (candidate.toInstant().isAfter(now)) { return Optional.of(candidate.toInstant()); } }
        }
        throw new IllegalStateException("Quiet hours without an end.");
    }

    private ZoneId check(TelegramDtos.ScheduleRequest request) {
        if (request.questionCount() < 1 || request.questionCount() > MAX_QUESTIONS || request.times().isEmpty() || request.times().size() > MAX_TIMES
                || !request.times().stream().allMatch(this::wholeMinute) || request.daysOfWeek().size() > 7) {
            throw LearningProblem.invalid("schedule", "Use 1–10 questions and 1–6 times with minute precision.");
        }
        if ((request.quietFrom() == null) != (request.quietTo() == null)
                || request.quietFrom() != null && (request.quietFrom().equals(request.quietTo()) || !wholeMinute(request.quietFrom()) || !wholeMinute(request.quietTo()))) {
            throw LearningProblem.invalid("quietFrom", "Quiet hours need a different start and end with minute precision.");
        }
        if (request.times().stream().anyMatch(time -> quiet(request, time))) {
            throw LearningProblem.invalid("times", "Choose lesson times outside the quiet hours.");
        }
        try { return ZoneId.of(request.timezone()); }
        catch (DateTimeException invalid) { throw LearningProblem.invalid("timezone", "Use a valid IANA timezone such as Asia/Ho_Chi_Minh."); }
    }
    private boolean wholeMinute(LocalTime time) { return time.getSecond() == 0 && time.getNano() == 0; }
    /** From the start up to but not including the end; may cross midnight. */
    private static boolean quiet(TelegramDtos.ScheduleRequest request, LocalTime time) {
        LocalTime from = request.quietFrom(), to = request.quietTo();
        if (from == null) { return false; }
        boolean started = !time.isBefore(from), open = time.isBefore(to);
        return from.isBefore(to) ? started && open : started || open;
    }
}
