
package com.netpulse.netpulse_api.service;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.EndpointRepository;

@Service
public class ScheduledHealthCheckService {

    private static final Logger logger =
            LoggerFactory.getLogger(ScheduledHealthCheckService.class);

    private final EndpointRepository endpointRepository;
    private final EndpointCheckRepository endpointCheckRepository;
    private final EndpointCheckService endpointCheckService;

    public ScheduledHealthCheckService(
            EndpointRepository endpointRepository,
            EndpointCheckRepository endpointCheckRepository,
            EndpointCheckService endpointCheckService
    ) {
        this.endpointRepository = endpointRepository;
        this.endpointCheckRepository = endpointCheckRepository;
        this.endpointCheckService = endpointCheckService;
    }

    // Poll at the configured cadence and run checks only when each endpoint is due.
    @Scheduled(fixedRateString = "${netpulse.health-check.interval:600000}")
    public void checkDueEndpoints() {
        runHealthChecks(true);
    }

    // Manual runs intentionally check every endpoint, regardless of its schedule.
    public int runHealthChecks() {
        return runHealthChecks(false);
    }

    private int runHealthChecks(boolean onlyDueEndpoints) {

        List<Endpoint> endpoints = endpointRepository.findAll();

        logger.info(
                "Starting health checks for {} endpoints",
                endpoints.size()
        );

        int checkedCount = 0;
        LocalDateTime currentTime = LocalDateTime.now();

        for (Endpoint endpoint : endpoints) {
            try {
                if (onlyDueEndpoints && !isDue(endpoint, currentTime)) {
                    continue;
                }

                var result = endpointCheckService.checkEndpoint(endpoint);

                checkedCount++;

                logger.info(
                        "Endpoint '{}' (ID: {}) - Status: {}, Response Time: {} ms",
                        endpoint.getName(),
                        endpoint.getId(),
                        result.getStatus(),
                        result.getResponseTimeMs()
                );

            } catch (Exception exception) {
                logger.error(
                        "Failed to check endpoint '{}' (ID: {})",
                        endpoint.getName(),
                        endpoint.getId(),
                        exception
                );
            }
        }

        logger.info(
                "Health check cycle completed. Checked {} out of {} endpoints",
                checkedCount,
                endpoints.size()
        );

        return checkedCount;
    }

    private boolean isDue(Endpoint endpoint, LocalDateTime currentTime) {
        return endpointCheckRepository
                .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(endpoint.getId())
                .map(lastCheck -> !lastCheck.getCheckedAt()
                        .plusMinutes(endpoint.getCheckIntervalMinutes())
                        .isAfter(currentTime))
                .orElse(true);
    }
}
