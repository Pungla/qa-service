package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.JournalView;
import ru.hackathon.qaservice.qa.model.QaRun;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Журнал запуска: упорядоченная история событий и сравнений.
 */
public record JournalResponse(String qaRunId,
                              String projectId,
                              String scenarioId,
                              String scenarioName,
                              String status,
                              String statusText,
                              int total,
                              List<Entry> entries) {

    public static JournalResponse from(JournalView view) {
        QaRun run = view.run();
        List<Entry> entries = view.entries().stream().map(Entry::from).toList();
        return new JournalResponse(run.id(), run.projectId(), run.scenarioId(), view.scenarioName(),
                run.status().name(), run.status().title(), entries.size(), entries);
    }

    public record Entry(int seq,
                        OffsetDateTime time,
                        String stage,
                        String stageName,
                        String source,
                        String sourceName,
                        String eventType,
                        String projectId,
                        String qaRunId,
                        String interviewUuid,
                        String ivId,
                        String expected,
                        String actual,
                        String result,
                        String resultText,
                        String error,
                        Map<String, Object> data) {

        static Entry from(JournalEntry e) {
            return new Entry(e.seq(), e.time(), e.stage().name(), e.stage().title(), e.source().name(),
                    e.source().title(), e.eventType() == null ? null : e.eventType().name(), e.projectId(),
                    e.qaRunId(), e.interviewUuid(), e.ivId(), e.expected(), e.actual(), e.result().name(),
                    e.result().title(), e.error(), e.data());
        }
    }
}
