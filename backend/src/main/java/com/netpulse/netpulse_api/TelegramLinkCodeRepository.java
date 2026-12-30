package com.netpulse.netpulse_api;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelegramLinkCodeRepository
        extends JpaRepository<TelegramLinkCode, Long> {

    Optional<TelegramLinkCode> findByCodeHash(String codeHash);

    Optional<TelegramLinkCode>
            findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                    String codeHash,
                    LocalDateTime now
            );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TelegramLinkCode linkCode
            set linkCode.consumedAt = :consumedAt
            where linkCode.id = :id
                and linkCode.consumedAt is null
                and linkCode.expiresAt > :consumedAt
            """)
    int consumeIfAvailable(
            @Param("id") Long id,
            @Param("consumedAt") LocalDateTime consumedAt
    );

    long deleteByExpiresAtBefore(LocalDateTime now);
}
