
package com.netpulse.netpulse_api.dto;

public class DashboardSummaryResponse {

    private long totalEndpoints;
    private long upEndpoints;
    private long downEndpoints;
    private long unknownEndpoints;

    // Create a dashboard summary response.
    public DashboardSummaryResponse(
            long totalEndpoints,
            long upEndpoints,
            long downEndpoints,
            long unknownEndpoints
    ) {
        this.totalEndpoints = totalEndpoints;
        this.upEndpoints = upEndpoints;
        this.downEndpoints = downEndpoints;
        this.unknownEndpoints = unknownEndpoints;
    }

    // Get total number of endpoints.
    public long getTotalEndpoints() {
        return totalEndpoints;
    }

    // Get number of UP endpoints.
    public long getUpEndpoints() {
        return upEndpoints;
    }

    // Get number of DOWN endpoints.
    public long getDownEndpoints() {
        return downEndpoints;
    }

    // Get number of UNKNOWN endpoints.
    public long getUnknownEndpoints() {
        return unknownEndpoints;
    }
}
