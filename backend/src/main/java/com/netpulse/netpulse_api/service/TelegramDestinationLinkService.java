package com.netpulse.netpulse_api.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.netpulse.netpulse_api.TelegramDestination;
import com.netpulse.netpulse_api.TelegramDestinationRepository;
import com.netpulse.netpulse_api.TelegramLinkCode;

@Service
public class TelegramDestinationLinkService {

    private final TelegramLinkCodeService linkCodeService;
    private final TelegramDestinationRepository destinationRepository;

    public TelegramDestinationLinkService(
            TelegramLinkCodeService linkCodeService,
            TelegramDestinationRepository destinationRepository
    ) {
        this.linkCodeService = linkCodeService;
        this.destinationRepository = destinationRepository;
    }

    @Transactional
    public LinkResult link(String code, String chatId) {
        TelegramLinkCodeService.ConsumedLinkCode consumed;
        try {
            consumed = linkCodeService.consumeCode(code);
        } catch (TelegramLinkCodeException exception) {
            return switch (exception.getCodeReason()) {
                case INVALID_OR_EXPIRED -> LinkResult.INVALID_OR_EXPIRED;
                case ALREADY_USED -> LinkResult.ALREADY_USED;
                case TARGET_NOT_FOUND -> LinkResult.TARGET_NOT_FOUND;
            };
        }

        if (consumed.action() == TelegramLinkCode.Action.ADD) {
            if (destinationRepository.existsByChatId(chatId)) {
                return LinkResult.ALREADY_LINKED;
            }
            destinationRepository.saveAndFlush(new TelegramDestination(chatId));
            return LinkResult.ADDED;
        }

        TelegramDestination target = destinationRepository
                .findByIdForUpdate(consumed.targetDestinationId())
                .orElse(null);
        if (target == null) {
            return LinkResult.TARGET_NOT_FOUND;
        }
        if (destinationRepository.existsByChatIdAndIdNot(
                chatId,
                consumed.targetDestinationId()
        )) {
            return LinkResult.ALREADY_LINKED;
        }

        target.replaceChatId(chatId);
        destinationRepository.saveAndFlush(target);
        return LinkResult.REPLACED;
    }

    public enum LinkResult {
        ADDED,
        REPLACED,
        ALREADY_LINKED,
        INVALID_OR_EXPIRED,
        ALREADY_USED,
        TARGET_NOT_FOUND
    }
}
