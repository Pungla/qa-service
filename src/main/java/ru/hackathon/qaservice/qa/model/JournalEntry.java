package ru.hackathon.qaservice.qa.model;

import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.Source;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Запись журнала запуска (п. 3.3 ТЗ).
 *
 * @param seq       порядковый номер в журнале запуска
 * @param time      время события (или время фиксации отсутствующего события)
 * @param source    кто сформировал событие: Survey Studio, «Тет-о-твет» или QA-сервис
 * @param eventType тип события эмулятора, если запись относится к событию
 * @param expected  ожидаемый результат
 * @param actual    фактический результат или отметка об отсутствии события
 * @param result    результат сравнения
 * @param error     описание ошибки, если она есть
 * @param data      исходные данные события (например, сообщение возврата)
 */
public record JournalEntry(int seq,
                           OffsetDateTime time,
                           Stage stage,
                           Source source,
                           EventType eventType,
                           String projectId,
                           String qaRunId,
                           String interviewUuid,
                           String ivId,
                           String expected,
                           String actual,
                           CheckResult result,
                           String error,
                           Map<String, Object> data) {
}
