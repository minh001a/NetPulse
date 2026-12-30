package com.netpulse.netpulse_api;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "telegram_destinations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_telegram_destinations_chat_id",
                columnNames = "chat_id"
        )
)
public class TelegramDestination {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_id", nullable = false, length = 100)
    private String chatId;

    @Column(nullable = false)
    private boolean active = true;

    protected TelegramDestination() {
    }

    public TelegramDestination(String chatId) {
        this.chatId = chatId;
    }

    public Long getId() {
        return id;
    }

    public void replaceChatId(String chatId) {
        this.chatId = chatId;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getChatId() {
        return chatId;
    }

    public boolean isActive() {
        return active;
    }
}
