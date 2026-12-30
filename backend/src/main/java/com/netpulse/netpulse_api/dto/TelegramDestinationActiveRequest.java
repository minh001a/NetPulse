package com.netpulse.netpulse_api.dto;

import jakarta.validation.constraints.NotNull;

public record TelegramDestinationActiveRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
