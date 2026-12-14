package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.qa.model.Actual;
import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunDetails;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Запуск: настройки, ожидаемый и фактический результат, итоговый статус и найденные ошибки.
 */
public record RunResponse(String qaRunId,
                          String projectId,
                          String scenarioId,
                          String scenarioName,
                          String profileId,
                          String status,
                          String statusText,
                          String repeatedFrom,
                          SettingsDto settings,
                          Expected expected,
                          Actual actual,
                          String errorStage,
                          String errorStageName,
                          int errorCount,
                          List<ErrorDto> errors,
                          OffsetDateTime createdAt,
                          OffsetDateTime finishedAt) {

    public static RunResponse from(RunDetails details) {
        QaRun run = details.run();
        return new RunResponse(run.id(), run.projectId(), run.scenarioId(), details.scenarioName(), run.profileId(),
                run.status().name(), run.status().title(), run.repeatedFrom(),
                SettingsDto.from(run.settings()), run.expected(), run.actual(),
                run.errorStage() == null ? null : run.errorStage().name(),
                run.errorStage() == null ? null : run.errorStage().title(),
                details.errors().size(),
                details.errors().stream().map(ErrorDto::from).toList(),
                run.createdAt(), run.finishedAt());
    }
}
