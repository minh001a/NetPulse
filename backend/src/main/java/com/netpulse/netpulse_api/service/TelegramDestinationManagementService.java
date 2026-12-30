package com.netpulse.netpulse_api.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.TelegramDestination;
import com.netpulse.netpulse_api.TelegramDestinationRepository;
import com.netpulse.netpulse_api.TelegramLinkCode;
import com.netpulse.netpulse_api.dto.TelegramDestinationResponse;

@Service
public class TelegramDestinationManagementService {

    private final TelegramDestinationRepository destinationRepository;
    private final TelegramLinkCodeService linkCodeService;

    public TelegramDestinationManagementService(
            TelegramDestinationRepository destinationRepository,
            TelegramLinkCodeService linkCodeService
    ) {
        this.destinationRepository = destinationRepository;
        this.linkCodeService = linkCodeService;
    }

    @Transactional(readOnly = true)
    public List<TelegramDestinationResponse> getAllDestinations() {
        return destinationRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public TelegramLinkCodeService.GeneratedLinkCode generateAddLinkCode() {
        return linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
    }

    @Transactional
    public TelegramLinkCodeService.GeneratedLinkCode generateReplaceLinkCode(
            Long destinationId
    ) {
        findDestinationForUpdate(destinationId);
        return linkCodeService.generateCode(
                TelegramLinkCode.Action.REPLACE,
                destinationId
        );
    }

    @Transactional
    public void deleteDestination(Long destinationId) {
        destinationRepository.delete(findDestinationForUpdate(destinationId));
    }

    @Transactional
    public TelegramDestinationResponse setActive(
            Long destinationId,
            boolean active
    ) {
        TelegramDestination destination =
                findDestinationForUpdate(destinationId);
        destination.setActive(active);
        return toResponse(destinationRepository.save(destination));
    }

    private TelegramDestination findDestinationForUpdate(Long destinationId) {
        if (destinationId == null || destinationId < 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Destination ID must be a positive integer"
            );
        }

        return destinationRepository.findByIdForUpdate(destinationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Telegram destination not found"
                ));
    }

    private TelegramDestinationResponse toResponse(
            TelegramDestination destination
    ) {
        return new TelegramDestinationResponse(
                destination.getId(),
                "Telegram destination " + destination.getId(),
                destination.isActive()
        );
    }
}
