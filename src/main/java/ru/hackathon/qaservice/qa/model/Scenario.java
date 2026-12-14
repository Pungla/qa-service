package ru.hackathon.qaservice.qa.model;

import ru.hackathon.qaservice.emulator.EmulationSettings;

/**
 * Определение тестового сценария.
 *
 * @param settings поведение эмуляторов (в том числе воспроизводимый сбой)
 * @param expected ожидаемый результат по умолчанию, при создании запуска его можно переопределить
 */
public record Scenario(String id,
                       String projectId,
                       String name,
                       String description,
                       EmulationSettings settings,
                       Expected expected) {
}
