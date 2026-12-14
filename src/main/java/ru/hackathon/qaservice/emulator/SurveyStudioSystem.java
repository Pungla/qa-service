package ru.hackathon.qaservice.emulator;

import java.util.List;

/**
 * Survey Studio с точки зрения «Тет-о-твет».
 */
public interface SurveyStudioSystem {

    /** Начало прохождения: создаётся ivId. */
    StartedSurvey startSurvey(SurveyStartRequest request);

    /** Завершение прохождения: формируется результат. */
    CompletedSurvey completeSurvey(String ivId);

    /**
     * Возврат результата в «Тет-о-твет» по адресу returnTo из запроса начала прохождения.
     *
     * @return события этого шага (в том числе ответ «Тет-о-твет» на сообщение)
     */
    List<EmulatorEvent> returnResult(String ivId);
}
