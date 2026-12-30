package com.netpulse.netpulse_api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.TelegramDestinationRepository;
import com.netpulse.netpulse_api.TelegramDestination;
import com.netpulse.netpulse_api.TelegramLinkCode;
import com.netpulse.netpulse_api.TelegramLinkCodeRepository;

class TelegramLinkCodeServiceTests {

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    private TelegramLinkCodeRepository linkCodeRepository;
    private TelegramDestinationRepository destinationRepository;
    private TelegramLinkCodeService linkCodeService;

    @BeforeEach
    void setUp() {
        linkCodeRepository = mock(TelegramLinkCodeRepository.class);
        destinationRepository = mock(TelegramDestinationRepository.class);
        when(linkCodeRepository.save(any(TelegramLinkCode.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        linkCodeService = new TelegramLinkCodeService(
                linkCodeRepository,
                destinationRepository
        );
    }

    @Test
    void generatesHashedAddCodeThatExpiresInFiveMinutes() throws Exception {
        LocalDateTime beforeGeneration = LocalDateTime.now();

        TelegramLinkCodeService.GeneratedLinkCode generated =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);

        LocalDateTime afterGeneration = LocalDateTime.now();
        org.mockito.ArgumentCaptor<TelegramLinkCode> savedCode =
                org.mockito.ArgumentCaptor.forClass(TelegramLinkCode.class);
        verify(linkCodeRepository).save(savedCode.capture());

        TelegramLinkCode stored = savedCode.getValue();
        assertEquals(32, generated.code().length());
        assertEquals(stored.getCreatedAt().plusMinutes(5), generated.expiresAt());
        assertFalse(stored.getCreatedAt().isBefore(beforeGeneration));
        assertFalse(stored.getCreatedAt().isAfter(afterGeneration));
        assertEquals(generated.expiresAt(), stored.getExpiresAt());
        assertEquals(TelegramLinkCode.Action.ADD, stored.getAction());
        assertNull(stored.getTargetDestinationId());
        assertEquals(sha256(generated.code()), stored.getCodeHash());
        assertNotEquals(generated.code(), stored.getCodeHash());
        assertFalse(generated.toString().contains(generated.code()));
    }

    @Test
    void rejectsExpiredCode() {
        when(linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        anyString(),
                        any(LocalDateTime.class)
                ))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.consumeCode("expired-code")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsAlreadyConsumedCodeWhenAtomicConsumeLosesRace() {
        TelegramLinkCode stored = codeFor(
                "unused-at-read",
                TelegramLinkCode.Action.ADD,
                null
        );
        when(linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        anyString(),
                        any(LocalDateTime.class)
                ))
                .thenReturn(Optional.of(stored));
        when(linkCodeRepository.consumeIfAvailable(
                any(),
                any(LocalDateTime.class)
        )).thenReturn(0);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.consumeCode("valid-looking-code")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsBlankCodeWithoutLookingItUp() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.consumeCode(" ")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        org.mockito.Mockito.verifyNoInteractions(linkCodeRepository);
    }

    @Test
    void rejectsUnknownCode() {
        when(linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        anyString(),
                        any(LocalDateTime.class)
                ))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.consumeCode("unknown-code")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void generatesAndConsumesAddCode() {
        TelegramLinkCodeService.GeneratedLinkCode generated =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        TelegramLinkCode stored = codeFor(
                sha256(generated.code()),
                TelegramLinkCode.Action.ADD,
                null
        );
        when(linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        anyString(),
                        any(LocalDateTime.class)
                ))
                .thenReturn(Optional.of(stored));
        when(linkCodeRepository.consumeIfAvailable(
                any(),
                any(LocalDateTime.class)
        )).thenReturn(1);

        TelegramLinkCodeService.ConsumedLinkCode consumed =
                linkCodeService.consumeCode(generated.code());

        assertEquals(TelegramLinkCode.Action.ADD, consumed.action());
        assertNull(consumed.targetDestinationId());
    }

