package com.netpulse.netpulse_api.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.TelegramDestinationRepository;
import com.netpulse.netpulse_api.TelegramLinkCode;
import com.netpulse.netpulse_api.TelegramLinkCodeRepository;

@Service
public class TelegramLinkCodeService {

    private static final int CODE_BYTES = 16;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final TelegramLinkCodeRepository linkCodeRepository;
    private final TelegramDestinationRepository destinationRepository;

    public TelegramLinkCodeService(
            TelegramLinkCodeRepository linkCodeRepository,
            TelegramDestinationRepository destinationRepository
    ) {
        this.linkCodeRepository = linkCodeRepository;
        this.destinationRepository = destinationRepository;
    }

    @Transactional
    public GeneratedLinkCode generateCode(
            TelegramLinkCode.Action action,
            Long targetDestinationId
    ) {
        validateAction(action, targetDestinationId);
        if (action == TelegramLinkCode.Action.REPLACE
                && !destinationRepository.existsById(targetDestinationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Telegram destination not found"
            );
        }

        LocalDateTime now = LocalDateTime.now();
        linkCodeRepository.deleteByExpiresAtBefore(now);

        String plaintextCode = generatePlaintextCode();
        LocalDateTime expiresAt = now.plusMinutes(5);
        linkCodeRepository.save(new TelegramLinkCode(
                hashCode(plaintextCode),
                expiresAt,
                action,
                targetDestinationId,
                now
        ));

        return new GeneratedLinkCode(plaintextCode, expiresAt);
    }

    @Transactional(noRollbackFor = TelegramLinkCodeException.class)
    public ConsumedLinkCode consumeCode(String plaintextCode) {
        if (plaintextCode == null || plaintextCode.isBlank()) {
            throw invalidCode();
        }

        LocalDateTime now = LocalDateTime.now();
        String codeHash = hashCode(plaintextCode.trim());
        TelegramLinkCode linkCode = linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        codeHash,
                        now
                )
                .orElseThrow(() -> {
                    boolean alreadyUsed = linkCodeRepository
                            .findByCodeHash(codeHash)
                            .map(existing -> existing.getConsumedAt() != null)
                            .orElse(false);
                    return alreadyUsed ? alreadyUsedCode() : invalidCode();
                });

        if (linkCode.getAction() == TelegramLinkCode.Action.REPLACE
                && destinationRepository.findByIdForUpdate(
                        linkCode.getTargetDestinationId()
                ).isEmpty()) {
            throw new TelegramLinkCodeException(
                    TelegramLinkCodeException.Reason.TARGET_NOT_FOUND
            );
        }

        LocalDateTime consumedAt = LocalDateTime.now();
        if (linkCodeRepository.consumeIfAvailable(
                linkCode.getId(),
                consumedAt
        ) != 1) {
            throw alreadyUsedCode();
        }

        return new ConsumedLinkCode(
                linkCode.getAction(),
                linkCode.getTargetDestinationId()
        );
    }

    private static void validateAction(
            TelegramLinkCode.Action action,
            Long targetDestinationId
    ) {
        if (action == null
                || (action == TelegramLinkCode.Action.ADD
                        && targetDestinationId != null)
                || (action == TelegramLinkCode.Action.REPLACE
                        && targetDestinationId == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Target destination must be provided only for REPLACE"
            );
        }
    }

    private static String generatePlaintextCode() {
        byte[] randomBytes = new byte[CODE_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        return HexFormat.of().formatHex(randomBytes);
    }

    private static String hashCode(String plaintextCode) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(plaintextCode.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static TelegramLinkCodeException invalidCode() {
        return new TelegramLinkCodeException(
                TelegramLinkCodeException.Reason.INVALID_OR_EXPIRED
        );
    }

    private static TelegramLinkCodeException alreadyUsedCode() {
        return new TelegramLinkCodeException(
                TelegramLinkCodeException.Reason.ALREADY_USED
        );
    }

    public record GeneratedLinkCode(String code, LocalDateTime expiresAt) {

        @Override
        public String toString() {
            return "GeneratedLinkCode[code=<redacted>, expiresAt="
                    + expiresAt
                    + "]";
        }
    }

    public record ConsumedLinkCode(
            TelegramLinkCode.Action action,
            Long targetDestinationId
    ) {
    }
}
