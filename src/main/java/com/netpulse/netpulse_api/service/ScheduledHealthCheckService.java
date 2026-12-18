
package com.netpulse.netpulse_api.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointRepository;

@Service
public class ScheduledHealthCheckService {

    // Create a logger for this service.
    private static final Logger logger =
            LoggerFactory.getLogger(ScheduledHealthCheckService.class);

    private final EndpointRepository endpointRepository;
    private final EndpointCheckService endpointCheckService;

    // Inject the endpoint repository and health check service.
    public ScheduledHealthCheckService(
            EndpointRepository endpointRepository,
            EndpointCheckService endpointCheckService
    ) {
        this.endpointRepository = endpointRepository;
        this.endpointCheckService = endpointCheckService;
    }

    // Run health checks using the configured interval.
    @Scheduled(fixedRateString = "${netpulse.health-check.interval:60000}")
    public void checkAllEndpoints() {

        // Retrieve all registered endpoints from the database.
        List<Endpoint> endpoints = endpointRepository.findAll();

        // Log the beginning of a scheduled health check cycle.
        logger.info(
                "Starting scheduled health checks for {} endpoints",
                endpoints.size()
        );

        // Check each endpoint and save its result.
        for (Endpoint endpoint : endpoints) {
            try {
                // Perform the health check and persist the result.
                var result = endpointCheckService.checkEndpoint(endpoint);

                // Log the health check result.
                logger.info(
                        "Endpoint '{}' (ID: {}) - Status: {}, Response Time: {} ms",
                        endpoint.getName(),
                        endpoint.getId(),
                        result.getStatus(),
                        result.getResponseTimeMs()
                );

            } catch (Exception exception) {

                // Log unexpected errors without stopping other checks.
                logger.error(
                        "Failed to check endpoint '{}' (ID: {})",
                        endpoint.getName(),
                        endpoint.getId(),
                        exception
                );
            }
        }

        // Log the end of the scheduled health check cycle.
        logger.info("Scheduled health check cycle completed");
    }
}
