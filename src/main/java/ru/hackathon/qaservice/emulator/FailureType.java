package ru.hackathon.qaservice.emulator;

/**
 * Воспроизводимые сбои. Задаются в сценарии и копируются в запуск,
 * поэтому повтор запуска воспроизводит тот же сбой.
 */
public enum FailureType {
    NONE("Без сбоя"),
    NO_CALLBACK("Survey Studio не формирует событие возврата"),
    MISSING_PARAM("Survey Studio не передаёт обязательный параметр"),
    WRONG_STATUS("\"Тет-о-твет\" присваивает другой статус"),
    WRONG_AMOUNT("\"Тет-о-твет\" определяет другую сумму"),
    NO_RESPONSE("Survey Studio не отвечает на запрос начала прохождения"),
    DUPLICATE_CALLBACK("Survey Studio передаёт событие возврата повторно");

    private final String title;

    FailureType(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
