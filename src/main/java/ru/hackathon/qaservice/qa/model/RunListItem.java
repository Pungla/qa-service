package ru.hackathon.qaservice.qa.model;

/**
 * Строка истории запусков.
 */
public record RunListItem(QaRun run, String scenarioName, int errorCount) {
}
