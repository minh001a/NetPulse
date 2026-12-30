package com.netpulse.netpulse_api;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.dto.TelegramDestinationResponse;
import com.netpulse.netpulse_api.service.TelegramDestinationManagementService;
import com.netpulse.netpulse_api.service.TelegramLinkCodeService;
import com.netpulse.netpulse_api.service.TelegramNotificationService;

@WebMvcTest(TelegramDestinationController.class)
class TelegramDestinationControllerTests {

    private static final LocalDateTime EXPIRATION =
            LocalDateTime.of(2026, 12, 30, 8, 0, 17);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TelegramDestinationManagementService destinationService;

    @MockitoBean
    private TelegramNotificationService telegramNotificationService;

    @Test
    void listsDestinationsWithoutExposingChatIds() throws Exception {
        when(destinationService.getAllDestinations()).thenReturn(List.of(
                new TelegramDestinationResponse(
                        7L,
                        "Telegram destination 7",
                        true
                )
        ));

        mockMvc.perform(get("/api/telegram/destinations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].displayLabel")
                        .value("Telegram destination 7"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].chatId").doesNotExist())
                .andExpect(content().string(
                        org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString("123456789")
                        )
                ));
    }

    @Test
    void generatesAddLinkCodeResponse() throws Exception {
        when(destinationService.generateAddLinkCode()).thenReturn(
                new TelegramLinkCodeService.GeneratedLinkCode(
                        "one-time-add-code",
                        EXPIRATION
                )
        );

        mockMvc.perform(post("/api/telegram/destinations/link"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("one-time-add-code"))
                .andExpect(jsonPath("$.expiresAt").value(EXPIRATION.toString()))
                .andExpect(jsonPath("$.codeHash").doesNotExist());

        verify(destinationService).generateAddLinkCode();
    }

    @Test
    void generatesReplaceLinkCodeForSelectedDestination() throws Exception {
        when(destinationService.generateReplaceLinkCode(12L)).thenReturn(
                new TelegramLinkCodeService.GeneratedLinkCode(
                        "one-time-replace-code",
                        EXPIRATION
                )
        );

        mockMvc.perform(post("/api/telegram/destinations/12/replace"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("one-time-replace-code"))
                .andExpect(jsonPath("$.expiresAt").value(EXPIRATION.toString()));

        verify(destinationService).generateReplaceLinkCode(12L);
    }

    @Test
    void reportsMissingDestinationForReplaceAndDelete() throws Exception {
        when(destinationService.generateReplaceLinkCode(404L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Telegram destination not found"
                ));
        org.mockito.Mockito.doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Telegram destination not found"
        )).when(destinationService).deleteDestination(404L);

        mockMvc.perform(post("/api/telegram/destinations/404/replace"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mockMvc.perform(delete("/api/telegram/destinations/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void rejectsNonPositiveDestinationIds() throws Exception {
        when(destinationService.generateReplaceLinkCode(0L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Destination ID must be a positive integer"
                ));

        mockMvc.perform(post("/api/telegram/destinations/0/replace"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deletesOnlyRequestedDestinationAndReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/telegram/destinations/15"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(destinationService).deleteDestination(15L);
    }

    @Test
    void enablesAndDisablesDestination() throws Exception {
        when(destinationService.setActive(15L, false)).thenReturn(
                new TelegramDestinationResponse(
                        15L,
                        "Telegram destination 15",
                        false
                )
        );
        when(destinationService.setActive(15L, true)).thenReturn(
                new TelegramDestinationResponse(
                        15L,
                        "Telegram destination 15",
                        true
                )
        );

        mockMvc.perform(patch("/api/telegram/destinations/15/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.chatId").doesNotExist());

        mockMvc.perform(patch("/api/telegram/destinations/15/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        verify(destinationService).setActive(15L, false);
        verify(destinationService).setActive(15L, true);
    }

    @Test
    void rejectsActivePatchWithoutBooleanAndDoesNotCallService()
            throws Exception {
        mockMvc.perform(patch("/api/telegram/destinations/15/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verify(destinationService, never()).setActive(15L, false);
        verify(destinationService, never()).setActive(15L, true);
    }

    @Test
    void sendsTestNotificationAndReturnsAggregateResult() throws Exception {
        when(telegramNotificationService.sendTestNotification()).thenReturn(
                new TelegramNotificationService.TestNotificationResult(2, 0)
        );

        mockMvc.perform(post(
                        "/api/telegram/destinations/test-notification"
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Test notification sent."))
                .andExpect(jsonPath("$.sentCount").value(2))
                .andExpect(jsonPath("$.failedCount").value(0));
    }

    @Test
    void reportsPartialTestNotificationFailure() throws Exception {
        when(telegramNotificationService.sendTestNotification()).thenReturn(
                new TelegramNotificationService.TestNotificationResult(1, 1)
        );

        mockMvc.perform(post(
                        "/api/telegram/destinations/test-notification"
                ))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.sentCount").value(1))
                .andExpect(jsonPath("$.failedCount").value(1));
    }

    @Test
    void reportsConflictWhenThereAreNoActiveDestinations() throws Exception {
        when(telegramNotificationService.sendTestNotification())
                .thenThrow(new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "No active Telegram destinations are configured"
                ));

        mockMvc.perform(post(
                        "/api/telegram/destinations/test-notification"
                ))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}
