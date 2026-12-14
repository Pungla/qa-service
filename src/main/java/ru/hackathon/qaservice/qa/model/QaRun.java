package ru.hackathon.qaservice.qa.model;

import ru.hackathon.qaservice.emulator.EmulationSettings;

import java.time.OffsetDateTime;

/**
 * Тестовый запуск.
 *
 * @param id           QA_Run_ID
 * @param repeatedFrom QA_Run_ID запуска, повтором которого является этот (или null)
 * @param settings     снимок настроек сценария на момент создания запуска
 * @param expected     ожидаемый результат
 * @param actual       фактический результат (заполняется после выполнения)
 * @param errorStage   этап первого найденного расхождения
 */
public record QaRun(String id,
                    String projectId,
                    String scenarioId,
                    String profileId,
                    String repeatedFrom,
                    RunStatus status,
                    EmulationSettings settings,
                    Expected expected,
                    Actual actual,
                    Stage errorStage,
                    OffsetDateTime createdAt,
                    OffsetDateTime finishedAt) {

    public QaRun finished(RunStatus newStatus, Actual newActual, Stage newErrorStage, OffsetDateTime at) {
        return new QaRun(id, projectId, scenarioId, profileId, repeatedFrom, newStatus, settings, expected,
                newActual, newErrorStage, createdAt, at);
    }
}
