package com.netpulse.netpulse_api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClient;

import com.netpulse.netpulse_api.TelegramUpdate;

class TelegramBotClientTests {

    private static final String TEST_BOT_TOKEN = "123456:TEST_TOKEN";

    @Test
    void parsesGetUpdatesResultAndUsesRequestedOffsetAndTimeout() {
        MockedClient mockedClient = mockClient(17);
        MockRestServiceServer server = mockedClient.server();
        TelegramBotClient client = mockedClient.client();
        server.expect(method(HttpMethod.GET))
                .andExpect(queryParam("offset", "42"))
                .andExpect(queryParam("timeout", "17"))
                .andExpect(queryParam(
                        "allowed_updates",
                        "%5B%22message%22%5D"
                ))
                .andRespond(withSuccess(
                        """
                        {
                          "ok": true,
                          "result": [{
                            "update_id": 43,
                            "message": {
                              "message_id": 11,
                              "chat": {"id": -10012345, "type": "supergroup"},
                              "text": "/link@NetPulseMonitorBot A1B2",
                              "from": {"is_bot": false}
                            }
                          }]
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        List<TelegramUpdate> updates = client.getUpdates(42L);

        assertEquals(1, updates.size());
        assertEquals(43L, updates.get(0).updateId());
        assertEquals(-10012345L, updates.get(0).message().chat().id());
        assertEquals("supergroup", updates.get(0).message().chat().type());
        assertEquals(
                "/link@NetPulseMonitorBot A1B2",
                updates.get(0).message().text()
        );
        assertTrue(updates.get(0).toString().contains("<redacted>"));
        server.verify();
    }

    @Test
    void surfacesHttpFailuresWithoutParsingResponseDetails() {
        MockedClient mockedClient = mockClient(10);
        MockRestServiceServer server = mockedClient.server();
        TelegramBotClient client = mockedClient.client();
        server.expect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"description\":\"another poller\"}"));

        assertThrows(
                RestClientResponseException.class,
                () -> client.getUpdates(null)
        );
        server.verify();
    }

    @Test
    void reportsTelegramApiErrorCodeWithoutEchoingResponse() {
        MockedClient mockedClient = mockClient(10);
        MockRestServiceServer server = mockedClient.server();
        TelegramBotClient client = mockedClient.client();
        server.expect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        """
                        {
                          "ok": false,
                          "error_code": 409,
                          "description": "another poller"
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        TelegramBotClient.TelegramApiException exception = assertThrows(
                TelegramBotClient.TelegramApiException.class,
                () -> client.getUpdates(null)
        );

        assertEquals(409, exception.getErrorCode());
        assertTrue(!exception.getMessage().contains("another poller"));
        server.verify();
    }

    private static MockedClient mockClient(int timeoutSeconds) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server =
                MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder
                .baseUrl("https://api.telegram.org")
                .build();
        return new MockedClient(
                new TelegramBotClient(
                        TEST_BOT_TOKEN,
                        timeoutSeconds,
                        restClient,
                        restClient
                ),
                server
        );
    }

    private record MockedClient(
            TelegramBotClient client,
            MockRestServiceServer server
    ) {
    }
}
