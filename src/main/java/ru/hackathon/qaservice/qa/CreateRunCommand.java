package ru.hackathon.qaservice.qa;

/**
 * Данные для создания запуска.
 * expectedStatus и expectedAmount необязательные: если не заданы, берутся из сценария.
 */
public record CreateRunCommand(String projectId,
                               String scenarioId,
                               String profileId,
                               String expectedStatus,
                               Integer expectedAmount) {
}
