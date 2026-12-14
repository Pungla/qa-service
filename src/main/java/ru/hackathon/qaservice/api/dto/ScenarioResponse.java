package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.Scenario;

public record ScenarioResponse(String id,
                               String projectId,
                               String name,
                               String description,
                               SettingsDto settings,
                               Expected expected) {

    public static ScenarioResponse from(Scenario scenario) {
        return new ScenarioResponse(scenario.id(), scenario.projectId(), scenario.name(), scenario.description(),
                SettingsDto.from(scenario.settings()), scenario.expected());
    }
}
