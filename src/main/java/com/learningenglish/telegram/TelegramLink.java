package com.learningenglish.telegram;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name="telegram_link")
public class TelegramLink {
    @Id private UUID accountId;
    private Long telegramUserId;
    private Long chatId;
    @Column(length=64) private String username;
    @Column(nullable=false) private UUID generation;
    private Instant linkedAt;
    protected TelegramLink() { }
    public TelegramLink(UUID owner) { accountId=owner; generation=UUID.randomUUID(); }
    public void connect(long user, long chat, String name, Instant at) {
        telegramUserId=user; chatId=chat; username=name; linkedAt=at; generation=UUID.randomUUID();
    }
    public void disconnect() { telegramUserId=null; chatId=null; username=null; linkedAt=null; generation=UUID.randomUUID(); }
    public UUID getAccountId() { return accountId; }
    public Long getTelegramUserId() { return telegramUserId; }
    public Long getChatId() { return chatId; }
    public String getUsername() { return username; }
    public UUID getGeneration() { return generation; }
    public Instant getLinkedAt() { return linkedAt; }
    public boolean linked() { return telegramUserId!=null; }
}
