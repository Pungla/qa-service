package ru.hackathon.qaservice.qa.model;

/**
 * Фактические значения, полученные от эмуляторов. До выполнения запуска все поля пустые.
 */
public record Actual(String interviewUuid, String ivId, String surveyStatus, String status, Integer amount) {

    public static final Actual EMPTY = new Actual(null, null, null, null, null);
}
