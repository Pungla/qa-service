package ru.hackathon.qaservice.qa;

import ru.hackathon.qaservice.qa.model.Actual;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.RunError;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.Stage;

import java.util.List;

/**
 * Результат проверки одного запуска: записи журнала, ошибки, итоговый статус и фактические значения.
 */
public record CheckReport(List<JournalEntry> entries,
                          List<RunError> errors,
                          RunStatus status,
                          Stage errorStage,
                          Actual actual) {
}
