package ru.hackathon.qaservice.persistence;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

import static java.sql.Connection.TRANSACTION_REPEATABLE_READ;

/**
 * Пул соединений и простые обёртки для работы с JDBC. Всё, что должно сохраниться согласованно (запуск + журнал + ошибки), выполняется в одной
 * транзакции.
 */
public class Database implements AutoCloseable {

    private final HikariDataSource dataSource;

    public Database(String url, String user, String password, int poolSize) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(password);
        config.setMaximumPoolSize(poolSize);
        config.setPoolName("qa-db");
        try {
            this.dataSource = new HikariDataSource(config);
        } catch (RuntimeException e) {
            throw new DataAccessException("Не удалось подключиться к базе данных " + url + ": " + rootMessage(e), e);
        }
    }

    /**
     * Выполнить работу в транзакции: commit при успехе, rollback при любой ошибке.
     */
    public <T> T inTransaction(SqlWork<T> work) {
        return inTransaction(work, false);
    }

    /**
     * Все запросы отчёта видят одно состояние БД, даже если между ними завершился запуск.
     */
    public <T> T readSnapshot(SqlWork<T> work) {
        return inTransaction(work, true);
    }

    private <T> T inTransaction(SqlWork<T> work, boolean snapshot) {
        try (final var connection = dataSource.getConnection()) {
            if (snapshot) {
                connection.setTransactionIsolation(TRANSACTION_REPEATABLE_READ);
            }
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка базы данных: " + e.getMessage(), e);
        }
    }

    /**
     * Выполнить чтение без явной транзакции.
     */
    public <T> T withConnection(SqlWork<T> work) {
        try (Connection connection = dataSource.getConnection()) {
            return work.run(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка базы данных: " + e.getMessage(), e);
        }
    }

    @Override
    public void close() {
        dataSource.close();
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        return root.getMessage();
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }
}
