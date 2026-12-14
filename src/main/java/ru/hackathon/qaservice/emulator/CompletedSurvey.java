package ru.hackathon.qaservice.emulator;

import java.util.List;

/**
 * Результат завершённого прохождения в Survey Studio.
 */
public record CompletedSurvey(String surveyStatus, boolean rewardEligible, List<EmulatorEvent> events) {
}
