package ru.hackathon.qaservice.qa.model;

/**
 * Коды ошибок, которые находит QA-сервис.
 */
public enum ErrorCode {
    MISSING_EVENT("Отсутствует обязательное событие"),
    EVENT_OUT_OF_ORDER("Нарушена последовательность событий"),
    NO_RESPONSE("Нет ответа эмулятора"),
    EMULATOR_FAILURE("Сбой при вызове эмулятора"),
    ID_MISMATCH("Событие не связано с запуском"),
    WRONG_SURVEY_STATUS("Неверный статус прохождения в Survey Studio"),
    REWARD_ELIGIBLE_MISMATCH("Признак вознаграждения не соответствует сценарию"),
    MISSING_PARAMETER("Отсутствует обязательный параметр"),
    INVALID_PARAMETER("Некорректный параметр"),
    UNEXPECTED_REJECT("Корректное сообщение отклонено"),
    INVALID_ACCEPTED("Принято сообщение с некорректными параметрами"),
    STATUS_MISMATCH("Неверный итоговый статус"),
    AMOUNT_MISMATCH("Неверная сумма вознаграждения"),
    REWARD_FLAG_MISMATCH("Неверный факт начисления"),
    DUPLICATE_EVENT("Повторное событие"),
    DUPLICATE_PROCESSING("Повторная обработка");

    private final String title;

    ErrorCode(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
