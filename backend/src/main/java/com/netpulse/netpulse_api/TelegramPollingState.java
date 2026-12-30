package com.netpulse.netpulse_api;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "telegram_polling_state",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_telegram_polling_state_bot_hash",
                columnNames = "bot_token_hash"
        ),
        indexes = @Index(
                name = "idx_telegram_polling_state_update_id",
                columnList = "last_processed_update_id"
        )
)
public class TelegramPollingState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bot_token_hash", nullable = false, length = 64)
    private String botTokenHash;

    @Column(name = "last_processed_update_id")
    private Long lastProcessedUpdateId;

    protected TelegramPollingState() {
    }

    public TelegramPollingState(String botTokenHash) {
        this.botTokenHash = botTokenHash;
    }

    public Long getId() {
        return id;
    }

    public String getBotTokenHash() {
        return botTokenHash;
    }

    public Long getLastProcessedUpdateId() {
        return lastProcessedUpdateId;
    }

    public void markProcessed(long updateId) {
        if (lastProcessedUpdateId != null
                && updateId <= lastProcessedUpdateId) {
            return;
        }
        lastProcessedUpdateId = updateId;
    }
}
