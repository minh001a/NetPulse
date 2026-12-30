
package com.netpulse.netpulse_api;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EndpointCheckRepository
        extends JpaRepository<EndpointCheck, Long> {

    // Retrieve health check history, newest records first.
    List<EndpointCheck> findByEndpointIdOrderByCheckedAtDesc(Long endpointId);

    // Retrieve the latest health check for an endpoint.
    Optional<EndpointCheck> findFirstByEndpointIdOrderByCheckedAtDescIdDesc(
            Long endpointId
    );

    // Delete all health check records belonging to an endpoint.
    void deleteByEndpointId(Long endpointId);
}
