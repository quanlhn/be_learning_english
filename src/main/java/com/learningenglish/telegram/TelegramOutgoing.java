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
    @Column(length=32) private String method;
    @Column(columnDefinition="text") private String content;
    @Column(length=20) private String status;
    private boolean optional;
    private Instant availableAt;
    private Instant claimedAt;
    private int attempts;
    private Long messageId;
    @Column(length=64) private String reason;
    /** Reason of a row waiting for the connection, followed by the second when the wait began. */
    static final String UNREACHABLE="PROVIDER_UNREACHABLE",EDIT_BUTTONS="editMessageReplyMarkup";
    protected TelegramOutgoing() { }
    public TelegramOutgoing(UUID owner, UUID generation, UUID delivery, long chat, String method, String content, boolean optional, Instant at) {
        id=UUID.randomUUID(); accountId=owner; this.generation=generation; deliveryId=delivery; chatId=chat;
        this.method=method; this.content=content; this.optional=optional; availableAt=at; status="PENDING";
    }
    public void claim(Instant at) { status="SENDING"; claimedAt=at; attempts++; }
    /** @param message null for an edit: the edited message already has its own row */
    public void sent(Long message) { status="SENT"; messageId=message; reason=null; }
    public void fail(String state, String why) { status=state; reason=why; }
    public void retry(Instant at) { status="PENDING"; availableAt=at; reason="RATE_LIMITED"; }
    /** Nothing was sent, so this try does not count towards the retry limit. */
    public void unreachable(Instant since) { status="PENDING"; attempts--; waitFrom(since); }
    public void waitFrom(Instant since) { if(waitingSince()==null) { reason=UNREACHABLE+"@"+since.getEpochSecond(); } }
    public Instant waitingSince() { return reason!=null && reason.startsWith(UNREACHABLE+"@")?Instant.ofEpochSecond(Long.parseLong(reason.substring(UNREACHABLE.length()+1))):null; }
    public void postpone(Instant at) { availableAt=at; }
    /** Waits on purpose, so an earlier lost connection no longer counts towards giving up. */
    public void hold(Instant at) { availableAt=at;reason=null; }
    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public UUID getGeneration() { return generation; }
    public UUID getDeliveryId() { return deliveryId; }
    public long getChatId() { return chatId; }
    public String getMethod() { return method; }
    public String getContent() { return content; }
    public String getStatus() { return status; }
    public String getReason() { return reason; }
    /** The learner sees this message, or probably does when the send was never confirmed. */
    public boolean isShown() { return "SENT".equals(status) || "UNCERTAIN".equals(status); }
    public boolean isWaiting() { return "PENDING".equals(status) || "SENDING".equals(status); }
    public boolean isEdit() { return EDIT_BUTTONS.equals(method); }
    public boolean isOptional() { return optional; }
    public int getAttempts() { return attempts; }
    /** When the last try to send began; availableAt can be much earlier after an outage. */
    public Instant getClaimedAt() { return claimedAt; }
    public Instant getAvailableAt() { return availableAt; }
    public Long getMessageId() { return messageId; }
}
