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
            @NotNull LocalTime time, @NotBlank @Size(max=80) String timezone,
            @NotNull StudyArea area, @NotNull EnglishLevel level, @NotNull Purpose purpose,
            @Min(1) @Max(5) int questionCount, boolean enabled) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramScheduleView")
    public record ScheduleView(Set<DayOfWeek> daysOfWeek, LocalTime time, String timezone, StudyArea area,
            EnglishLevel level, Purpose purpose, int questionCount, boolean enabled, Instant nextRunAt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramSettings")
    public record Settings(boolean available, boolean linked, String botUsername, String telegramUsername,
            Instant linkedAt, ScheduleView schedule) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramLinkChallenge")
    public record LinkChallenge(String deepLink, Instant expiresAt) {
        @Override public String toString() { return "LinkChallenge[REDACTED]"; }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramAssigned")
    public record Assigned(UUID versionId, String knowledgeKey, UUID reviewItemId, UUID lessonId) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramAssignedSet")
    public record AssignedSet(List<Assigned> questions) { public AssignedSet { questions = List.copyOf(questions); } }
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
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramWebhookAck")
    public record WebhookAck(boolean ok) { }
    @JsonIgnoreProperties(ignoreUnknown=true)
    @io.swagger.v3.oas.annotations.media.Schema(name="TelegramUpdate")
    public record Update(@JsonProperty("update_id") @NotNull @Min(0) Long updateId, Message message) { }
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
