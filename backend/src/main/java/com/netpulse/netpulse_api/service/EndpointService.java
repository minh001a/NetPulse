
package com.netpulse.netpulse_api.service;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointRepository;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.dto.EndpointRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

@Service
public class EndpointService {

    private final EndpointRepository endpointRepository;
    private final EndpointCheckRepository endpointCheckRepository;

    public EndpointService(
            EndpointRepository endpointRepository,
            EndpointCheckRepository endpointCheckRepository
    ) {
        this.endpointRepository = endpointRepository;
        this.endpointCheckRepository = endpointCheckRepository;
    }

    public List<Endpoint> getAllEndpoints() {
        return endpointRepository.findAll();
    }

    public Endpoint createEndpoint(EndpointRequest request) {
        Endpoint endpoint = new Endpoint(
                request.getName(),
                request.getUrl()
        );
        if (request.getCheckIntervalMinutes() != null) {
            endpoint.setCheckIntervalMinutes(request.getCheckIntervalMinutes());
        }

        return endpointRepository.save(endpoint);
    }

    public Endpoint getEndpointById(Long id) {
        return endpointRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Endpoint not found"
                ));
    }

    public Endpoint updateEndpoint(Long id, EndpointRequest request) {
        Endpoint endpoint = getEndpointById(id);

        endpoint.setName(request.getName());
        endpoint.setUrl(request.getUrl());
        if (request.getCheckIntervalMinutes() != null) {
            endpoint.setCheckIntervalMinutes(request.getCheckIntervalMinutes());
        }

        return endpointRepository.save(endpoint);
    }

    @Transactional
    public void deleteEndpoint(Long id) {
        Endpoint endpoint = getEndpointById(id);

        // Delete health check history first.
        endpointCheckRepository.deleteByEndpointId(id);

        // Delete the endpoint after its history has been removed.
        endpointRepository.delete(endpoint);
    }
}
