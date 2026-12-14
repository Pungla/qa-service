package ru.hackathon.qaservice.qa.model;

/**
 * Количество запусков сценария по статусам.
 */
public record ScenarioStats(String scenarioId, String scenarioName, int total, int success, int error, int pending) {
}
