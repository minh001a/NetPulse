package com.netpulse.netpulse_api.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class TelegramLinkCodeException extends ResponseStatusException {

    public enum Reason {
        INVALID_OR_EXPIRED,
        ALREADY_USED,
        TARGET_NOT_FOUND
    }

    private final Reason reason;

    public TelegramLinkCodeException(Reason reason) {
        super(
                reason == Reason.TARGET_NOT_FOUND
                        ? HttpStatus.NOT_FOUND
                        : HttpStatus.BAD_REQUEST,
                messageFor(reason)
        );
        this.reason = reason;
    }

    public Reason getCodeReason() {
        return reason;
    }

    private static String messageFor(Reason reason) {
        return switch (reason) {
            case INVALID_OR_EXPIRED -> "Invalid or expired Telegram link code";
            case ALREADY_USED -> "Telegram link code has already been used";
            case TARGET_NOT_FOUND -> "Telegram destination not found";
        };
    }
}
