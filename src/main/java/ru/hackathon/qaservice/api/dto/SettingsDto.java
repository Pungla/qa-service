package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.emulator.EmulationSettings;

/**
 * Настройки эмуляции сценария / запуска.
 */
public record SettingsDto(String surveyStatus,
                          boolean rewardEligible,
                          String failureType,
                          String failureDescription,
                          String failureValue) {

    public static SettingsDto from(EmulationSettings settings) {
        return new SettingsDto(settings.surveyStatus(), settings.rewardEligible(), settings.failureType().name(),
                settings.failureType().title(), settings.failureValue());
    }
}
