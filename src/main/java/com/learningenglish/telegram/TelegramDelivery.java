package com.learningenglish.telegram;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name="telegram_delivery")
public class TelegramDelivery {
    @Id private UUID id;
    @Column(nullable=false) private UUID accountId;
    @Column(nullable=false) private UUID generation;
    private long chatId;
    private Instant scheduledAt;
    private Instant createdAt;
    @Enumerated(EnumType.STRING) @Column(length=20) private TelegramDtos.Purpose purpose;
    @Column(length=20) private String status;
    @Column(length=64) private String reason;
    @Column(columnDefinition="text") private String questionsJson;
    @Column(columnDefinition="text") private String resultJson;
    private Instant gradedAt;
    /** When to remind about unanswered questions; null when there is nothing to remind of. */
    private Instant remindAt;
    protected TelegramDelivery() { }
    public TelegramDelivery(TelegramLink link, Instant slot, Instant at, TelegramDtos.Purpose purpose, String questions) {
        id=UUID.randomUUID(); accountId=link.getAccountId(); generation=link.getGeneration(); chatId=link.getChatId();
        scheduledAt=slot; createdAt=at; this.purpose=purpose; questionsJson=questions; status="PREPARED";
    }
    public void state(String value, String why) { if (!"GRADED".equals(status)) { status=value; reason=why; } }
    public void assign(String questions) { questionsJson=questions; }
    public void remind(Instant at) { remindAt=at; }
    public void grade(String result, Instant at) { resultJson=result; gradedAt=at; status="GRADED"; reason=null; }
    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public UUID getGeneration() { return generation; }
    public long getChatId() { return chatId; }
    public Instant getScheduledAt() { return scheduledAt; }
    public Instant getCreatedAt() { return createdAt; }
    public TelegramDtos.Purpose getPurpose() { return purpose; }
    public String getStatus() { return status; }
    public String getReason() { return reason; }
    public String getQuestionsJson() { return questionsJson; }
    public String getResultJson() { return resultJson; }
    public Instant getGradedAt() { return gradedAt; }
    public Instant getRemindAt() { return remindAt; }
}
