package ru.hackathon.qaservice.emulator;

import java.util.List;

/**
 * Поля сообщения возврата из Survey Studio в "Тет-о-твет" (учебный контракт, п. 2.3 ТЗ).
 */
public final class ResultFields {

    public static final String PROJECT_ID = "Project_ID";
    public static final String QA_RUN_ID = "QA_Run_ID";
    public static final String INTERVIEW_UUID = "InterviewUUID";
    public static final String IV_ID = "ivId";
    public static final String SURVEY_STATUS = "survey_status";
    public static final String REWARD_ELIGIBLE = "reward_eligible";

    /** Все обязательные параметры в порядке из ТЗ. */
    public static final List<String> REQUIRED =
            List.of(PROJECT_ID, QA_RUN_ID, INTERVIEW_UUID, IV_ID, SURVEY_STATUS, REWARD_ELIGIBLE);

    private ResultFields() {
    }
}
