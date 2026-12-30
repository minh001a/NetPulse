package com.netpulse.netpulse_api;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface TelegramPollingStateRepository
        extends JpaRepository<TelegramPollingState, Long> {

    Optional<TelegramPollingState> findByBotTokenHash(String botTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select pollingState
            from TelegramPollingState pollingState
            where pollingState.botTokenHash = :botTokenHash
            """)
    Optional<TelegramPollingState> findByBotTokenHashForUpdate(
            @Param("botTokenHash") String botTokenHash
    );
}
