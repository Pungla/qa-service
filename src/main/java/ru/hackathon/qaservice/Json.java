package ru.hackathon.qaservice;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Общие настройки Jackson.
 * mapper() - компактный JSON (для БД и разбора запросов), prettyMapper() - с отступами для ответов API.
 */
public final class Json {

    private static final ObjectMapper MAPPER = create(false);
    private static final ObjectMapper PRETTY = create(true);

    private Json() {
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static ObjectMapper prettyMapper() {
        return PRETTY;
    }

    private static ObjectMapper create(boolean pretty) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);
        // 100.5 в поле суммы - ошибка, а не тихое округление до 100
        mapper.disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
        if (pretty) {
            mapper.enable(SerializationFeature.INDENT_OUTPUT);
        }
        return mapper;
    }
}
