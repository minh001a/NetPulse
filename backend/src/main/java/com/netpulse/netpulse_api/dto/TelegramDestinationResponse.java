package com.netpulse.netpulse_api.dto;

public record TelegramDestinationResponse(
        Long id,
        String displayLabel,
        boolean active
) {
}
