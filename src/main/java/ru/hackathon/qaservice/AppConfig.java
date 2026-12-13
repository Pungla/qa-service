package ru.hackathon.qaservice;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Настройки приложения из application.properties.
 * Приоритет: системное свойство (-Dkey=value) > переменная окружения (KEY_NAME) > файл рядом с запуском > файл в jar.
 */
public record AppConfig(int serverPort,
                        String dbUrl,
                        String dbUser,
                        String dbPassword,
                        int dbPoolSize,
                        boolean seedEnabled,
                        long emulatorTimeoutMs) {

    private static final String FILE_NAME = "application.properties";

    public static AppConfig load() {
        Properties props = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream("/" + FILE_NAME)) {
            if (in != null) {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
            Path external = Path.of(FILE_NAME);
            if (Files.isRegularFile(external)) {
                try (Reader reader = Files.newBufferedReader(external, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось прочитать " + FILE_NAME, e);
        }
        return fromProperties(props);
    }

    static AppConfig fromProperties(Properties props) {
        return new AppConfig(
                Integer.parseInt(get(props, "server.port")),
                get(props, "db.url"),
                get(props, "db.user"),
                get(props, "db.password"),
                Integer.parseInt(get(props, "db.pool-size")),
                Boolean.parseBoolean(get(props, "seed.enabled")),
                Long.parseLong(get(props, "emulator.response-timeout-ms")));
    }

    private static String get(Properties props, String key) {
        String value = System.getProperty(key);
        if (value == null) {
            // db.pool-size -> DB_POOL_SIZE
            value = System.getenv(key.toUpperCase(Locale.ROOT).replace('.', '_').replace('-', '_'));
        }
        if (value == null) {
            value = props.getProperty(key);
        }
        if (value == null) {
            throw new IllegalStateException("Не задан параметр " + key);
        }
        return value.trim();
    }

    @Override
    public String toString() {
        // пароль в логи не пишем
        return "AppConfig[port=" + serverPort + ", db=" + dbUrl + ", user=" + dbUser + ", seed=" + seedEnabled + "]";
    }
}
