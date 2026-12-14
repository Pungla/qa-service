package ru.hackathon.qaservice.qa;

/** Проект, сценарий, профиль или запуск не найден (HTTP 404). */
public class NotFoundException extends QaException {

    public NotFoundException(String code, String message) {
        super(code, message);
    }
}
