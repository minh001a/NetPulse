package com.netpulse.netpulse_api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointCheck;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.EndpointRepository;
import com.netpulse.netpulse_api.dto.EndpointCheckResult;

@ExtendWith(MockitoExtension.class)
class EndpointCheckServiceTests {

    @Mock
    private EndpointHealthCheckService healthCheckService;

    @Mock
    private EndpointCheckRepository endpointCheckRepository;

    @Mock
    private EndpointRepository endpointRepository;

    @Mock
    private TelegramNotificationService telegramNotificationService;

    private EndpointCheckService endpointCheckService;

    private Endpoint endpoint;

    @BeforeEach
    void setUp() {
        endpoint = org.mockito.Mockito.mock(Endpoint.class);
        when(endpoint.getId()).thenReturn(7L);
        org.mockito.Mockito.lenient().when(endpoint.getName()).thenReturn("API");
        when(endpoint.getUrl()).thenReturn("https://example.com");
        org.mockito.Mockito.lenient().when(endpointRepository.findByIdForUpdate(7L))
                .thenReturn(Optional.of(endpoint));
        endpointCheckService = new EndpointCheckService(
                healthCheckService,
                endpointCheckRepository,
                endpointRepository,
                telegramNotificationService
        );
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void sendsFailureAlertAfterUpToDownTransitionCommits() {
        EndpointCheck previous = previousCheck("UP");
        EndpointCheckResult result = result("DOWN");
        when(endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(7L))
                .thenReturn(Optional.of(previous));
        when(healthCheckService.checkEndpoint(endpoint.getUrl()))
                .thenReturn(result);

        assertEquals(result, endpointCheckService.checkEndpoint(endpoint));
        verify(endpointCheckRepository).save(any(EndpointCheck.class));
        verifyNoInteractions(telegramNotificationService);

        commitSynchronizations();

        verify(telegramNotificationService)
                .notifyStatusChange(endpoint, "UP", result);
    }

    @Test
    void sendsRecoveryNotificationAfterDownToUpTransitionCommits() {
        EndpointCheck previous = previousCheck("DOWN");
        EndpointCheckResult result = result("UP");
        when(endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(7L))
                .thenReturn(Optional.of(previous));
        when(healthCheckService.checkEndpoint(endpoint.getUrl()))
                .thenReturn(result);

        endpointCheckService.checkEndpoint(endpoint);
        commitSynchronizations();

        verify(telegramNotificationService)
                .notifyStatusChange(endpoint, "DOWN", result);
    }

    @Test
    void firstCheckDoesNotNotify() {
        when(endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(7L))
                .thenReturn(Optional.empty());
        when(healthCheckService.checkEndpoint(endpoint.getUrl()))
                .thenReturn(result("UP"));

        endpointCheckService.checkEndpoint(endpoint);
        commitSynchronizations();

        verifyNoInteractions(telegramNotificationService);
    }

    @Test
    void repeatedStatusDoesNotNotify() {
        when(endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(7L))
                .thenReturn(Optional.of(previousCheck("DOWN")));
        when(healthCheckService.checkEndpoint(endpoint.getUrl()))
                .thenReturn(result("DOWN"));

        endpointCheckService.checkEndpoint(endpoint);
        commitSynchronizations();

        verifyNoInteractions(telegramNotificationService);
    }

    @Test
    void notificationFailureDoesNotFailHealthCheck() {
        EndpointCheckResult result = result("DOWN");
        when(endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(7L))
                .thenReturn(Optional.of(previousCheck("UP")));
        when(healthCheckService.checkEndpoint(endpoint.getUrl()))
                .thenReturn(result);
        doThrow(new IllegalStateException("Telegram unavailable"))
                .when(telegramNotificationService)
                .notifyStatusChange(endpoint, "UP", result);

        assertEquals(result, endpointCheckService.checkEndpoint(endpoint));
        commitSynchronizations();

        verify(telegramNotificationService)
                .notifyStatusChange(endpoint, "UP", result);
    }

    @Test
    void concurrentChecksForOneEndpointNotifyOnlyOnceForOneTransition()
            throws Exception {
        ReentrantLock lock = new ReentrantLock();
        CountDownLatch firstCheckStarted = new CountDownLatch(1);
        CountDownLatch secondLockAttempted = new CountDownLatch(1);
        CountDownLatch allowFirstCheckToFinish = new CountDownLatch(1);
        AtomicInteger checkCount = new AtomicInteger();
        AtomicInteger lockCallCount = new AtomicInteger();
        when(endpointRepository.findByIdForUpdate(7L)).thenAnswer(invocation -> {
            if (lockCallCount.incrementAndGet() == 2) {
                secondLockAttempted.countDown();
            }
            lock.lock();
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            lock.unlock();
                        }
                    }
            );
            return Optional.of(endpoint);
        });

        AtomicReference<EndpointCheck> latest =
                new AtomicReference<>(previousCheck("UP"));
        when(endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(7L))
                .thenAnswer(invocation -> Optional.of(latest.get()));
        when(endpointCheckRepository.save(any(EndpointCheck.class)))
                .thenAnswer(invocation -> {
                    EndpointCheck saved = invocation.getArgument(0);
                    latest.set(saved);
                    return saved;
                });

        when(healthCheckService.checkEndpoint(anyString())).thenAnswer(invocation -> {
            if (checkCount.incrementAndGet() == 1) {
                firstCheckStarted.countDown();
                if (!allowFirstCheckToFinish.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Timed out waiting to finish first check");
                }
            }
            return result("DOWN");
        });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<EndpointCheckResult> first = executor.submit(
                    () -> runInTransaction(endpoint)
            );
            assertTrue(firstCheckStarted.await(5, TimeUnit.SECONDS));

            Future<EndpointCheckResult> second = executor.submit(
                    () -> runInTransaction(endpoint)
            );
            assertTrue(secondLockAttempted.await(5, TimeUnit.SECONDS));
            allowFirstCheckToFinish.countDown();

            assertEquals("DOWN", first.get(5, TimeUnit.SECONDS).getStatus());
            assertEquals("DOWN", second.get(5, TimeUnit.SECONDS).getStatus());
            verify(telegramNotificationService,
                    org.mockito.Mockito.times(1))
                    .notifyStatusChange(
                            eq(endpoint),
                            eq("UP"),
                            any(EndpointCheckResult.class)
                    );
        } finally {
            allowFirstCheckToFinish.countDown();
            executor.shutdownNow();
        }
    }

    private EndpointCheckResult runInTransaction(Endpoint checkedEndpoint) {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            EndpointCheckResult result =
                    endpointCheckService.checkEndpoint(checkedEndpoint);
            commitSynchronizations();
            return result;
        } finally {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.clearSynchronization();
            }
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    private void commitSynchronizations() {
        for (TransactionSynchronization synchronization
                : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }
        for (TransactionSynchronization synchronization
                : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCompletion(
                    TransactionSynchronization.STATUS_COMMITTED
            );
        }
    }

    private EndpointCheck previousCheck(String status) {
        return new EndpointCheck(
                endpoint,
                status,
                null,
                10L,
                null,
                LocalDateTime.now().minusMinutes(1)
        );
    }

    private EndpointCheckResult result(String status) {
        return new EndpointCheckResult(
                status,
                "UP".equals(status) ? 200 : 503,
                12L,
                null,
                LocalDateTime.now()
        );
    }
}
