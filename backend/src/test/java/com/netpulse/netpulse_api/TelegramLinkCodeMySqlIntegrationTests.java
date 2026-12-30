package com.netpulse.netpulse_api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import com.netpulse.netpulse_api.service.TelegramBotClient;
import com.netpulse.netpulse_api.service.TelegramDestinationManagementService;
import com.netpulse.netpulse_api.service.TelegramLinkCodeException;
import com.netpulse.netpulse_api.service.TelegramLinkCodeService;
import com.netpulse.netpulse_api.service.TelegramPollingLock;
import com.netpulse.netpulse_api.service.TelegramUpdateProcessor;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=update",
        "spring.jpa.show-sql=false",
        "netpulse.health-check.interval=3600000"
})
@EnabledIfSystemProperty(
        named = "netpulse.mysql.integration",
        matches = "true"
)
class TelegramLinkCodeMySqlIntegrationTests {

    @Autowired
    private TelegramLinkCodeRepository linkCodeRepository;

    @Autowired
    private TelegramDestinationRepository destinationRepository;

    @Autowired
    private TelegramLinkCodeService linkCodeService;

    @Autowired
    private TelegramDestinationManagementService destinationManagementService;

    @Autowired
    private TelegramUpdateProcessor updateProcessor;

    @Autowired
    private TelegramPollingStateRepository pollingStateRepository;

    @Autowired
    private TelegramPollingLock pollingLock;

    @MockitoBean
    private TelegramBotClient telegramBotClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearTestRows() {
        pollingStateRepository.deleteAllInBatch();
        linkCodeRepository.deleteAllInBatch();
        destinationRepository.deleteAllInBatch();
    }

    @Test
    void mysqlCreatesExpectedTableAndIndexes() {
        String version = jdbcTemplate.queryForObject(
                "select version()",
                String.class
        );
        assertNotNull(version);
        assertTrue(version.startsWith("8.4."), version);

        List<String> columnNames = jdbcTemplate.queryForList(
                """
                select column_name
                from information_schema.columns
                where table_schema = database()
                    and table_name = 'telegram_link_codes'
                """,
                String.class
        );
        assertTrue(columnNames.containsAll(List.of(
                "id",
                "code_hash",
                "expires_at",
                "consumed_at",
                "link_action",
                "target_destination_id",
                "created_at"
        )));

        Map<String, Integer> indexes = jdbcTemplate.query(
                """
                select index_name, non_unique
                from information_schema.statistics
                where table_schema = database()
                    and table_name = 'telegram_link_codes'
                group by index_name, non_unique
                """,
                resultSet -> {
                    Map<String, Integer> result = new java.util.HashMap<>();
                    while (resultSet.next()) {
                        result.put(
                                resultSet.getString("index_name"),
                                resultSet.getInt("non_unique")
                        );
                    }
                    return result;
                }
        );

        assertEquals(0, indexes.get("uk_telegram_link_codes_code_hash"));
        assertTrue(indexes.containsKey("idx_telegram_link_codes_expires_at"));

        List<String> pollingColumns = jdbcTemplate.queryForList(
                """
                select column_name
                from information_schema.columns
                where table_schema = database()
                    and table_name = 'telegram_polling_state'
                """,
                String.class
        );
        assertTrue(pollingColumns.containsAll(List.of(
                "id",
                "bot_token_hash",
                "last_processed_update_id"
        )));
        assertEquals(
                0,
                indexNonUnique(
                        "telegram_polling_state",
                        "uk_telegram_polling_state_bot_hash"
                )
        );
        assertEquals(
                1,
                indexNonUnique(
                        "telegram_polling_state",
                        "idx_telegram_polling_state_update_id"
                )
        );
    }

    @Test
    void addAndReplaceCodesPersistAndConsumeAgainstMySql() {
        TelegramLinkCodeService.GeneratedLinkCode addCode =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        TelegramLinkCode persistedAdd = findCode(addCode.code());
        assertEquals(TelegramLinkCode.Action.ADD, persistedAdd.getAction());
        assertNull(persistedAdd.getTargetDestinationId());

        TelegramLinkCodeService.ConsumedLinkCode consumedAdd =
                linkCodeService.consumeCode(addCode.code());
        assertEquals(TelegramLinkCode.Action.ADD, consumedAdd.action());
        assertNull(consumedAdd.targetDestinationId());
        assertNotNull(linkCodeRepository.findById(persistedAdd.getId())
                .orElseThrow()
                .getConsumedAt());

        TelegramDestination destination = saveDestination("integration-chat");
        Long destinationId = destinationId(destination);
        TelegramLinkCodeService.GeneratedLinkCode replaceCode =
                linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        destinationId
                );
        TelegramLinkCode persistedReplace = findCode(replaceCode.code());
        assertEquals(
                TelegramLinkCode.Action.REPLACE,
                persistedReplace.getAction()
        );
        assertEquals(destinationId, persistedReplace.getTargetDestinationId());

