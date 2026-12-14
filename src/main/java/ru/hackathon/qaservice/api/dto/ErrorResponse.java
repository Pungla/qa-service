package ru.hackathon.qaservice.api.dto;

/**
 * Единый формат ошибки API.
 */
public record ErrorResponse(String code, String message) {
}
