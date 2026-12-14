package ru.hackathon.qaservice.qa.model;

/**
 * Ожидаемый результат. Задаётся до запуска и дальше не меняется.
 *
 * @param surveyStatus ожидаемый статус прохождения в Survey Studio
 * @param status       ожидаемый итоговый статус в «Тет-о-твет» (rewarded / no_reward)
 * @param amount       ожидаемая сумма вознаграждения
 */
public record Expected(String surveyStatus, String status, int amount) {
}
