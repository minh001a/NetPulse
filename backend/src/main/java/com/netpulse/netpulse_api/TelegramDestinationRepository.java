package com.netpulse.netpulse_api;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelegramDestinationRepository
        extends JpaRepository<TelegramDestination, Long> {

    List<TelegramDestination> findAllByActiveTrue();

    boolean existsByChatId(String chatId);

    boolean existsByChatIdAndIdNot(String chatId, Long id);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select destination
            from TelegramDestination destination
            where destination.id = :id
            """)
    Optional<TelegramDestination> findByIdForUpdate(@Param("id") Long id);
}
