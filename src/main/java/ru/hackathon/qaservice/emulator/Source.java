package ru.hackathon.qaservice.emulator;

/**
 * Источник события или записи журнала.
 */
public enum Source {
    SURVEY_STUDIO("Эмулятор Survey Studio"),
    TET_O_TVET("Эмулятор \"Тет-о-твет\""),
    QA_SERVICE("QA-сервис");

    private final String title;

    Source(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
