package ru.hackathon.qaservice.emulator;

/**
 * Запрос QA-сервиса к «Тет-о-твет»: провести тестовое прохождение для запуска.
 */
public record InterviewRequest(String projectId, String qaRunId, String profileId, EmulationSettings settings) {
}
