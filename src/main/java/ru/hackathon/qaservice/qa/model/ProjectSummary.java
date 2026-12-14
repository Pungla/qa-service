package ru.hackathon.qaservice.qa.model;

import java.util.List;

/**
 * Сводка по проекту (п. 3.4 ТЗ).
 */
public record ProjectSummary(Project project,
                             int total,
                             int success,
                             int error,
                             int pending,
                             List<ScenarioStats> byScenario,
                             List<ProjectError> errors) {
}
