
package com.netpulse.netpulse_api.dto;

import java.time.LocalDateTime;

public class EndpointSummaryResponse {

    private Long endpointId;
    private String name;
    private String url;
    private String currentStatus;
    private Long lastResponseTimeMs;
    private LocalDateTime lastCheckedAt;

    // Create an endpoint summary response.
    public EndpointSummaryResponse(
            Long endpointId,
            String name,
            String url,
            String currentStatus,
            Long lastResponseTimeMs,
            LocalDateTime lastCheckedAt
    ) {
        this.endpointId = endpointId;
        this.name = name;
        this.url = url;
        this.currentStatus = currentStatus;
        this.lastResponseTimeMs = lastResponseTimeMs;
        this.lastCheckedAt = lastCheckedAt;
    }

    // Get endpoint ID.
    public Long getEndpointId() {
        return endpointId;
    }

    // Get endpoint name.
    public String getName() {
        return name;
    }

    // Get endpoint URL.
    public String getUrl() {
        return url;
    }

    // Get the latest health status.
    public String getCurrentStatus() {
        return currentStatus;
    }

    // Get the latest response time.
    public Long getLastResponseTimeMs() {
        return lastResponseTimeMs;
    }

    // Get the latest check timestamp.
    public LocalDateTime getLastCheckedAt() {
        return lastCheckedAt;
    }
}
