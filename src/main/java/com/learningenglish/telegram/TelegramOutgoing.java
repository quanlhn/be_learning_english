package com.learningenglish.telegram;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name="telegram_outgoing")
public class TelegramOutgoing {
    @Id private UUID id;
    private UUID accountId;
    private UUID generation;
    private UUID deliveryId;
    private long chatId;
    @Column(length=16) private String method;
    @Column(columnDefinition="text") private String content;
    @Column(length=20) private String status;
    private boolean optional;
    private Instant availableAt;
    private Instant claimedAt;
    private int attempts;
    private Long messageId;
    @Column(length=64) private String reason;
    protected TelegramOutgoing() { }
    public TelegramOutgoing(UUID owner, UUID generation, UUID delivery, long chat, String method, String content, boolean optional, Instant at) {
        id=UUID.randomUUID(); accountId=owner; this.generation=generation; deliveryId=delivery; chatId=chat;
        this.method=method; this.content=content; this.optional=optional; availableAt=at; status="PENDING";
    }
    public void claim(Instant at) { status="SENDING"; claimedAt=at; attempts++; }
    public void sent(long message) { status="SENT"; messageId=message; reason=null; }
    public void fail(String state, String why) { status=state; reason=why; }
    public void retry(Instant at) { status="PENDING"; availableAt=at; reason="RATE_LIMITED"; }
    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public UUID getGeneration() { return generation; }
    public UUID getDeliveryId() { return deliveryId; }
    public long getChatId() { return chatId; }
    public String getMethod() { return method; }
    public String getContent() { return content; }
    public String getStatus() { return status; }
    public boolean isOptional() { return optional; }
    public int getAttempts() { return attempts; }
    public Long getMessageId() { return messageId; }
}
