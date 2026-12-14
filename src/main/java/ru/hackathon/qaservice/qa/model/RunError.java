package ru.hackathon.qaservice.qa.model;

import java.time.OffsetDateTime;

/**
 * Ошибка, найденная при проверке запуска.
 *
 * @param seq порядковый номер ошибки в запуске (первая - самое раннее расхождение)
 */
public record RunError(int seq,
                       Stage stage,
                       ErrorCode code,
                       String message,
                       String expected,
                       String actual,
                       OffsetDateTime detectedAt) {
}
