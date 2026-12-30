
package com.netpulse.netpulse_api.service;

import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointCheck;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.EndpointRepository;
import com.netpulse.netpulse_api.dto.EndpointCheckResult;
import com.netpulse.netpulse_api.dto.EndpointCheckResponse;
import com.netpulse.netpulse_api.dto.EndpointSummaryResponse;

@Service
public class EndpointCheckService {

    private static final Logger logger =
            LoggerFactory.getLogger(EndpointCheckService.class);

    private final EndpointHealthCheckService healthCheckService;
    private final EndpointCheckRepository endpointCheckRepository;
    private final EndpointRepository endpointRepository;
    private final TelegramNotificationService telegramNotificationService;

    public EndpointCheckService(
            EndpointHealthCheckService healthCheckService,
            EndpointCheckRepository endpointCheckRepository,
            EndpointRepository endpointRepository,
            TelegramNotificationService telegramNotificationService
    ) {
        this.healthCheckService = healthCheckService;
        this.endpointCheckRepository = endpointCheckRepository;
        this.endpointRepository = endpointRepository;
        this.telegramNotificationService = telegramNotificationService;
    }

    @Transactional
    public EndpointCheckResult checkEndpoint(Endpoint endpoint) {
        Endpoint lockedEndpoint = endpointRepository
                .findByIdForUpdate(endpoint.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Endpoint not found"
                ));

        EndpointCheck previousCheck = endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(
                        lockedEndpoint.getId()
                )
                .orElse(null);

        EndpointCheckResult result =
                healthCheckService.checkEndpoint(lockedEndpoint.getUrl());

        EndpointCheck check = new EndpointCheck(
                lockedEndpoint,
                result.getStatus(),
                result.getHttpStatusCode(),
                result.getResponseTimeMs(),
                result.getErrorMessage(),
                result.getCheckedAt()
        );

        endpointCheckRepository.save(check);

        if (previousCheck != null
                && !Objects.equals(previousCheck.getStatus(), result.getStatus())) {
            registerStatusChangeNotification(
                    lockedEndpoint,
                    previousCheck.getStatus(),
                    result
            );
        }

        return result;
    }

    private void registerStatusChangeNotification(
            Endpoint endpoint,
            String previousStatus,
            EndpointCheckResult result
    ) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            telegramNotificationService.notifyStatusChange(
                                    endpoint,
                                    previousStatus,
                                    result
                            );
                        } catch (RuntimeException exception) {
                            logger.error(
                                    "Failed to process Telegram notification for endpoint '{}' (ID: {})",
                                    endpoint.getName(),
                                    endpoint.getId(),
                                    exception
                            );
                        }
                    }
                }
        );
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
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(endpointId)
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
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(
                        endpoint.getId()
                )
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
