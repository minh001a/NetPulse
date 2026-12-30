package com.netpulse.netpulse_api.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.TelegramDestination;
import com.netpulse.netpulse_api.TelegramDestinationRepository;
import com.netpulse.netpulse_api.dto.EndpointCheckResult;

class TelegramNotificationServiceTests {

    @Test
    void sendsToEveryActiveDestinationEvenWhenOneSendFails() {
        TelegramDestinationRepository destinationRepository =
                mock(TelegramDestinationRepository.class);
        TelegramMessageSender messageSender = mock(TelegramMessageSender.class);
        TelegramDestination firstDestination = mock(TelegramDestination.class);
        TelegramDestination secondDestination = mock(TelegramDestination.class);
        when(firstDestination.getChatId()).thenReturn("-1001");
        when(secondDestination.getChatId()).thenReturn("-1002");
        when(destinationRepository.findAllByActiveTrue())
                .thenReturn(List.of(firstDestination, secondDestination));
        doThrow(new IllegalStateException("Telegram unavailable"))
                .when(messageSender)
                .sendMessage(org.mockito.ArgumentMatchers.eq("-1001"),
                        org.mockito.ArgumentMatchers.anyString());

        TelegramNotificationService notificationService =
                new TelegramNotificationService(destinationRepository, messageSender);
        Endpoint endpoint = new Endpoint("API", "https://example.com");
        EndpointCheckResult result = new EndpointCheckResult(
                "DOWN",
                503,
                15L,
                "Service unavailable",
                LocalDateTime.now()
        );

        notificationService.notifyStatusChange(endpoint, "UP", result);

        verify(messageSender).sendMessage(
                org.mockito.ArgumentMatchers.eq("-1001"),
                org.mockito.ArgumentMatchers.contains("FAILURE ALERT")
        );
        verify(messageSender).sendMessage(
                org.mockito.ArgumentMatchers.eq("-1002"),
                org.mockito.ArgumentMatchers.contains("FAILURE ALERT")
        );
    }
}
