package ru.hackathon.qaservice.emulator;

/**
 * Типы событий, которые формируют эмуляторы.
 * Это только факты о том, что произошло. Оценку (успешно / ошибка) даёт QA-сервис.
 */
public enum EventType {
    INTERVIEW_CREATED("\"Тет-о-твет\" создал прохождение и направил респондента в Survey Studio"),
    SURVEY_NO_RESPONSE("\"Тет-о-твет\" не дождался ответа от Survey Studio"),
    SURVEY_STARTED("Survey Studio начал прохождение"),
    SURVEY_COMPLETED("Survey Studio завершил прохождение"),
    RESULT_SENT("Survey Studio отправил результат в \"Тет-о-твет\""),
    RESULT_ACCEPTED("\"Тет-о-твет\" принял результат"),
    RESULT_REJECTED("\"Тет-о-твет\" отклонил результат"),
    RESULT_DUPLICATE("\"Тет-о-твет\" получил повторный результат"),
    STATUS_ASSIGNED("\"Тет-о-твет\" присвоил статус"),
    REWARD_DETERMINED("\"Тет-о-твет\" определил вознаграждение");

    private final String title;

    EventType(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
