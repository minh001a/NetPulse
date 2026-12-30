package com.netpulse.netpulse_api.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.netpulse.netpulse_api.TelegramPollingStateRepository;
import com.netpulse.netpulse_api.TelegramUpdate;

@Component
public class TelegramUpdatePoller {

    private static final Logger logger =
            LoggerFactory.getLogger(TelegramUpdatePoller.class);

    private final TelegramBotClient botClient;
    private final TelegramPollingStateRepository pollingStateRepository;
    private final TelegramUpdateProcessor updateProcessor;
    private final TelegramPollingLock pollingLock;
    private final String botToken;
    private final String botTokenHash;
    private final boolean enabled;
    private final AtomicBoolean polling = new AtomicBoolean();

    public TelegramUpdatePoller(
            TelegramBotClient botClient,
            TelegramPollingStateRepository pollingStateRepository,
            TelegramUpdateProcessor updateProcessor,
            TelegramPollingLock pollingLock,
            @Value("${netpulse.telegram.bot-token:}") String botToken,
            @Value("${netpulse.telegram.polling.enabled:false}") boolean enabled
    ) {
        this.botClient = botClient;
        this.pollingStateRepository = pollingStateRepository;
        this.updateProcessor = updateProcessor;
        this.pollingLock = pollingLock;
        this.botToken = botToken;
        this.enabled = enabled;
        this.botTokenHash = botToken.isBlank() ? "" : sha256(botToken);
    }

    @Scheduled(fixedDelayString =
            "${netpulse.telegram.polling.fixed-delay-ms:1000}")
    public void pollUpdates() {
        if (!enabled || botToken.isBlank() || !polling.compareAndSet(false, true)) {
            return;
        }

        try {
            pollingLock.tryAcquire(botTokenHash).ifPresent(this::pollWithLock);
        } catch (RestClientResponseException exception) {
            logPollingConflictOrFailure(exception.getStatusCode().value());
        } catch (TelegramBotClient.TelegramApiException exception) {
            if (Integer.valueOf(409).equals(exception.getErrorCode())) {
                logPollingConflict();
            } else {
                logger.warn(
                        "Telegram long polling was rejected with API error {}",
                        exception.getErrorCode()
                );
            }
        } catch (RestClientException exception) {
            logger.warn(
                    "Telegram long polling failed ({})",
                    exception.getClass().getSimpleName()
            );
        } catch (RuntimeException exception) {
            logger.error(
                    "Telegram update processing failed; progress was not advanced ({})",
                    exception.getClass().getSimpleName()
            );
        } finally {
            polling.set(false);
        }
    }

    private static void logPollingConflictOrFailure(int statusCode) {
        if (statusCode == 409) {
            logPollingConflict();
        } else {
            logger.warn(
                    "Telegram long polling returned HTTP status {}",
                    statusCode
            );
        }
    }

    private static void logPollingConflict() {
        logger.warn(
                "Telegram polling conflict; check for another getUpdates consumer or an active webhook"
        );
    }

    private void pollWithLock(TelegramPollingLock.Lease lease) {
        try (lease) {
            Long offset = pollingStateRepository
                    .findByBotTokenHash(botTokenHash)
                    .map(state -> state.getLastProcessedUpdateId() == null
                            ? null
                            : Math.addExact(
                                    state.getLastProcessedUpdateId(),
                                    1L
                            ))
                    .orElse(null);

            List<TelegramUpdate> updates = botClient.getUpdates(offset);
            for (TelegramUpdate update : updates.stream()
                    .sorted((first, second) -> Long.compare(
                            first.updateId(),
                            second.updateId()
                    ))
                    .toList()) {
                updateProcessor.processUpdate(botTokenHash, update);
            }
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
