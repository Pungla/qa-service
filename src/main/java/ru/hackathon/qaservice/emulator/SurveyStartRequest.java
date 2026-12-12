package ru.hackathon.qaservice.emulator;

/**
 * Данные, которые «Тет-о-твет» передаёт в Survey Studio для начала прохождения.
 *
 * @param returnTo куда Survey Studio должен вернуть результат.
 *                 В настоящей интеграции это ссылка возврата, у нас - объект с методом приёма.
 */
public record SurveyStartRequest(String projectId,
                                 String qaRunId,
                                 String profileId,
                                 String interviewUuid,
                                 EmulationSettings settings,
                                 ResultReceiver returnTo) {
}