        TelegramLinkCodeService.ConsumedLinkCode consumedReplace =
                linkCodeService.consumeCode(replaceCode.code());
        assertEquals(TelegramLinkCode.Action.REPLACE, consumedReplace.action());
        assertEquals(destinationId, consumedReplace.targetDestinationId());
    }

    @Test
    void rejectsMissingOrDeletedReplaceTargets() {
        ResponseStatusException missingAtGeneration = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        Long.MAX_VALUE
                )
        );
        assertEquals(404, missingAtGeneration.getStatusCode().value());

        TelegramDestination destination = saveDestination("deleted-chat");
        Long destinationId = destinationId(destination);
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        destinationId
                );
        TelegramLinkCode persistedCode = findCode(code.code());

        destinationRepository.deleteById(destinationId);
        destinationRepository.flush();

        ResponseStatusException deletedBeforeConsumption = assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.consumeCode(code.code())
        );
        assertEquals(404, deletedBeforeConsumption.getStatusCode().value());
        assertNull(linkCodeRepository.findById(persistedCode.getId())
                .orElseThrow()
                .getConsumedAt());
    }

    @Test
    void deletingDestinationPreservesItsPendingReplaceCode() {
        TelegramDestination destination = saveDestination("pending-replace-chat");
        TelegramDestination otherDestination = saveDestination("untouched-chat");
        Long destinationId = destinationId(destination);
        Long otherDestinationId = destinationId(otherDestination);
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        destinationId
                );

        destinationManagementService.deleteDestination(destinationId);

        TelegramLinkCode persisted = findCodeByHash(sha256(code.code()));
        assertFalse(destinationRepository.existsById(destinationId));
        assertTrue(destinationRepository.existsById(otherDestinationId));
        assertNull(persisted.getConsumedAt());
        TelegramLinkCodeException exception = assertThrows(
                TelegramLinkCodeException.class,
                () -> linkCodeService.consumeCode(code.code())
        );
        assertEquals(
                TelegramLinkCodeException.Reason.TARGET_NOT_FOUND,
                exception.getCodeReason()
        );
        assertNull(linkCodeRepository.findById(persisted.getId())
                .orElseThrow()
                .getConsumedAt());
    }

    @Test
    void activeStateChangesOnlyForSelectedDestination() {
        TelegramDestination selected = saveDestination("selected-active-chat");
        TelegramDestination other = saveDestination("other-active-chat");
        Long selectedId = destinationId(selected);
        Long otherId = destinationId(other);

        assertFalse(
                destinationManagementService
                        .setActive(selectedId, false)
                        .active()
        );
        assertFalse(destinationRepository.findById(selectedId)
                .orElseThrow()
                .isActive());
        assertTrue(destinationRepository.findById(otherId)
                .orElseThrow()
                .isActive());

        assertTrue(
                destinationManagementService
                        .setActive(selectedId, true)
                        .active()
        );
        assertTrue(destinationRepository.findById(selectedId)
                .orElseThrow()
                .isActive());
    }

    @Test
    void concurrentMySqlTransactionsConsumeOnlyOnce() throws Exception {
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejections = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> first = executor.submit(
                    () -> consumeConcurrently(
                            code.code(),
                            ready,
                            start,
                            successes,
                            rejections
                    )
            );
            Future<?> second = executor.submit(
                    () -> consumeConcurrently(
                            code.code(),
                            ready,
                            start,
                            successes,
                            rejections
                    )
            );

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(1, successes.get());
        assertEquals(1, rejections.get());
    }

    @Test
    void expiredCodesAreRejectedByMySqlQuery() {
        LocalDateTime now = LocalDateTime.now();
        String plaintext = "expired-integration-code";
        TelegramLinkCode expired = new TelegramLinkCode(
                sha256(plaintext),
                now.minusSeconds(1),
                TelegramLinkCode.Action.ADD,
                null,
                now.minusMinutes(6)
        );
        linkCodeRepository.saveAndFlush(expired);

        assertThrows(
                ResponseStatusException.class,
                () -> linkCodeService.consumeCode(plaintext)
        );
    }

    @Test
    void expirationUsesLocalDateTimeStoredAsTimezoneNeutralMysqlDatetime() {
        Map<String, Object> databaseTimeZones = jdbcTemplate.queryForMap(
                """
                select @@session.time_zone as session_time_zone,
                    @@system_time_zone as system_time_zone
                """
        );
        assertTrue(Set.of("SYSTEM", "UTC", "+00:00")
                .contains(databaseTimeZones.get("session_time_zone")));
        assertEquals("UTC", databaseTimeZones.get("system_time_zone"));
        assertEquals(
                ZoneOffset.ofHours(7),
                ZoneId.systemDefault().getRules().getOffset(Instant.now())
        );

        TelegramLinkCodeService.GeneratedLinkCode generated =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        TelegramLinkCode persisted = findCode(generated.code());

        String createdAtType = columnType("created_at");
        String expiresAtType = columnType("expires_at");
        Long durationMicros = jdbcTemplate.queryForObject(
                """
                select timestampdiff(microsecond, created_at, expires_at)
                from telegram_link_codes
                where id = ?
                """,
                Long.class,
                persisted.getId()
        );

        assertEquals("datetime", createdAtType);
        assertEquals("datetime", expiresAtType);
        assertEquals(300_000_000L, durationMicros);
        assertEquals(
                persisted.getCreatedAt().plusMinutes(5),
                persisted.getExpiresAt()
        );
    }

    @Test
    void privateStartAddsDestinationAndPersistsProcessedUpdate() {
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        TelegramUpdate update = messageUpdate(
                101,
                4567L,
                "private",
                "/start " + code.code()
        );

        assertTrue(updateProcessor.processUpdate(botTokenHash(), update));

        assertEquals(List.of("4567"), destinationChatIds());
        assertNotNull(findCodeByHash(sha256(code.code())).getConsumedAt());
        assertEquals(
                101L,
                pollingStateRepository.findByBotTokenHash(botTokenHash())
                        .orElseThrow()
                        .getLastProcessedUpdateId()
        );
        ArgumentCaptor<String> response = ArgumentCaptor.forClass(String.class);
        verify(telegramBotClient).sendMessage(eq("4567"), response.capture());
        assertTrue(response.getValue().contains("linked"));
        assertFalse(response.getValue().contains("4567"));
        assertFalse(response.getValue().contains(code.code()));
    }

    @Test
    void groupLinkAcceptsBotUsernameSuffix() {
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);

        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(
                        102,
                        -1004567L,
                        "supergroup",
                        "/link@NetPulseMonitorBot " + code.code()
                )
        );

        assertEquals(List.of("-1004567"), destinationChatIds());
        verify(telegramBotClient).sendMessage(
                eq("-1004567"),
                org.mockito.ArgumentMatchers.contains("linked")
        );
    }

    @Test
    void replacementChangesOnlySelectedDestination() {
        TelegramDestination target = saveDestination("old-target-chat");
        saveDestination("other-chat");
        Long targetId = destinationId(target);
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(
                        TelegramLinkCode.Action.REPLACE,
                        targetId
                );

        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(
                        103,
                        -1007654L,
                        "group",
                        "/link " + code.code()
                )
        );

        assertEquals(
                java.util.Set.of("-1007654", "other-chat"),
                java.util.Set.copyOf(destinationChatIds())
        );
        assertEquals(
                "-1007654",
                destinationRepository.findById(targetId)
                        .orElseThrow()
                        .getChatId()
        );
    }

    @Test
    void invalidExpiredAndAlreadyUsedCodesReceiveSafeResponses() {
        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(104, 1001L, "private", "/start not-a-code")
        );
        verify(telegramBotClient).sendMessage(
                eq("1001"),
                org.mockito.ArgumentMatchers.contains("invalid or expired")
        );

        TelegramLinkCodeService.GeneratedLinkCode used =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        linkCodeService.consumeCode(used.code());
        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(105, 1002L, "private", "/start " + used.code())
        );
        verify(telegramBotClient).sendMessage(
                eq("1002"),
                org.mockito.ArgumentMatchers.contains("already been used")
        );

        LocalDateTime now = LocalDateTime.now();
        String expiredCode = "expired-integration-link-code";
        linkCodeRepository.saveAndFlush(new TelegramLinkCode(
                sha256(expiredCode),
                now.minusSeconds(1),
                TelegramLinkCode.Action.ADD,
                null,
                now.minusMinutes(6)
        ));
        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(106, 1003L, "private", "/start " + expiredCode)
        );
        verify(telegramBotClient).sendMessage(
                eq("1003"),
                org.mockito.ArgumentMatchers.contains("invalid or expired")
        );
    }

    @Test
    void unsupportedCommandsAndChatTypesDoNotLinkAnything() {
        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(107, 2001L, "private", "/help")
        );
        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(108, -1002002L, "group", "/start ignored-code")
        );
        updateProcessor.processUpdate(
                botTokenHash(),
                messageUpdate(109, 2003L, "private", "ordinary message")
        );

        assertTrue(destinationChatIds().isEmpty());
        verify(telegramBotClient).sendMessage(
                eq("2001"),
                org.mockito.ArgumentMatchers.contains("Unsupported command")
        );
        verify(telegramBotClient).sendMessage(
                eq("-1002002"),
                org.mockito.ArgumentMatchers.contains("private chat")
        );
        verify(telegramBotClient, times(2))
                .sendMessage(anyString(), anyString());
    }

    @Test
    void duplicateUpdateIsIgnoredAndFailedReplyRollsBackLinkAndCursor() {
        TelegramLinkCodeService.GeneratedLinkCode code =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        TelegramUpdate duplicate = messageUpdate(
                110,
                3011L,
                "private",
                "/start " + code.code()
        );
        assertTrue(updateProcessor.processUpdate(botTokenHash(), duplicate));
        assertTrue(!updateProcessor.processUpdate(botTokenHash(), duplicate));
        verify(telegramBotClient, times(1)).sendMessage(
                eq("3011"),
                anyString()
        );
        assertEquals(List.of("3011"), destinationChatIds());

        reset(telegramBotClient);
        TelegramLinkCodeService.GeneratedLinkCode rollbackCode =
                linkCodeService.generateCode(TelegramLinkCode.Action.ADD, null);
        TelegramUpdate failingUpdate = messageUpdate(
                111,
                3012L,
                "private",
                "/start " + rollbackCode.code()
        );
        doThrow(new IllegalStateException("simulated Telegram send failure"))
                .when(telegramBotClient)
                .sendMessage(eq("3012"), anyString());

        assertThrows(
                IllegalStateException.class,
                () -> updateProcessor.processUpdate(
                        botTokenHash(),
                        failingUpdate
                )
        );
        assertEquals(List.of("3011"), destinationChatIds());
        assertNull(findCodeByHash(sha256(rollbackCode.code())).getConsumedAt());
        assertEquals(
                110L,
                pollingStateRepository.findByBotTokenHash(botTokenHash())
                        .orElseThrow()
                        .getLastProcessedUpdateId()
        );
    }

    @Test
    void mysqlAdvisoryLockAllowsOnlyOnePollerForSameTokenHash() {
        String tokenHash = botTokenHash();
        TelegramPollingLock.Lease first =
                pollingLock.tryAcquire(tokenHash).orElseThrow();

        assertTrue(pollingLock.tryAcquire(tokenHash).isEmpty());

        first.close();
        TelegramPollingLock.Lease next =
                pollingLock.tryAcquire(tokenHash).orElseThrow();
        next.close();
    }

    private TelegramLinkCode findCode(String plaintextCode) {
        return linkCodeRepository
                .findByCodeHashAndConsumedAtIsNullAndExpiresAtAfter(
                        sha256(plaintextCode),
                        LocalDateTime.now()
                )
                .orElseThrow();
    }

    private TelegramLinkCode findCodeByHash(String codeHash) {
        return linkCodeRepository.findByCodeHash(codeHash).orElseThrow();
    }

    private TelegramDestination saveDestination(String chatId) {
        TelegramDestination destination = new TelegramDestination();
        ReflectionTestUtils.setField(destination, "chatId", chatId);
        return destinationRepository.saveAndFlush(destination);
    }

    private static Long destinationId(TelegramDestination destination) {
        return (Long) ReflectionTestUtils.getField(destination, "id");
    }

    private List<String> destinationChatIds() {
        return destinationRepository.findAll()
                .stream()
                .map(TelegramDestination::getChatId)
                .sorted()
                .toList();
    }

    private static TelegramUpdate messageUpdate(
            long updateId,
            long chatId,
            String chatType,
            String text
    ) {
        return new TelegramUpdate(
                updateId,
                new TelegramUpdate.Message(
                        new TelegramUpdate.Chat(chatId, chatType),
                        text,
                        new TelegramUpdate.User(false)
                )
        );
    }

    private static String botTokenHash() {
        return sha256("integration-test-bot-token");
    }

    private String columnType(String columnName) {
        return jdbcTemplate.queryForObject(
                """
                select data_type
                from information_schema.columns
                where table_schema = database()
                    and table_name = 'telegram_link_codes'
                    and column_name = ?
                """,
                String.class,
                columnName
        );
    }

    private Integer indexNonUnique(String tableName, String indexName) {
        return jdbcTemplate.queryForObject(
                """
                select non_unique
                from information_schema.statistics
                where table_schema = database()
                    and table_name = ?
                    and index_name = ?
                limit 1
                """,
                Integer.class,
                tableName,
                indexName
        );
    }

    private void consumeConcurrently(
            String code,
            CountDownLatch ready,
            CountDownLatch start,
            AtomicInteger successes,
            AtomicInteger rejections
    ) {
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent test did not start");
            }
            linkCodeService.consumeCode(code);
            successes.incrementAndGet();
        } catch (ResponseStatusException exception) {
            rejections.incrementAndGet();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
