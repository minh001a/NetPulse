package com.netpulse.netpulse_api.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import javax.sql.DataSource;

import org.springframework.stereotype.Component;

@Component
public class MySqlTelegramPollingLock implements TelegramPollingLock {

    private static final String LOCK_PREFIX = "netpulse_telegram_";
    private static final int LOCK_HASH_LENGTH = 40;

    private final DataSource dataSource;

    public MySqlTelegramPollingLock(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<Lease> tryAcquire(String botTokenHash) {
        String lockName = LOCK_PREFIX
                + botTokenHash.substring(0, LOCK_HASH_LENGTH);

        Connection connection = null;
        try {
            connection = dataSource.getConnection();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select get_lock(?, 0)"
            )) {
                statement.setString(1, lockName);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next() || resultSet.getInt(1) != 1) {
                        connection.close();
                        return Optional.empty();
                    }
                }
            }
            return Optional.of(new MySqlLockLease(connection, lockName));
        } catch (SQLException exception) {
            closeQuietly(connection);
            throw new IllegalStateException(
                    "Unable to acquire Telegram polling lock",
                    exception
            );
        }
    }

    private static void closeQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // The connection is already unusable.
        }
    }

    private static class MySqlLockLease implements Lease {

        private final Connection connection;
        private final String lockName;

        private MySqlLockLease(Connection connection, String lockName) {
            this.connection = connection;
            this.lockName = lockName;
        }

        @Override
        public void close() {
            RuntimeException failure = null;
            try (PreparedStatement statement = connection.prepareStatement(
                    "select release_lock(?)"
            )) {
                statement.setString(1, lockName);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next() || resultSet.getInt(1) != 1) {
                        failure = new IllegalStateException(
                                "Telegram polling lock was not released"
                        );
                    }
                }
            } catch (SQLException exception) {
                failure = new IllegalStateException(
                        "Unable to release Telegram polling lock",
                        exception
                );
            } finally {
                closeQuietly(connection);
            }
            if (failure != null) {
                throw failure;
            }
        }
    }
}
