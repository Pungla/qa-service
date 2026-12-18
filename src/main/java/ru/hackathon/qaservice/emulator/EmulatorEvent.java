package ru.hackathon.qaservice.emulator;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Событие, которое сформировал эмулятор. Это "сырой" факт без оценки,
 * сравнение с ожидаемым результатом делает только QA-сервис.
 *
 * @param projectId     Project_ID, к которому эмулятор отнёс событие
 * @param qaRunId       QA_Run_ID, к которому эмулятор отнёс событие
 * @param interviewUuid InterviewUUID (если уже создан)
 * @param ivId          ivId (если уже создан)
 * @param data          подробности события, например отправленное сообщение возврата
 */
public record EmulatorEvent(EventType type,
                            Source source,
                            OffsetDateTime time,
                            String projectId,
                            String qaRunId,
                            String interviewUuid,
                            String ivId,
                            Map<String, Object> data) {

    public EmulatorEvent {
        // LinkedHashMap, потому что в data могут быть null (например, пустой параметр сообщения)
        data = data == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }
}
