
package com.netpulse.netpulse_api;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EndpointRepository
        extends JpaRepository<Endpoint, Long> {

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select endpoint from Endpoint endpoint where endpoint.id = :id")
    Optional<Endpoint> findByIdForUpdate(@Param("id") Long id);
}
