package com.netpulse.netpulse_api.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.web.client.ResourceAccessException;

import com.netpulse.netpulse_api.TelegramPollingState;
import com.netpulse.netpulse_api.TelegramPollingStateRepository;
import com.netpulse.netpulse_api.TelegramUpdate;

class TelegramUpdatePollerTests {

    private static final String BOT_TOKEN = "123456:TEST_TOKEN";
    private static final String BOT_TOKEN_HASH = sha256(BOT_TOKEN);

    @Test
    void usesPersistedOffsetAndProcessesUpdatesInAscendingOrder() {
        TelegramBotClient client = mock(TelegramBotClient.class);
        TelegramPollingStateRepository stateRepository =
                mock(TelegramPollingStateRepository.class);
        TelegramUpdateProcessor processor =
                mock(TelegramUpdateProcessor.class);
        TelegramPollingLock lock = mock(TelegramPollingLock.class);
        TelegramPollingLock.Lease lease = () -> {};
        TelegramPollingState state = new TelegramPollingState(BOT_TOKEN_HASH);
        state.markProcessed(41);
        when(lock.tryAcquire(BOT_TOKEN_HASH)).thenReturn(Optional.of(lease));
        when(stateRepository.findByBotTokenHash(BOT_TOKEN_HASH))
                .thenReturn(Optional.of(state));
        TelegramUpdate later = update(44);
        TelegramUpdate earlier = update(43);
        when(client.getUpdates(42L)).thenReturn(List.of(later, earlier));

        TelegramUpdatePoller poller = poller(
                client,
                stateRepository,
                processor,
                lock,
                true
        );
        poller.pollUpdates();

        InOrder inOrder = inOrder(processor);
        inOrder.verify(processor).processUpdate(BOT_TOKEN_HASH, earlier);
        inOrder.verify(processor).processUpdate(BOT_TOKEN_HASH, later);
        verify(client).getUpdates(42L);
    }

    @Test
    void doesNotPollWhenDisabled() {
        TelegramBotClient client = mock(TelegramBotClient.class);
        TelegramPollingStateRepository stateRepository =
                mock(TelegramPollingStateRepository.class);
        TelegramUpdateProcessor processor =
                mock(TelegramUpdateProcessor.class);
        TelegramPollingLock lock = mock(TelegramPollingLock.class);

        poller(client, stateRepository, processor, lock, false).pollUpdates();

        verify(lock, never()).tryAcquire(anyString());
        verify(client, never()).getUpdates(null);
    }

    @Test
    void skipsPollWhenAnotherInstanceHoldsTheDatabaseLock() {
        TelegramBotClient client = mock(TelegramBotClient.class);
        TelegramPollingStateRepository stateRepository =
                mock(TelegramPollingStateRepository.class);
        TelegramUpdateProcessor processor =
                mock(TelegramUpdateProcessor.class);
        TelegramPollingLock lock = mock(TelegramPollingLock.class);
        when(lock.tryAcquire(BOT_TOKEN_HASH)).thenReturn(Optional.empty());

        poller(client, stateRepository, processor, lock, true).pollUpdates();

        verify(client, never()).getUpdates(null);
        verifyNoInteractions(stateRepository, processor);
    }

    @Test
    void preventsOverlappingPollCallsInOneInstance() throws Exception {
        TelegramBotClient client = mock(TelegramBotClient.class);
        TelegramPollingStateRepository stateRepository =
                mock(TelegramPollingStateRepository.class);
        TelegramUpdateProcessor processor =
                mock(TelegramUpdateProcessor.class);
        TelegramPollingLock lock = mock(TelegramPollingLock.class);
        when(lock.tryAcquire(BOT_TOKEN_HASH))
                .thenReturn(Optional.of(() -> {}));
        when(stateRepository.findByBotTokenHash(BOT_TOKEN_HASH))
                .thenReturn(Optional.empty());

        CountDownLatch pollEntered = new CountDownLatch(1);
        CountDownLatch finishPoll = new CountDownLatch(1);
        when(client.getUpdates(null)).thenAnswer(invocation -> {
            pollEntered.countDown();
            assertTrue(finishPoll.await(3, TimeUnit.SECONDS));
            return List.of();
        });

        TelegramUpdatePoller poller = poller(
                client,
                stateRepository,
                processor,
                lock,
                true
        );
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> inProgress = executor.submit(poller::pollUpdates);
            assertTrue(pollEntered.await(3, TimeUnit.SECONDS));
            poller.pollUpdates();
            finishPoll.countDown();
            inProgress.get(3, TimeUnit.SECONDS);
        } finally {
            finishPoll.countDown();
            executor.shutdownNow();
        }

        verify(client).getUpdates(null);
    }

    @Test
    void telegramFailureDoesNotProcessUpdates() {
        TelegramBotClient client = mock(TelegramBotClient.class);
        TelegramPollingStateRepository stateRepository =
                mock(TelegramPollingStateRepository.class);
        TelegramUpdateProcessor processor =
                mock(TelegramUpdateProcessor.class);
        TelegramPollingLock lock = mock(TelegramPollingLock.class);
        when(lock.tryAcquire(BOT_TOKEN_HASH))
                .thenReturn(Optional.of(() -> {}));
        when(stateRepository.findByBotTokenHash(BOT_TOKEN_HASH))
                .thenReturn(Optional.empty());
        when(client.getUpdates(null))
                .thenThrow(new ResourceAccessException("network unavailable"));

        poller(client, stateRepository, processor, lock, true).pollUpdates();

        verify(processor, never()).processUpdate(
                anyString(),
                org.mockito.ArgumentMatchers.any()
        );
    }

    private static TelegramUpdatePoller poller(
            TelegramBotClient client,
            TelegramPollingStateRepository stateRepository,
            TelegramUpdateProcessor processor,
            TelegramPollingLock lock,
            boolean enabled
    ) {
        return new TelegramUpdatePoller(
                client,
                stateRepository,
                processor,
                lock,
                BOT_TOKEN,
                enabled
        );
    }

    private static TelegramUpdate update(long id) {
        return new TelegramUpdate(id, null);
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
