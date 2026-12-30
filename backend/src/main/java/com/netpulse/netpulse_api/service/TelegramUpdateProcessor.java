package com.netpulse.netpulse_api.service;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.netpulse.netpulse_api.TelegramPollingState;
import com.netpulse.netpulse_api.TelegramPollingStateRepository;
import com.netpulse.netpulse_api.TelegramUpdate;

@Service
public class TelegramUpdateProcessor {

    private static final String INVALID_CODE_MESSAGE =
            "That link code is invalid or expired. Generate a new code in NetPulse.";
    private static final String USED_CODE_MESSAGE =
            "That link code has already been used. Generate a new code in NetPulse.";
    private static final String UNSUPPORTED_COMMAND_MESSAGE =
            "Unsupported command. Use /start CODE in a private chat or /link CODE in a group.";
    private static final String UNSUPPORTED_CHAT_MESSAGE =
            "Use /start CODE in a private chat or /link CODE in a group.";

    private final TelegramPollingStateRepository pollingStateRepository;
    private final TelegramDestinationLinkService destinationLinkService;
    private final TelegramMessageSender messageSender;
    private final TelegramCommandParser commandParser;
    private final String botUsername;

    public TelegramUpdateProcessor(
            TelegramPollingStateRepository pollingStateRepository,
            TelegramDestinationLinkService destinationLinkService,
            TelegramMessageSender messageSender,
            TelegramCommandParser commandParser,
            @Value("${netpulse.telegram.bot-username:NetPulseMonitorBot}")
            String botUsername
    ) {
        this.pollingStateRepository = pollingStateRepository;
        this.destinationLinkService = destinationLinkService;
        this.messageSender = messageSender;
        this.commandParser = commandParser;
        this.botUsername = botUsername;
    }

    @Transactional
    public boolean processUpdate(String botTokenHash, TelegramUpdate update) {
        TelegramPollingState state = pollingStateRepository
                .findByBotTokenHashForUpdate(botTokenHash)
                .orElseGet(() -> new TelegramPollingState(botTokenHash));
        if (state.getLastProcessedUpdateId() != null
                && update.updateId() <= state.getLastProcessedUpdateId()) {
            return false;
        }

        String response = responseFor(update);
        if (response != null) {
            messageSender.sendMessage(
                    Long.toString(update.message().chat().id()),
                    response
            );
        }

        state.markProcessed(update.updateId());
        pollingStateRepository.save(state);
        return true;
    }

    private String responseFor(TelegramUpdate update) {
        if (update.message() == null
                || update.message().chat() == null
                || update.message().text() == null
                || (update.message().from() != null
                        && update.message().from().bot())) {
            return null;
        }

        TelegramUpdate.Message message = update.message();
        Optional<TelegramCommandParser.Command> parsed =
                commandParser.parse(message.text(), botUsername);
        if (parsed.isEmpty()) {
            return null;
        }

        TelegramCommandParser.Command command = parsed.get();
        if (!command.name().equals("start") && !command.name().equals("link")) {
            return UNSUPPORTED_COMMAND_MESSAGE;
        }

        String chatType = message.chat().type();
        boolean privateStart = command.name().equals("start")
                && "private".equals(chatType);
        boolean groupLink = command.name().equals("link")
                && ("group".equals(chatType) || "supergroup".equals(chatType));
        if (!privateStart && !groupLink) {
            return UNSUPPORTED_CHAT_MESSAGE;
        }

        if (command.arguments().size() != 1
                || command.arguments().get(0).isBlank()) {
            return "Please include exactly one link code.";
        }

        TelegramDestinationLinkService.LinkResult result =
                destinationLinkService.link(
                        command.arguments().get(0),
                        Long.toString(message.chat().id())
                );
        return switch (result) {
            case ADDED -> "This chat is now linked for NetPulse notifications.";
            case REPLACED -> "The Telegram destination was replaced successfully.";
            case ALREADY_LINKED ->
                    "This chat is already linked to a NetPulse destination.";
            case INVALID_OR_EXPIRED -> INVALID_CODE_MESSAGE;
            case ALREADY_USED -> USED_CODE_MESSAGE;
            case TARGET_NOT_FOUND ->
                    "That destination is no longer available. Generate a new code.";
        };
    }
}
