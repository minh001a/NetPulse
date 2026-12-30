package com.netpulse.netpulse_api.dto;

import java.time.LocalDateTime;

public record TelegramLinkCodeResponse(
        String code,
        LocalDateTime expiresAt
) {
}
