package ru.hackathon.qaservice.qa;

/** Некорректные входные данные (HTTP 400). */
public class ValidationException extends QaException {

    public ValidationException(String code, String message) {
        super(code, message);
    }
}
