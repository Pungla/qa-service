package ru.hackathon.qaservice.qa;

/** Действие недопустимо в текущем состоянии запуска (HTTP 409). */
public class ConflictException extends QaException {

    public ConflictException(String code, String message) {
        super(code, message);
    }
}
