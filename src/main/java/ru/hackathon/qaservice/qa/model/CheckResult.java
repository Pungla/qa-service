package ru.hackathon.qaservice.qa.model;

/**
 * Результат сравнения для одной записи журнала.
 */
public enum CheckResult {
    OK("Совпадает"),
    MISMATCH("Расхождение"),
    MISSING("Событие отсутствует"),
    SKIPPED("Этап не выполнялся"),
    INFO("Информация");

    private final String title;

    CheckResult(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
