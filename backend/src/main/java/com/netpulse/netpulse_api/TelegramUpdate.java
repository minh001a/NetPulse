package com.netpulse.netpulse_api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramUpdate(
        @JsonProperty("update_id") long updateId,
        Message message
) {

    @Override
    public String toString() {
        return "TelegramUpdate[updateId=" + updateId + ", message=<redacted>]";
    }

    public record Message(
            Chat chat,
            String text,
            User from
    ) {

        @Override
        public String toString() {
            return "Message[chat=<redacted>, text=<redacted>, from=<redacted>]";
        }
    }

    public record Chat(
            long id,
            String type
    ) {

        @Override
        public String toString() {
            return "Chat[id=<redacted>, type=" + type + "]";
        }
    }

    public record User(
            @JsonProperty("is_bot") boolean bot
    ) {
    }
}
