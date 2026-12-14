package ru.hackathon.qaservice.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.List;

/**
 * Создаёт таблицы и (если включено) заливает справочные данные: проект P1, профили и сценарии.
 * Оба скрипта можно выполнять повторно, существующие данные не трогаются.
 */
public class DbInitializer {

    private static final Logger log = LoggerFactory.getLogger(DbInitializer.class);

    private final Database database;

    public DbInitializer(Database database) {
        this.database = database;
    }

    public void init(boolean seed) {
        execute("/db/schema.sql");
        if (seed) {
            execute("/db/seed.sql");
            log.info("Seed data checked: project P1, profiles PR1/PR2, scenarios S1-S7");
        }
    }

    private void execute(String resource) {
        List<String> statements = SqlScript.split(read(resource));
        database.inTransaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
            }
            return null;
        });
    }

    private static String read(String resource) {
        try (InputStream in = DbInitializer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Не найден ресурс " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
