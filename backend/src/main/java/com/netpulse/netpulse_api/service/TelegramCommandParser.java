package com.netpulse.netpulse_api.service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Component;

@Component
public class TelegramCommandParser {

    public Optional<Command> parse(String text, String botUsername) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }

        String[] parts = text.trim().split("\\s+");
        String commandToken = parts[0];
        if (!commandToken.startsWith("/")) {
            return Optional.empty();
        }

        int mentionIndex = commandToken.indexOf('@');
        if (mentionIndex >= 0) {
            String mentionedUsername = commandToken.substring(mentionIndex + 1);
            String expectedUsername = botUsername.startsWith("@")
                    ? botUsername.substring(1)
                    : botUsername;
            if (!mentionedUsername.equalsIgnoreCase(expectedUsername)) {
                return Optional.empty();
            }
            commandToken = commandToken.substring(0, mentionIndex);
        }

        String commandName = commandToken.substring(1)
                .toLowerCase(Locale.ROOT);
        List<String> arguments = List.copyOf(
                Arrays.asList(parts).subList(1, parts.length)
        );
        return Optional.of(new Command(commandName, arguments));
    }

    public record Command(String name, List<String> arguments) {
    }
}
