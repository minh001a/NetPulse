
package com.netpulse.netpulse_api.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointRepository;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.EndpointCheck;
import com.netpulse.netpulse_api.dto.DashboardSummaryResponse;

@Service
public class DashboardService {

    private final EndpointRepository endpointRepository;
    private final EndpointCheckRepository endpointCheckRepository;

    // Inject the repositories required for dashboard statistics.
    public DashboardService(
            EndpointRepository endpointRepository,
            EndpointCheckRepository endpointCheckRepository
    ) {
        this.endpointRepository = endpointRepository;
        this.endpointCheckRepository = endpointCheckRepository;
    }

    // Calculate dashboard statistics using the latest check of each endpoint.
    public DashboardSummaryResponse getDashboardSummary() {

        // Retrieve all registered endpoints.
        List<Endpoint> endpoints = endpointRepository.findAll();

        // Initialize dashboard counters.
        long totalEndpoints = endpoints.size();
        long upEndpoints = 0;
        long downEndpoints = 0;
        long unknownEndpoints = 0;

        // Count endpoints based on their latest health check.
        for (Endpoint endpoint : endpoints) {

            // Retrieve the latest health check for this endpoint.
            EndpointCheck latestCheck = endpointCheckRepository
                    .findFirstByEndpointIdOrderByCheckedAtDescIdDesc(endpoint.getId())
                    .orElse(null);

            // Count endpoints that have never been checked.
            if (latestCheck == null) {
                unknownEndpoints++;
                continue;
            }

            // Count endpoints based on their latest status.
            if ("UP".equals(latestCheck.getStatus())) {
                upEndpoints++;
            } else if ("DOWN".equals(latestCheck.getStatus())) {
                downEndpoints++;
            } else {
                unknownEndpoints++;
            }
        }

        // Return the calculated dashboard statistics.
        return new DashboardSummaryResponse(
                totalEndpoints,
                upEndpoints,
                downEndpoints,
                unknownEndpoints
        );
    }
}