    @Test
    void requiresAnExistingTargetForReplaceGenerationAndConsumption() {
        when(destinationRepository.existsById(12L)).thenReturn(false);

        ResponseStatusException missingDestination = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        12L
                )
        );
        assertEquals(HttpStatus.NOT_FOUND, missingDestination.getStatusCode());

        when(destinationRepository.existsById(12L)).thenReturn(true);
        when(destinationRepository.findByIdForUpdate(12L))
                .thenReturn(Optional.of(mock(TelegramDestination.class)));
        TelegramLinkCodeService.GeneratedLinkCode generated =
                linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        12L
                );
        TelegramLinkCode stored = codeFor(
                sha256(generated.code()),
                TelegramLinkCode.Action.REPLACE,
                12L
        );
        when(linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        anyString(),
                        any(LocalDateTime.class)
                ))
                .thenReturn(Optional.of(stored));
        when(linkCodeRepository.consumeIfAvailable(
                any(),
                any(LocalDateTime.class)
        )).thenReturn(1);

        TelegramLinkCodeService.ConsumedLinkCode consumed =
                linkCodeService.consumeCode(generated.code());

        assertEquals(TelegramLinkCode.Action.REPLACE, consumed.action());
        assertEquals(12L, consumed.targetDestinationId());
        verify(destinationRepository, org.mockito.Mockito.times(2))
                .existsById(12L);
        verify(destinationRepository).findByIdForUpdate(12L);
    }

    @Test
    void rejectsInvalidActionTargetCombinations() {
        ResponseStatusException addWithTarget = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.generateCode(
                        TelegramLinkCode.Action.ADD,
                        12L
                )
        );
        ResponseStatusException replaceWithoutTarget = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        null
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, addWithTarget.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, replaceWithoutTarget.getStatusCode());
    }

    @Test
    void concurrentRequestsCanConsumeCodeOnlyOnce() throws Exception {
        TelegramLinkCode stored = codeFor(
                sha256("concurrent-code"),
                TelegramLinkCode.Action.ADD,
                null
        );
        CountDownLatch bothReads = new CountDownLatch(2);
        when(linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        anyString(),
                        any(LocalDateTime.class)
                ))
                .thenAnswer(invocation -> {
                    bothReads.countDown();
                    assertTrue(bothReads.await(2, TimeUnit.SECONDS));
                    return Optional.of(stored);
                });

        AtomicBoolean consumed = new AtomicBoolean();
        AtomicInteger successfulConsumes = new AtomicInteger();
        when(linkCodeRepository.consumeIfAvailable(
                any(),
                any(LocalDateTime.class)
        )).thenAnswer(invocation ->
                consumed.compareAndSet(false, true) ? 1 : 0
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(
                    () -> tryConsume("concurrent-code", successfulConsumes)
            );
            Future<Boolean> second = executor.submit(
                    () -> tryConsume("concurrent-code", successfulConsumes)
            );

            assertTrue(first.get(3, TimeUnit.SECONDS)
                    ^ second.get(3, TimeUnit.SECONDS));
            assertEquals(1, successfulConsumes.get());
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean tryConsume(String code, AtomicInteger successfulConsumes) {
        try {
            linkCodeService.consumeCode(code);
            successfulConsumes.incrementAndGet();
            return true;
        } catch (ResponseStatusException exception) {
            return false;
        }
    }

    private static TelegramLinkCode codeFor(
            String codeHash,
            TelegramLinkCode.Action action,
            Long targetDestinationId
    ) {
        LocalDateTime now = LocalDateTime.now();
        TelegramLinkCode code = new TelegramLinkCode(
                codeHash,
                now.plusMinutes(5),
                action,
                targetDestinationId,
                now
        );
        ReflectionTestUtils.setField(code, "id", (long) NEXT_ID.getAndIncrement());
        return code;
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

}
