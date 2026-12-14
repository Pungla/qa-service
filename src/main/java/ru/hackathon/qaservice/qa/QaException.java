package ru.hackathon.qaservice.qa;

/**
 * Ошибка бизнес-логики с кодом, который уходит клиенту API.
 */
public abstract class QaException extends RuntimeException {

    private final String code;

    protected QaException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
