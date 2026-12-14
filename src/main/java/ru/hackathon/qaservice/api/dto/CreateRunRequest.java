package ru.hackathon.qaservice.api.dto;

/**
 * Тело POST /api/runs.
 * expectedStatus и expectedAmount можно не передавать - тогда возьмутся из сценария.
 */
public record CreateRunRequest(String projectId,
                               String scenarioId,
                               String profileId,
                               String expectedStatus,
                               Integer expectedAmount) {
}
