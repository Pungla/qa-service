package ru.hackathon.qaservice.emulator;

import java.util.List;

/**
 * Ответ Survey Studio на запрос начала прохождения.
 */
public record StartedSurvey(String ivId, List<EmulatorEvent> events) {
}
