package com.netpulse.netpulse_api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.TelegramDestination;
import com.netpulse.netpulse_api.TelegramDestinationRepository;
import com.netpulse.netpulse_api.dto.EndpointCheckResult;

@Service
public class TelegramNotificationService {

    private static final Logger logger =
            LoggerFactory.getLogger(TelegramNotificationService.class);

    private final TelegramDestinationRepository destinationRepository;
    private final TelegramMessageSender messageSender;

    public TelegramNotificationService(
            TelegramDestinationRepository destinationRepository,
            TelegramMessageSender messageSender
    ) {
        this.destinationRepository = destinationRepository;
        this.messageSender = messageSender;
    }

    public void notifyStatusChange(
            Endpoint endpoint,
            String previousStatus,
            EndpointCheckResult result
    ) {
        String message = formatMessage(endpoint, previousStatus, result);

        for (TelegramDestination destination
                : destinationRepository.findAllByActiveTrue()) {
            try {
                messageSender.sendMessage(destination.getChatId(), message);
            } catch (RuntimeException exception) {
                logger.error(
                        "Failed to send Telegram status-change notification for endpoint '{}' (ID: {}): {}",
                        endpoint.getName(),
                        endpoint.getId(),
                        exception.getClass().getSimpleName()
                );
            }
        }
    }

    public TestNotificationResult sendTestNotification() {
        var destinations = destinationRepository.findAllByActiveTrue();
        if (destinations.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No active Telegram destinations are configured"
            );
        }

        int sentCount = 0;
        int failedCount = 0;
        String message =
                "NetPulse test notification: Telegram delivery is working.";
        for (TelegramDestination destination : destinations) {
            try {
                messageSender.sendMessage(destination.getChatId(), message);
                sentCount++;
            } catch (RuntimeException exception) {
                failedCount++;
                logger.warn(
                        "Telegram test notification failed for one active destination ({})",
                        exception.getClass().getSimpleName()
                );
            }
        }

        return new TestNotificationResult(sentCount, failedCount);
    }

    private String formatMessage(
            Endpoint endpoint,
            String previousStatus,
            EndpointCheckResult result
    ) {
        String transition = "DOWN".equals(result.getStatus())
                ? "FAILURE ALERT"
                : "RECOVERY";
        StringBuilder message = new StringBuilder()
                .append(transition)
                .append(": ")
                .append(endpoint.getName())
                .append(" (")
                .append(endpoint.getUrl())
                .append(") changed from ")
                .append(previousStatus)
                .append(" to ")
                .append(result.getStatus())
                .append(" at ")
                .append(result.getCheckedAt());

        if (result.getErrorMessage() != null
                && !result.getErrorMessage().isBlank()) {
            message.append("\nError: ").append(result.getErrorMessage());
        }
        return message.toString();
    }

    public record TestNotificationResult(int sentCount, int failedCount) {
    }
}
