package com.netpulse.netpulse_api;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "telegram_link_codes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_telegram_link_codes_code_hash",
                columnNames = "code_hash"
        ),
        indexes = @Index(
                name = "idx_telegram_link_codes_expires_at",
                columnList = "expires_at"
        )
)
public class TelegramLinkCode {

    public enum Action {
        ADD,
        REPLACE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "link_action", nullable = false, length = 16)
    private Action action;

    @Column(name = "target_destination_id")
    private Long targetDestinationId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected TelegramLinkCode() {
    }

    public TelegramLinkCode(
            String codeHash,
            LocalDateTime expiresAt,
            Action action,
            Long targetDestinationId,
            LocalDateTime createdAt
    ) {
        if (action == null
                || (action == Action.ADD && targetDestinationId != null)
                || (action == Action.REPLACE && targetDestinationId == null)) {
            throw new IllegalArgumentException(
                    "Target destination must be provided only for REPLACE"
            );
        }

        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.action = action;
        this.targetDestinationId = targetDestinationId;
        this.createdAt = createdAt;
    }

    @PrePersist
    @PreUpdate
    private void validateActionTarget() {
        if (action == null
                || (action == Action.ADD && targetDestinationId != null)
                || (action == Action.REPLACE && targetDestinationId == null)) {
            throw new IllegalStateException(
                    "Target destination must be provided only for REPLACE"
            );
        }
    }

    public Long getId() {
        return id;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getConsumedAt() {
        return consumedAt;
    }

    public Action getAction() {
        return action;
    }

    public Long getTargetDestinationId() {
        return targetDestinationId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
