package com.netpulse.netpulse_api.service;

import java.util.Optional;

public interface TelegramPollingLock {

    Optional<Lease> tryAcquire(String botTokenHash);

    interface Lease extends AutoCloseable {
        @Override
        void close();
    }
}
