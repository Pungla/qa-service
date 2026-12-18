package ru.hackathon.qaservice.emulator;

import java.util.List;
import java.util.Map;

/**
 * Точка приёма возврата результата в "Тет-о-твет".
 */
public interface ResultReceiver {

    /**
     * Принять сообщение возврата от Survey Studio.
     *
     * @param message параметры сообщения (Project_ID, QA_Run_ID, InterviewUUID, ivId, survey_status, reward_eligible)
     * @return события обработки сообщения
     */
    List<EmulatorEvent> acceptResult(Map<String, Object> message);
}
