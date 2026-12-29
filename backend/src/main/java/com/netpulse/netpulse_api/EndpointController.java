
package com.netpulse.netpulse_api;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.netpulse.netpulse_api.dto.EndpointCheckResult;
import com.netpulse.netpulse_api.dto.EndpointCheckResponse;
import com.netpulse.netpulse_api.dto.EndpointRequest;
import com.netpulse.netpulse_api.dto.EndpointResponse;
import com.netpulse.netpulse_api.dto.EndpointSummaryResponse;
import com.netpulse.netpulse_api.service.EndpointService;
import com.netpulse.netpulse_api.service.EndpointCheckService;
import com.netpulse.netpulse_api.service.ScheduledHealthCheckService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/endpoints")
public class EndpointController {

    private final EndpointService endpointService;
    private final EndpointCheckService endpointCheckService;
    private final ScheduledHealthCheckService scheduledHealthCheckService;

    public EndpointController(
            EndpointService endpointService,
            EndpointCheckService endpointCheckService,
            ScheduledHealthCheckService scheduledHealthCheckService
    ) {
        this.endpointService = endpointService;
        this.endpointCheckService = endpointCheckService;
        this.scheduledHealthCheckService = scheduledHealthCheckService;
    }

    @GetMapping
    public List<EndpointResponse> getAllEndpoints() {
        return endpointService.getAllEndpoints()
                .stream()
                .map(endpoint -> new EndpointResponse(
                        endpoint.getId(),
                        endpoint.getName(),
                        endpoint.getUrl(),
                        endpoint.getCheckIntervalMinutes()
                ))
                .toList();
    }

    @PostMapping
    public EndpointResponse createEndpoint(@Valid @RequestBody EndpointRequest request) {
        Endpoint endpoint = endpointService.createEndpoint(request);
        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl(),
                endpoint.getCheckIntervalMinutes()
        );
    }

    @GetMapping("/{id}")
    public EndpointResponse getEndpointById(@PathVariable Long id) {
        Endpoint endpoint = endpointService.getEndpointById(id);
        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl(),
                endpoint.getCheckIntervalMinutes()
        );
    }

    @PutMapping("/{id}")
    public EndpointResponse updateEndpoint(
            @PathVariable Long id,
            @Valid @RequestBody EndpointRequest request
    ) {
        Endpoint endpoint = endpointService.updateEndpoint(id, request);
        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl(),
                endpoint.getCheckIntervalMinutes()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEndpoint(@PathVariable Long id) {
        endpointService.deleteEndpoint(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/check-all")
    public ResponseEntity<Map<String, Object>> checkAllEndpoints() {
        int checkedCount = scheduledHealthCheckService.runHealthChecks();

        return ResponseEntity.ok(Map.of(
                "message", "Health checks completed",
                "checkedCount", checkedCount
        ));
    }

    @PostMapping("/{id}/check")
    public EndpointCheckResult checkEndpoint(@PathVariable Long id) {
        Endpoint endpoint = endpointService.getEndpointById(id);
        return endpointCheckService.checkEndpoint(endpoint);
    }

    @GetMapping("/{id}/checks")
    public List<EndpointCheckResponse> getEndpointCheckHistory(@PathVariable Long id) {
        endpointService.getEndpointById(id);
        return endpointCheckService.getEndpointCheckHistory(id);
    }

    @GetMapping("/{id}/checks/latest")
    public ResponseEntity<EndpointCheckResponse> getLatestEndpointCheck(@PathVariable Long id) {
        endpointService.getEndpointById(id);
        return ResponseEntity.ok(endpointCheckService.getLatestEndpointCheck(id));
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<EndpointSummaryResponse> getEndpointSummary(@PathVariable Long id) {
        Endpoint endpoint = endpointService.getEndpointById(id);
        return ResponseEntity.ok(endpointCheckService.getEndpointSummary(endpoint));
    }
}
