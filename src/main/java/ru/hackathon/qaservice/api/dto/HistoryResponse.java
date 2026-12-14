package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunListItem;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * История запусков проекта (новые сверху).
 */
public record HistoryResponse(String projectId, int total, List<Item> runs) {

    public static HistoryResponse from(String projectId, List<RunListItem> items) {
        return new HistoryResponse(projectId, items.size(), items.stream().map(Item::from).toList());
    }

    public record Item(String qaRunId,
                       String scenarioId,
                       String scenarioName,
                       String profileId,
                       String status,
                       String statusText,
                       String repeatedFrom,
                       String expectedStatus,
                       int expectedAmount,
                       String actualStatus,
                       Integer actualAmount,
                       String errorStage,
                       String errorStageName,
                       int errorCount,
                       OffsetDateTime createdAt,
                       OffsetDateTime finishedAt) {

        static Item from(RunListItem item) {
            QaRun run = item.run();
            return new Item(run.id(), run.scenarioId(), item.scenarioName(), run.profileId(), run.status().name(),
                    run.status().title(), run.repeatedFrom(), run.expected().status(), run.expected().amount(),
                    run.actual().status(), run.actual().amount(),
                    run.errorStage() == null ? null : run.errorStage().name(),
                    run.errorStage() == null ? null : run.errorStage().title(),
                    item.errorCount(), run.createdAt(), run.finishedAt());
        }
    }
}
