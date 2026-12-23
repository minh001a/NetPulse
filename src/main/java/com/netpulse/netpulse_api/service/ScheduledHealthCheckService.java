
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

    private static final Logger logger =
            LoggerFactory.getLogger(ScheduledHealthCheckService.class);

    private final EndpointRepository endpointRepository;
    private final EndpointCheckService endpointCheckService;

    public ScheduledHealthCheckService(
            EndpointRepository endpointRepository,
            EndpointCheckService endpointCheckService
    ) {
        this.endpointRepository = endpointRepository;
        this.endpointCheckService = endpointCheckService;
    }

    // Automatically run health checks every configured interval.
    @Scheduled(fixedRateString = "${netpulse.health-check.interval:600000}")
    public void checkAllEndpoints() {
        runHealthChecks();
    }

    // Run health checks manually or through the scheduler.
    public int runHealthChecks() {

        List<Endpoint> endpoints = endpointRepository.findAll();

        logger.info(
                "Starting health checks for {} endpoints",
                endpoints.size()
        );

        int checkedCount = 0;

        for (Endpoint endpoint : endpoints) {
            try {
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
}
