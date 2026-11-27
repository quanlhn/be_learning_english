package com.learningenglish.telegram;
import java.time.Instant;
import jakarta.persistence.*;
@Entity @Table(name="telegram_update_receipt")
public class TelegramUpdateReceipt {
    @Id private Long id;
    private Instant processedAt;
    protected TelegramUpdateReceipt() { }
    public TelegramUpdateReceipt(long id, Instant at) { this.id=id; processedAt=at; }
}
