package com.netpulse.netpulse_api.service;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.netpulse.netpulse_api.TelegramUpdate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TelegramBotClient implements TelegramMessageSender {

    private final String botToken;
    private final int pollingTimeoutSeconds;
    private final RestClient messageClient;
    private final RestClient pollingClient;

    @Autowired
    public TelegramBotClient(
            @Value("${netpulse.telegram.bot-token:}") String botToken,
            @Value("${netpulse.telegram.polling.timeout-seconds:25}")
            int pollingTimeoutSeconds
    ) {
        this(
                botToken,
                pollingTimeoutSeconds,
                createClient(
                        RestClient.builder(),
                        5_000
                ),
                createClient(
                        RestClient.builder(),
                        pollingReadTimeout(pollingTimeoutSeconds)
                )
        );
    }

    TelegramBotClient(
            String botToken,
            int pollingTimeoutSeconds,
            RestClient messageClient,
            RestClient pollingClient
    ) {
        this.botToken = botToken;
        if (pollingTimeoutSeconds < 1 || pollingTimeoutSeconds > 50) {
            throw new IllegalArgumentException(
                    "Telegram polling timeout must be between 1 and 50 seconds"
            );
        }
        this.pollingTimeoutSeconds = pollingTimeoutSeconds;
        this.messageClient = messageClient;
        this.pollingClient = pollingClient;
    }

    @Override
    public void sendMessage(String chatId, String message) {
        requireBotToken();

        Map<String, Object> response = messageClient.post()
                .uri("/bot{token}/sendMessage", botToken)
                .body(Map.of("chat_id", chatId, "text", message))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (response == null || !Boolean.TRUE.equals(response.get("ok"))) {
            throw new IllegalStateException(
                    "Telegram API did not accept the notification"
            );
        }
    }

    public List<TelegramUpdate> getUpdates(Long offset) {
        requireBotToken();

        TelegramApiResponse<TelegramUpdate> response = pollingClient.get()
                .uri(uriBuilder -> {
                    var builder = uriBuilder
                            .path("/bot{token}/getUpdates")
                            .queryParam("timeout", pollingTimeoutSeconds)
                            .queryParam("allowed_updates", "[\"message\"]");
                    if (offset != null) {
                        builder.queryParam("offset", offset);
                    }
                    return builder.build(botToken);
                })
                .retrieve()
                .body(new ParameterizedTypeReference<
                        TelegramApiResponse<TelegramUpdate>>() {});

        if (response == null || !response.ok()) {
            throw new TelegramApiException(
                    response == null ? null : response.errorCode()
            );
        }
        return response.result() == null ? List.of() : response.result();
    }

    private static RestClient createClient(
            RestClient.Builder builder,
            int readTimeoutMillis
    ) {
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3_000);
        requestFactory.setReadTimeout(readTimeoutMillis);
        return builder
                .baseUrl("https://api.telegram.org")
                .requestFactory(requestFactory)
                .build();
    }

    private static int pollingReadTimeout(int pollingTimeoutSeconds) {
        if (pollingTimeoutSeconds < 1 || pollingTimeoutSeconds > 50) {
            throw new IllegalArgumentException(
                    "Telegram polling timeout must be between 1 and 50 seconds"
            );
        }
        return (pollingTimeoutSeconds + 5) * 1_000;
    }

    private void requireBotToken() {
        if (botToken.isBlank()) {
            throw new IllegalStateException(
                    "Telegram bot token is not configured"
            );
        }
    }

    private record TelegramApiResponse<T>(
            boolean ok,
            List<T> result,
            @JsonProperty("error_code") Integer errorCode
    ) {
    }

    public static class TelegramApiException extends RuntimeException {

        private final Integer errorCode;

        public TelegramApiException(Integer errorCode) {
            super("Telegram API rejected the request");
            this.errorCode = errorCode;
        }

        public Integer getErrorCode() {
            return errorCode;
        }
    }
}
