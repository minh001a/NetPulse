package com.netpulse.netpulse_api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TelegramCommandParserTests {

    private final TelegramCommandParser parser = new TelegramCommandParser();

    @Test
    void parsesPrivateStartCommand() {
        TelegramCommandParser.Command command =
                parser.parse("/start CODE", "NetPulseMonitorBot").orElseThrow();

        assertEquals("start", command.name());
        assertEquals(java.util.List.of("CODE"), command.arguments());
    }

    @Test
    void parsesGroupLinkCommandAddressedToThisBot() {
        TelegramCommandParser.Command command = parser
                .parse("/link@NetPulseMonitorBot CODE", "NetPulseMonitorBot")
                .orElseThrow();

        assertEquals("link", command.name());
        assertEquals(java.util.List.of("CODE"), command.arguments());
    }

    @Test
    void ignoresOtherBotMentionsAndOrdinaryMessages() {
        assertTrue(parser
                .parse("/link@OtherBot CODE", "NetPulseMonitorBot")
                .isEmpty());
        assertTrue(parser.parse("please link this", "NetPulseMonitorBot")
                .isEmpty());
    }
}
