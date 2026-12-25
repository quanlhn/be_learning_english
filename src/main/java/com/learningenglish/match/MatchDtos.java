package com.learningenglish.match;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.LearningDtos.Feedback;
import com.learningenglish.learning.QuestionDefinition.Prompt;
import com.learningenglish.learning.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class MatchDtos {
    private MatchDtos() { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchConfig")
    public record Config(@NotNull StudyArea area, @NotNull EnglishLevel level,
            @Min(1) @Max(20) int questionCount, @Min(5) @Max(120) int secondsPerQuestion,
            @Min(2) @Max(8) int maxPlayers) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchCreateRequest")
    public record CreateRequest(@NotNull UUID requestId, @NotBlank @Size(max = 60) String displayName,
            @NotNull @Valid Config config) {
        public CreateRequest { displayName = displayName == null ? null : displayName.strip(); }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchJoinRequest")
    public record JoinRequest(@NotBlank @Pattern(regexp = "[A-F0-9]{16}") String code,
            @NotBlank @Size(max = 60) String displayName) {
        public JoinRequest {
            code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
            displayName = displayName == null ? null : displayName.strip();
        }
    }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchReadyRequest")
    public record ReadyRequest(@NotNull Boolean ready) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchSubmitRequest")
    public record SubmitRequest(@NotNull UUID requestId, @NotNull @Valid Answer answer) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchPlayer")
    public record Player(UUID playerId, String displayName, boolean ready, boolean host) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchQuestion")
    public record Question(int position, UUID questionVersionId, QuestionType type, Prompt prompt) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchReceipt")
    public record Receipt(UUID requestId, UUID roomId, int position, Instant acceptedAt, boolean submitted) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchRoom")
    public record Room(UUID id, String code, String status, Config config, List<Player> players, UUID selfPlayerId,
            boolean host, Instant serverTime, Instant questionOpenedAt, Instant deadline, Question currentQuestion,
            Receipt ownSubmission, Integer answeredPlayers) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchLeaderboardRow")
    public record LeaderboardRow(int rank, String displayName, int score, int correctAnswers, long correctTimeMillis) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchLeaderboard")
    public record Leaderboard(UUID roomId, List<LeaderboardRow> leaderboard) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchMistake")
    public record Mistake(int position, UUID questionVersionId, QuestionType type, Prompt prompt, String status,
            Answer answer, Feedback feedback) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchMyResult")
    public record MyResult(UUID roomId, int rank, int score, long correctTimeMillis, List<Mistake> mistakes) { }
    @io.swagger.v3.oas.annotations.media.Schema(name="MatchStoredAnswer")
    public record StoredAnswer(Answer answer, Feedback feedback) { }
}
