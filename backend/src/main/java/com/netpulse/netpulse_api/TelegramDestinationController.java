package com.netpulse.netpulse_api;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.netpulse.netpulse_api.dto.TelegramDestinationActiveRequest;
import com.netpulse.netpulse_api.dto.TelegramDestinationResponse;
import com.netpulse.netpulse_api.dto.TelegramLinkCodeResponse;
import com.netpulse.netpulse_api.dto.TelegramTestNotificationResponse;
import com.netpulse.netpulse_api.service.TelegramDestinationManagementService;
import com.netpulse.netpulse_api.service.TelegramLinkCodeService;
import com.netpulse.netpulse_api.service.TelegramNotificationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/telegram/destinations")
public class TelegramDestinationController {

    private final TelegramDestinationManagementService destinationService;
    private final TelegramNotificationService telegramNotificationService;

    public TelegramDestinationController(
            TelegramDestinationManagementService destinationService,
            TelegramNotificationService telegramNotificationService
    ) {
        this.destinationService = destinationService;
        this.telegramNotificationService = telegramNotificationService;
    }

    @GetMapping
    public List<TelegramDestinationResponse> getAllDestinations() {
        return destinationService.getAllDestinations();
    }

    @PostMapping("/link")
    public TelegramLinkCodeResponse generateAddLinkCode() {
        return toResponse(destinationService.generateAddLinkCode());
    }

    @PostMapping("/{id}/replace")
    public TelegramLinkCodeResponse generateReplaceLinkCode(
            @PathVariable Long id
    ) {
        return toResponse(destinationService.generateReplaceLinkCode(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDestination(@PathVariable Long id) {
        destinationService.deleteDestination(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test-notification")
    public ResponseEntity<TelegramTestNotificationResponse> sendTestNotification() {
        TelegramNotificationService.TestNotificationResult result =
                telegramNotificationService.sendTestNotification();
        TelegramTestNotificationResponse response =
                new TelegramTestNotificationResponse(
                        result.failedCount() == 0
                                ? "Test notification sent."
                                : "Test notification failed for one or more active destinations.",
                        result.sentCount(),
                        result.failedCount()
                );
        return ResponseEntity.status(
                result.failedCount() == 0
                        ? HttpStatus.OK
                        : HttpStatus.BAD_GATEWAY
        ).body(response);
    }

    @PatchMapping("/{id}/active")
    public TelegramDestinationResponse setDestinationActive(
            @PathVariable Long id,
            @Valid @RequestBody TelegramDestinationActiveRequest request
    ) {
        return destinationService.setActive(id, request.active());
    }

    private static TelegramLinkCodeResponse toResponse(
            TelegramLinkCodeService.GeneratedLinkCode generated
    ) {
        return new TelegramLinkCodeResponse(
                generated.code(),
                generated.expiresAt()
        );
    }
}
