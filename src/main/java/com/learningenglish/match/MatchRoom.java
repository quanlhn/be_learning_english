package com.learningenglish.match;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import com.learningenglish.account.StudyArea;
import com.learningenglish.account.EnglishLevel;
import jakarta.persistence.*;

@Entity
@Table(name = "match_room")
public class MatchRoom {
    @Id private UUID id;
    @Column(nullable = false, length = 16) private String code;
    @Column(name = "host_id", nullable = false) private UUID hostId;
    @Column(name = "request_id", nullable = false) private UUID requestId;
    @Column(name = "request_json", nullable = false, columnDefinition = "text") private String requestJson;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private StudyArea area;
    @Enumerated(EnumType.STRING) @Column(name = "english_level", nullable = false, length = 2) private EnglishLevel level;
    @Column(name = "question_count", nullable = false) private int questionCount;
    @Column(name = "seconds_per_question", nullable = false) private int secondsPerQuestion;
    @Column(name = "max_players", nullable = false) private int maxPlayers;
    @Column(nullable = false, length = 16) private String status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "ends_at") private Instant endsAt;
    @Column(name = "finished_at") private Instant finishedAt;
    @ElementCollection
    @CollectionTable(name = "match_room_question", joinColumns = @JoinColumn(name = "room_id"))
    @OrderColumn(name = "position") @Column(name = "question_version_id", nullable = false)
    private List<UUID> questionVersionIds = new ArrayList<>();
    protected MatchRoom() { }
    public MatchRoom(UUID owner, MatchDtos.CreateRequest request, String json, Instant at) {
        id = UUID.randomUUID(); code = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        hostId = owner; requestId = request.requestId(); requestJson = json; createdAt = at; status = "WAITING";
        configure(request.config());
    }
    public void configure(MatchDtos.Config config) {
        area = config.area(); level = config.level(); questionCount = config.questionCount();
        secondsPerQuestion = config.secondsPerQuestion(); maxPlayers = config.maxPlayers();
    }
    public void start(List<UUID> ids, Instant at) {
        questionVersionIds.addAll(ids); startedAt = at; endsAt = at.plusSeconds((long) questionCount * secondsPerQuestion); status = "RUNNING";
    }
    /** Every player has answered the current question: the rest of the shared timeline moves forward by the time nobody needs. */
    public void skip(java.time.Duration unused) { startedAt = startedAt.minus(unused); endsAt = endsAt.minus(unused); }
    public void transferHost(UUID next) { hostId = next; }
    public void finish() { status = "FINISHED"; finishedAt = endsAt; }
    public MatchDtos.Config config() { return new MatchDtos.Config(area, level, questionCount, secondsPerQuestion, maxPlayers); }
    public UUID getId() { return id; }
    public String getCode() { return code; }
    public UUID getHostId() { return hostId; }
    public String getRequestJson() { return requestJson; }
    public StudyArea getArea() { return area; }
    public EnglishLevel getLevel() { return level; }
    public int getQuestionCount() { return questionCount; }
    public int getSecondsPerQuestion() { return secondsPerQuestion; }
    public int getMaxPlayers() { return maxPlayers; }
    public String getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getEndsAt() { return endsAt; }
    public List<UUID> getQuestionVersionIds() { return List.copyOf(questionVersionIds); }
}
