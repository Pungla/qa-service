package ru.hackathon.qaservice.qa.model;

import java.util.List;

/**
 * Запуск вместе с найденными ошибками - то, что возвращаем как результат запуска.
 */
public record RunDetails(QaRun run, String scenarioName, List<RunError> errors) {
}
