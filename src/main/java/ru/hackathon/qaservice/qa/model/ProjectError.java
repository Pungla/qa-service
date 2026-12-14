package ru.hackathon.qaservice.qa.model;

import java.time.OffsetDateTime;

/**
 * Ошибка в сводке по проекту: с указанием запуска и этапа.
 */
public record ProjectError(String qaRunId,
                           String scenarioId,
                           Stage stage,
                           ErrorCode code,
                           String message,
                           String expected,
                           String actual,
                           OffsetDateTime detectedAt) {
}
