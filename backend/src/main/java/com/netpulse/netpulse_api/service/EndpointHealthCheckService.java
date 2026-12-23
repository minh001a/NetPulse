
package com.netpulse.netpulse_api.service;

import com.netpulse.netpulse_api.dto.EndpointCheckResult;

import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class EndpointHealthCheckService {

    // Reuse one HTTP client instead of creating a new one for every check.
    private final HttpClient httpClient;

    public EndpointHealthCheckService() {

        // Limit the time allowed to establish a connection.
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public EndpointCheckResult checkEndpoint(String url) {

        // Record the start time to calculate the response duration.
        long startTime = System.nanoTime();

        try {
            // Build an HTTP GET request with a maximum waiting time of 5 seconds.
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            // Send the request and receive the HTTP response.
            HttpResponse<Void> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.discarding()
            );

            // Calculate elapsed time in milliseconds.
            long responseTime = (System.nanoTime() - startTime) / 1_000_000;

            // Get the HTTP status code returned by the server.
            int statusCode = response.statusCode();

            // Initially, treat 2xx and 3xx responses as healthy.
            String status = (statusCode >= 200 && statusCode < 400)
                    ? "UP"
                    : "DOWN";

            return new EndpointCheckResult(
                    status,
                    statusCode,
                    responseTime,
                    null,
                    LocalDateTime.now()
            );

        } catch (Exception exception) {

            // Calculate elapsed time even when the request fails.
            long responseTime = (System.nanoTime() - startTime) / 1_000_000;

            // Return a DOWN result when the request cannot be completed.
            return new EndpointCheckResult(
                    "DOWN",
                    null,
                    responseTime,
                    exception.getMessage(),
                    LocalDateTime.now()
            );
        }
    }
}
