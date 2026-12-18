
package com.netpulse.netpulse_api;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "endpoint_checks")
public class EndpointCheck {

    // Primary key of the health check record.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Many health check records can belong to one endpoint.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "endpoint_id", nullable = false)
    private Endpoint endpoint;

    // Health status: UP or DOWN.
    @Column(nullable = false, length = 20)
    private String status;

    // HTTP status code; null if no HTTP response was received.
    private Integer httpStatusCode;

    // Time taken to complete the health check, in milliseconds.
    private Long responseTimeMs;

    // Error details when the health check fails.
    @Column(length = 1000)
    private String errorMessage;

    // Time when the health check was performed.
    @Column(nullable = false)
    private LocalDateTime checkedAt;

    // JPA requires a no-argument constructor.
    protected EndpointCheck() {
    }

    // Create a health check record associated with an endpoint.
    public EndpointCheck(
            Endpoint endpoint,
            String status,
            Integer httpStatusCode,
            Long responseTimeMs,
            String errorMessage,
            LocalDateTime checkedAt
    ) {
        this.endpoint = endpoint;
        this.status = status;
        this.httpStatusCode = httpStatusCode;
        this.responseTimeMs = responseTimeMs;
        this.errorMessage = errorMessage;
        this.checkedAt = checkedAt;
    }

    public Long getId() {
        return id;
    }

    public Endpoint getEndpoint() {
        return endpoint;
    }

    public String getStatus() {
        return status;
    }

    public Integer getHttpStatusCode() {
        return httpStatusCode;
    }

    public Long getResponseTimeMs() {
        return responseTimeMs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }
}
