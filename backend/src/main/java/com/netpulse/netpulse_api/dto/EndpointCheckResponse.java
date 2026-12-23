
package com.netpulse.netpulse_api.dto;

import java.time.LocalDateTime;

public class EndpointCheckResponse {

    // Unique ID of this health check record.
    private Long id;

    // ID of the endpoint being checked.
    private Long endpointId;

    // Health status: UP or DOWN.
    private String status;

    // HTTP status code returned by the endpoint.
    private Integer httpStatusCode;

    // Time taken to complete the health check.
    private Long responseTimeMs;

    // Error details when the health check fails.
    private String errorMessage;

    // Timestamp when the health check was performed.
    private LocalDateTime checkedAt;

    // Initialize the response with health check data.
    public EndpointCheckResponse(
            Long id,
            Long endpointId,
            String status,
            Integer httpStatusCode,
            Long responseTimeMs,
            String errorMessage,
            LocalDateTime checkedAt
    ) {
        this.id = id;
        this.endpointId = endpointId;
        this.status = status;
        this.httpStatusCode = httpStatusCode;
        this.responseTimeMs = responseTimeMs;
        this.errorMessage = errorMessage;
        this.checkedAt = checkedAt;
    }

    public Long getId() { return id; }
    public Long getEndpointId() { return endpointId; }
    public String getStatus() { return status; }
    public Integer getHttpStatusCode() { return httpStatusCode; }
    public Long getResponseTimeMs() { return responseTimeMs; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCheckedAt() { return checkedAt; }
}
