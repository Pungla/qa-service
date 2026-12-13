package ru.hackathon.qaservice.persistence;

/**
 * Ошибка работы с базой данных.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
