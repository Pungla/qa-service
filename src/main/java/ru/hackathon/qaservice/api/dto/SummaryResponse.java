package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.qa.model.ProjectError;
import ru.hackathon.qaservice.qa.model.ProjectSummary;
import ru.hackathon.qaservice.qa.model.ScenarioStats;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Сводка по проекту: количество запусков по статусам и список найденных ошибок.
 */
public record SummaryResponse(String projectId,
                              String projectName,
                              int total,
                              int success,
                              int error,
                              int pending,
                              List<ScenarioStats> byScenario,
                              int errorCount,
                              List<ErrorItem> errors) {

    public static SummaryResponse from(ProjectSummary summary) {
        List<ErrorItem> errors = summary.errors().stream().map(ErrorItem::from).toList();
        return new SummaryResponse(summary.project().id(), summary.project().name(), summary.total(),
                summary.success(), summary.error(), summary.pending(), summary.byScenario(), errors.size(), errors);
    }

    public record ErrorItem(String qaRunId,
                            String scenarioId,
                            String stage,
                            String stageName,
                            String code,
                            String message,
                            String expected,
                            String actual,
                            OffsetDateTime detectedAt) {

        static ErrorItem from(ProjectError e) {
            return new ErrorItem(e.qaRunId(), e.scenarioId(), e.stage().name(), e.stage().title(), e.code().name(),
                    e.message(), e.expected(), e.actual(), e.detectedAt());
        }
    }
}
