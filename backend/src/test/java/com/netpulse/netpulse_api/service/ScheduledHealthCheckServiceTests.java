package com.netpulse.netpulse_api.service;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.netpulse.netpulse_api.Endpoint;
import com.netpulse.netpulse_api.EndpointCheck;
import com.netpulse.netpulse_api.EndpointCheckRepository;
import com.netpulse.netpulse_api.EndpointRepository;
import com.netpulse.netpulse_api.dto.EndpointCheckResult;

@ExtendWith(MockitoExtension.class)
class ScheduledHealthCheckServiceTests {

    @Mock
    private EndpointRepository endpointRepository;

    @Mock
    private EndpointCheckRepository endpointCheckRepository;

    @Mock
    private EndpointCheckService endpointCheckService;

    @InjectMocks
    private ScheduledHealthCheckService scheduledHealthCheckService;

    @Test
    void checksEndpointWhenItsConfiguredIntervalHasElapsed() {
        Endpoint endpoint = new Endpoint("API", "https://example.com");
        endpoint.setCheckIntervalMinutes(5);
        when(endpointRepository.findAll()).thenReturn(List.of(endpoint));
        when(endpointCheckRepository.findFirstByEndpointIdOrderByCheckedAtDescIdDesc(null))
                .thenReturn(Optional.of(lastCheck(endpoint, 6)));
        when(endpointCheckService.checkEndpoint(endpoint))
                .thenReturn(new EndpointCheckResult(
                        "UP",
                        200,
                        10L,
                        null,
                        LocalDateTime.now()
                ));

        scheduledHealthCheckService.checkDueEndpoints();

        verify(endpointCheckService).checkEndpoint(endpoint);
    }

    @Test
    void skipsEndpointUntilItsConfiguredIntervalHasElapsed() {
        Endpoint endpoint = new Endpoint("API", "https://example.com");
        endpoint.setCheckIntervalMinutes(5);
        when(endpointRepository.findAll()).thenReturn(List.of(endpoint));
        when(endpointCheckRepository.findFirstByEndpointIdOrderByCheckedAtDescIdDesc(null))
                .thenReturn(Optional.of(lastCheck(endpoint, 4)));

        scheduledHealthCheckService.checkDueEndpoints();

        verify(endpointCheckService, never()).checkEndpoint(endpoint);
    }

    @Test
    void checksEndpointThatHasNoHealthCheckHistory() {
        Endpoint endpoint = new Endpoint("API", "https://example.com");
        when(endpointRepository.findAll()).thenReturn(List.of(endpoint));
        when(endpointCheckRepository.findFirstByEndpointIdOrderByCheckedAtDescIdDesc(null))
                .thenReturn(Optional.empty());
        when(endpointCheckService.checkEndpoint(endpoint))
                .thenReturn(new EndpointCheckResult(
                        "UP",
                        200,
                        10L,
                        null,
                        LocalDateTime.now()
                ));

        scheduledHealthCheckService.checkDueEndpoints();

        verify(endpointCheckService).checkEndpoint(endpoint);
    }

    @Test
    void manualRunChecksEndpointRegardlessOfItsSchedule() {
        Endpoint endpoint = new Endpoint("API", "https://example.com");
        endpoint.setCheckIntervalMinutes(30);
        when(endpointRepository.findAll()).thenReturn(List.of(endpoint));
        when(endpointCheckService.checkEndpoint(endpoint))
                .thenReturn(new EndpointCheckResult(
                        "UP",
                        200,
                        10L,
                        null,
                        LocalDateTime.now()
                ));

        assertEquals(1, scheduledHealthCheckService.runHealthChecks());

        verify(endpointCheckService).checkEndpoint(endpoint);
    }

    private EndpointCheck lastCheck(Endpoint endpoint, long minutesAgo) {
        return new EndpointCheck(
                endpoint,
                "UP",
                200,
                10L,
                null,
                LocalDateTime.now().minusMinutes(minutesAgo)
        );
    }
}
