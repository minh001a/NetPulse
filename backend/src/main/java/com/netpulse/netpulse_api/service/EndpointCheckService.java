
package com.netpulse.netpulse_api.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointCheck;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.dto.EndpointCheckResult;
import com.netpulse.netpulse_api.dto.EndpointCheckResponse;
import com.netpulse.netpulse_api.dto.EndpointSummaryResponse;

@Service
public class EndpointCheckService {

    private final EndpointHealthCheckService healthCheckService;
    private final EndpointCheckRepository endpointCheckRepository;

    // Inject the health check service and repository.
    public EndpointCheckService(
            EndpointHealthCheckService healthCheckService,
            EndpointCheckRepository endpointCheckRepository
    ) {
        this.healthCheckService = healthCheckService;
        this.endpointCheckRepository = endpointCheckRepository;
    }

    // Check an endpoint and save the result to the database.
    public EndpointCheckResult checkEndpoint(Endpoint endpoint) {

        // Perform the actual HTTP health check.
        EndpointCheckResult result =
                healthCheckService.checkEndpoint(endpoint.getUrl());

        // Convert the result DTO into a database entity.
        EndpointCheck check = new EndpointCheck(
                endpoint,
                result.getStatus(),
                result.getHttpStatusCode(),
                result.getResponseTimeMs(),
                result.getErrorMessage(),
                result.getCheckedAt()
        );

        // Persist the health check record in MySQL.
        endpointCheckRepository.save(check);

        // Return the original result to the API caller.
        return result;
    }

    // Retrieve health check history for an endpoint.
    public List<EndpointCheckResponse> getEndpointCheckHistory(Long endpointId) {

        // Find all health checks, ordered from newest to oldest.
        return endpointCheckRepository
                .findByEndpointIdOrderByCheckedAtDesc(endpointId)
                .stream()

                // Convert each database entity into a response DTO.
                .map(check -> new EndpointCheckResponse(
                        check.getId(),
                        check.getEndpoint().getId(),
                        check.getStatus(),
                        check.getHttpStatusCode(),
                        check.getResponseTimeMs(),
                        check.getErrorMessage(),
                        check.getCheckedAt()
                ))
                .toList();
    }

    // Retrieve the latest health check result for an endpoint.
    public EndpointCheckResponse getLatestEndpointCheck(Long endpointId) {

        // Find the most recent health check from the database.
        EndpointCheck check = endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDesc(endpointId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No health check history found"
                ));

        // Convert the database entity into a response DTO.
        return new EndpointCheckResponse(
                check.getId(),
                check.getEndpoint().getId(),
                check.getStatus(),
                check.getHttpStatusCode(),
                check.getResponseTimeMs(),
                check.getErrorMessage(),
                check.getCheckedAt()
        );
    }

    // Retrieve an endpoint summary using its latest health check.
    public EndpointSummaryResponse getEndpointSummary(Endpoint endpoint) {

        // Find the latest health check for this endpoint.
        EndpointCheck latestCheck = endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDesc(endpoint.getId())
                .orElse(null);

        // Return summary without health check data if no check exists.
        if (latestCheck == null) {
            return new EndpointSummaryResponse(
                    endpoint.getId(),
                    endpoint.getName(),
                    endpoint.getUrl(),
                    "UNKNOWN",
                    null,
                    null
            );
        }

        // Return endpoint information and its latest health check.
        return new EndpointSummaryResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl(),
                latestCheck.getStatus(),
                latestCheck.getResponseTimeMs(),
                latestCheck.getCheckedAt()
        );
    }
}
