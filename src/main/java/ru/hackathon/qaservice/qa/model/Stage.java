package ru.hackathon.qaservice.qa.model;

/**
 * Этапы проверки интеграционной цепочки (п. 3.1 ТЗ) плюс служебные этапы начала и итога.
 * Порядок констант совпадает с порядком прохождения.
 */
public enum Stage {
    RUN_CREATED("Создание запуска"),
    SURVEY_START("Начало прохождения"),
    SURVEY_COMPLETE("Завершение опроса"),
    SURVEY_STATUS("Статус Survey Studio"),
    RESULT_RETURN("Возврат в \"Тет-о-твет\""),
    PARAMETERS("Передача параметров"),
    PROCESSING("Обработка в \"Тет-о-твет\""),
    REWARD("Вознаграждение"),
    RESULT("Итог проверки");

    private final String title;

    Stage(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
