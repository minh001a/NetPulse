
package com.netpulse.netpulse_api;

import java.util.List;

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
import com.netpulse.netpulse_api.service.EndpointService;
import com.netpulse.netpulse_api.service.EndpointCheckService;
import com.netpulse.netpulse_api.dto.EndpointSummaryResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/endpoints")
public class EndpointController {

    private final EndpointService endpointService;
    private final EndpointCheckService endpointCheckService;

    // Inject the services required by this controller.
    public EndpointController(
            EndpointService endpointService,
            EndpointCheckService endpointCheckService
    ) {
        this.endpointService = endpointService;
        this.endpointCheckService = endpointCheckService;
    }

    // GET: Retrieve all endpoints.
    @GetMapping
    public List<EndpointResponse> getAllEndpoints() {

        return endpointService.getAllEndpoints()
                .stream()
                .map(endpoint -> new EndpointResponse(
                        endpoint.getId(),
                        endpoint.getName(),
                        endpoint.getUrl()
                ))
                .toList();
    }

    // POST: Create a new endpoint.
    @PostMapping
    public EndpointResponse createEndpoint(
            @Valid @RequestBody EndpointRequest request
    ) {
        Endpoint endpoint = endpointService.createEndpoint(request);

        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl()
        );
    }

    // GET: Retrieve an endpoint by ID.
    @GetMapping("/{id}")
    public EndpointResponse getEndpointById(@PathVariable Long id) {

        Endpoint endpoint = endpointService.getEndpointById(id);

        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl()
        );
    }

    // PUT: Update an existing endpoint.
    @PutMapping("/{id}")
    public EndpointResponse updateEndpoint(
            @PathVariable Long id,
            @Valid @RequestBody EndpointRequest request
    ) {
        Endpoint endpoint = endpointService.updateEndpoint(id, request);

        return new EndpointResponse(
                endpoint.getId(),
                endpoint.getName(),
                endpoint.getUrl()
        );
    }

    // DELETE: Delete an endpoint.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEndpoint(@PathVariable Long id) {

        endpointService.deleteEndpoint(id);

        return ResponseEntity.noContent().build();
    }

    // POST: Check an endpoint and save its result.
    @PostMapping("/{id}/check")
    public EndpointCheckResult checkEndpoint(@PathVariable Long id) {

        // Retrieve the endpoint from the database.
        Endpoint endpoint = endpointService.getEndpointById(id);

        // Perform the health check and persist its result.
        return endpointCheckService.checkEndpoint(endpoint);
    }

    // GET: Retrieve health check history for an endpoint.
    @GetMapping("/{id}/checks")
    public List<EndpointCheckResponse> getEndpointCheckHistory(
            @PathVariable Long id
    ) {
        // Verify that the endpoint exists.
        endpointService.getEndpointById(id);

        // Retrieve its health check history.
        return endpointCheckService.getEndpointCheckHistory(id);
    }
    // Retrieve the latest health check result for an endpoint.
    @GetMapping("/{id}/checks/latest")
    public ResponseEntity<EndpointCheckResponse> getLatestEndpointCheck(
        @PathVariable Long id
   ) {

    // Verify that the endpoint exists.
    endpointService.getEndpointById(id);

    // Retrieve the latest health check result.
    return ResponseEntity.ok(
            endpointCheckService.getLatestEndpointCheck(id)
    );
    }
    // GET: Retrieve an endpoint summary.
@GetMapping("/{id}/summary")
public ResponseEntity<EndpointSummaryResponse> getEndpointSummary(
        @PathVariable Long id
) {
    // Retrieve the endpoint and verify that it exists.
    Endpoint endpoint = endpointService.getEndpointById(id);

    // Return the endpoint summary.
    return ResponseEntity.ok(
            endpointCheckService.getEndpointSummary(endpoint)
    );
}
}
