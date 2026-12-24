package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.LearningDtos.*;
import jakarta.validation.constraints.*;

public final class TelegramDtos {
    private TelegramDtos() { }
    public enum Purpose { NEW_LEARNING, REVIEW }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramScheduleRequest")
    public record ScheduleRequest(@NotEmpty Set<@NotNull DayOfWeek> daysOfWeek,
            @NotNull LocalTime time, @Size(max=6) List<@NotNull LocalTime> times, @NotBlank @Size(max=80) String timezone,
            @NotNull StudyArea area, @NotNull EnglishLevel level, @NotNull Purpose purpose,
            @Min(1) @Max(10) int questionCount, boolean enabled,
            @Min(30) @Max(720) Integer reminderMinutes, LocalTime quietFrom, LocalTime quietTo) {
        /** Clients that know one time a day edit only "time", but may send back the "times" they loaded: a differing "time" is their choice. */
        public ScheduleRequest {
            if (times == null || times.isEmpty()) { times = time == null ? List.of() : List.of(time); }
            else if (times.stream().noneMatch(Objects::isNull)) { times = times.stream().distinct().sorted().toList(); if (time == null) { time = times.get(0); } else if (!time.equals(times.get(0))) { times = List.of(time); } }
        }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramScheduleView")
    public record ScheduleView(Set<DayOfWeek> daysOfWeek, LocalTime time, List<LocalTime> times, String timezone, StudyArea area,
            EnglishLevel level, Purpose purpose, int questionCount, boolean enabled, Integer reminderMinutes, LocalTime quietFrom, LocalTime quietTo,
            Instant nextRunAt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramSettings")
    public record Settings(boolean available, boolean linked, String botUsername, String telegramUsername,
            Instant linkedAt, ScheduleView schedule) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramLinkChallenge")
    public record LinkChallenge(String deepLink, Instant expiresAt) {
        @Override public String toString() { return "LinkChallenge[REDACTED]"; }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramAssigned")
    public record Assigned(UUID versionId, String knowledgeKey, UUID reviewItemId, UUID lessonId) { }
    /** Snapshot of one lesson. Rows written before partial answers existed only have questions. */
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramAssignedSet")
    public record AssignedSet(List<Assigned> questions, @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<Integer,Answer> answers,
            @JsonInclude(JsonInclude.Include.NON_DEFAULT) boolean onDemand, @JsonInclude(JsonInclude.Include.NON_NULL) String notice,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) Set<Integer> dropped) {
        public AssignedSet { questions = List.copyOf(questions); answers = answers == null ? Map.of() : Map.copyOf(answers); dropped = dropped == null ? Set.of() : Set.copyOf(dropped); }
        AssignedSet(List<Assigned> questions, boolean onDemand, String notice) { this(questions, null, onDemand, notice, null); }
        AssignedSet with(Map<Integer,Answer> merged) { return new AssignedSet(questions, merged, onDemand, notice, dropped); }
        /** Leaves out questions that never reached the learner. */
        AssignedSet without(Collection<Integer> lost) { return new AssignedSet(questions, answers, onDemand, notice, Set.copyOf(lost)); }
        /** Questions the learner received or can still receive. */
        List<Assigned> kept() { return java.util.stream.IntStream.range(0, questions.size()).filter(index -> !dropped.contains(index + 1)).mapToObj(questions::get).toList(); }
        /** Question numbers without an answer, in order. */
        List<Integer> open() { return java.util.stream.IntStream.rangeClosed(1, questions.size()).boxed().filter(position -> !answers.containsKey(position) && !dropped.contains(position)).toList(); }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramItemResult")
    public record ItemResult(int position, UUID questionVersionId, Answer answer, boolean correct,
            Feedback feedback, String expectedAnswer, Instant nextDueAt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramResult")
    public record Result(int totalQuestions, int correctAnswers, Instant submittedAt, List<ItemResult> answers) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramDeliveryView")
    public record DeliveryView(UUID id, Purpose purpose, String status, String reason, Instant scheduledAt,
            Instant createdAt, Instant gradedAt, Result result) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramHistory")
    public record History(List<DeliveryView> items, int page, int size, long totalElements) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramDayActivity")
    public record DayActivity(LocalDate date, int questions, int correct) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramStatistics")
    public record Statistics(String timezone, int gradedDeliveries, int answeredQuestions, int correctAnswers, int currentStreakDays,
            int longestStreakDays, boolean practisedToday, List<DayActivity> lastSevenDays) { }
    /** Plain receipt, or one Bot API call that Telegram runs from the webhook response. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramWebhookAck")
    public record WebhookAck(Boolean ok, String method, @JsonProperty("callback_query_id") String callbackQueryId, String text) {
        static final WebhookAck RECEIVED = new WebhookAck(true, null, null, null);
        /** Ends the button's loading state; Telegram shows at most 200 characters. */
        static WebhookAck answer(String callback, String text) {
            return new WebhookAck(null, "answerCallbackQuery", callback, text == null || text.length() <= 200 ? text : text.substring(0, 199) + "…");
        }
    }
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramUpdate")
    public record Update(@JsonProperty("update_id") @NotNull @Min(0) Long updateId, Message message,
            @JsonProperty("callback_query") CallbackQuery callbackQuery) { }
    /** A tapped inline button; message is the bot message that carries it. */
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramCallbackQuery")
    public record CallbackQuery(String id, Sender from, Message message, String data) { }
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramMessage")
    public record Message(@JsonProperty("message_id") Long messageId, Sender from, Chat chat, String text,
            @JsonProperty("reply_to_message") Reply replyToMessage) { }
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramSender")
    public record Sender(Long id, @JsonProperty("is_bot") boolean bot, String username) { }
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramChat")
    public record Chat(Long id, String type) { }
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramReply")
    public record Reply(@JsonProperty("message_id") Long messageId) { }
}
