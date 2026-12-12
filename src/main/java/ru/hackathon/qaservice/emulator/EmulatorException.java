package ru.hackathon.qaservice.emulator;

/**
 * Ошибка внутри эмулятора (например, Survey Studio «не ответил»).
 */
public class EmulatorException extends RuntimeException {

    public EmulatorException(String message) {
        super(message);
    }
}
