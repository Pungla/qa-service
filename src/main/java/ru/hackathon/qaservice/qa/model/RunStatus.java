package ru.hackathon.qaservice.qa.model;

/**
 * Итоговый статус проверки. Соответствие формулировкам ТЗ - в title.
 */
public enum RunStatus {
    PENDING("Ожидает проверки"),
    SUCCESS("Успешно"),
    ERROR("Ошибка");

    private final String title;

    RunStatus(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
