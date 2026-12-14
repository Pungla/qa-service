package ru.hackathon.qaservice.qa.model;

import java.util.List;

public record JournalView(QaRun run, String scenarioName, List<JournalEntry> entries) {
}
