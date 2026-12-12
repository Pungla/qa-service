package ru.hackathon.qaservice.emulator;

/**
 * Настройки эмуляции из сценария: какой результат выдаст Survey Studio и какой сбой воспроизвести.
 * Ожидаемых значений здесь специально нет, их знает только QA-сервис.
 *
 * @param surveyStatus   статус прохождения, который вернёт Survey Studio (для обязательных сценариев completed)
 * @param rewardEligible признак вознаграждения, предусмотренный сценарием
 * @param failureType    тип сбоя
 * @param failureValue   параметр сбоя: имя пропускаемого поля, неверный статус или неверная сумма
 */
public record EmulationSettings(String surveyStatus, boolean rewardEligible, FailureType failureType, String failureValue) {

    public EmulationSettings {
        if (failureType == null) {
            failureType = FailureType.NONE;
        }
    }
}
