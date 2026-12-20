package ru.hackathon.qaservice.emulator;

import java.util.List;

/**
 * "Тет-о-твет" с точки зрения QA-сервиса.
 * Сейчас реализован эмулятором, позже на его место можно поставить адаптер настоящей системы,
 * QA-сервис при этом менять не придётся.
 */
public interface TetOtvetSystem {

    /**
     * Проводит тестовое прохождение: создаёт InterviewUUID, направляет респондента в Survey Studio,
     * принимает возврат результата и обрабатывает его.
     *
     * @return все события цепочки в порядке возникновения (без какого-либо вердикта)
     */
    List<EmulatorEvent> runInterview(InterviewRequest request);
}
