
package com.netpulse.netpulse_api.dto;

import java.time.LocalDateTime;

public class EndpointCheckResult {

    private String status;
    private Integer httpStatusCode;
    private Long responseTimeMs;
    private String errorMessage;
    private LocalDateTime checkedAt;

    public EndpointCheckResult(
            String status,
            Integer httpStatusCode,
            Long responseTimeMs,
            String errorMessage,
            LocalDateTime checkedAt
    ) {
        this.status = status;
        this.httpStatusCode = httpStatusCode;
        this.responseTimeMs = responseTimeMs;
        this.errorMessage = errorMessage;
        this.checkedAt = checkedAt;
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
