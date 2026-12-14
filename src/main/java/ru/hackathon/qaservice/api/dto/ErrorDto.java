package ru.hackathon.qaservice.api.dto;

import ru.hackathon.qaservice.qa.model.RunError;

import java.time.OffsetDateTime;

/**
 * Ошибка, найденная при проверке запуска.
 */
public record ErrorDto(int seq,
                       String stage,
                       String stageName,
                       String code,
                       String codeDescription,
                       String message,
                       String expected,
                       String actual,
                       OffsetDateTime detectedAt) {

    public static ErrorDto from(RunError error) {
        return new ErrorDto(error.seq(), error.stage().name(), error.stage().title(), error.code().name(),
                error.code().title(), error.message(), error.expected(), error.actual(), error.detectedAt());
    }
}
