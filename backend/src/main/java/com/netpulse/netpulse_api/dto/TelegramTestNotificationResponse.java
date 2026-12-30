package com.netpulse.netpulse_api.dto;

public record TelegramTestNotificationResponse(
        String message,
        int sentCount,
        int failedCount
) {
}
