# Архитектурные решения QA-сервиса

Документ фиксирует решения верхнего уровня для обязательной части хакатона. Имена методов и маршрутов - учебный контракт команды, в ТЗ они не заданы.

## Принятые решения

| № | Тема | Решение |
|---|---|---|
| 1 | HTTP-сервер | Javalin |
| 2 | Сборка | Gradle |
| 3 | База данных | PostgreSQL |
| 4 | Доступ к БД | JDBC |
| 5 | Проекты, профили, сценарии | PostgreSQL, seed при старте |
| 6 | Настройки запуска | Снимок сценария копируется в запись запуска |
| 7 | `createRun` | `projectId`, `scenarioId`, `profileId`, ожидаемые статус и сумма; сбой берется из сценария |
| 8 | Сценарий 5 | Два сценария: `S5A` неверный статус, `S5B` неверная сумма |
| 9 | Связь эмуляторов | Java-интерфейсы и вызовы методов внутри одного приложения |
| 10 | Оркестрация | QA запускает цепочку; «Тет-о-твет» вызывает Survey Studio и принимает возврат |
| 11 | События | Методы эмуляторов возвращают события, QA пишет журнал |
| 12 | Выполнение | Синхронный `executeRun` |
| 13 | Статусы API | `SUCCESS`, `ERROR`, `PENDING` с таблицей соответствия формулировкам ТЗ |
| 14 | Идентификаторы | Читаемые seed-id для проекта, сценариев и профиля; UUID для `QA_Run_ID`, `InterviewUUID`, `ivId` |
| 15 | Повтор | `repeatRun` создает новый запуск; повторный `execute` завершенного запуска отклоняется |
| 16 | Пакеты | `api`, `qa`, `emulator.tetotvet`, `emulator.surveystudio`, `persistence` |
| 17 | JSON и ошибки | Jackson; единый формат ошибки с кодом и сообщением |
| 18 | Тесты | JUnit 5: сценарии на уровне `QaService` и несколько HTTP-проверок |
| 19 | Конфиг | `application.properties`: порт, JDBC URL, пользователь, пароль, флаг seed |

## Ограничения, которые остаются в силе

- Java 17 или новее.
- Spring, Spring Boot, Quarkus, Micronaut и аналогичные комплексные серверные фреймворки не используются.
- Javalin используется как разрешенная легкая HTTP-библиотека.
- Все обязательные функции доступны через REST API.
- Эмуляторы отделены от логики проверки и не возвращают готовый вердикт «тест успешен».
- Данные сохраняются в PostgreSQL и доступны после перезапуска приложения.

## Где это в коде

| № | Где смотреть |
|---|---|
| 1 | `api/ApiServer.java` - маршруты и обработка ошибок на Javalin 6 |
| 2 | `build.gradle`, Gradle Wrapper 9.9.4 |
| 3, 4 | `persistence/Database.java` (HikariCP, транзакции), `persistence/*Repository.java` (чистый JDBC) |
| 5 | `db/schema.sql`, `db/seed.sql`, `persistence/DbInitializer.java` |
| 6 | колонки `survey_status ... failure_value` в `qa_run`, `QaService.createRun` |
| 7 | `api/dto/CreateRunRequest.java`, ожидаемые статус и сумма необязательные (по умолчанию из сценария) |
| 8 | сценарии `S5A` и `S5B` в `seed.sql` |
| 9 | интерфейсы `emulator/TetOtvetSystem`, `emulator/SurveyStudioSystem`, `emulator/ResultReceiver` |
| 10 | `QaService.executeRun` -> `TetOtvetEmulator.runInterview` -> `SurveyStudioEmulator` -> `TetOtvetEmulator.acceptResult` |
| 11 | `emulator/EmulatorEvent.java`, `qa/ChainChecker.java`, `persistence/JournalRepository.java` |
| 12 | `QaService.executeRun` |
| 13 | `qa/model/RunStatus.java`, таблица соответствия в `docs/api.md` |
| 14 | `seed.sql` (P1, PR1, PR2, S1-S7), UUID создаются в `QaService`, `TetOtvetEmulator`, `SurveyStudioEmulator` |
| 15 | `QaService.repeatRun`, `409 RUN_ALREADY_EXECUTED` в `QaService.executeRun` |
| 16 | `ru.hackathon.qaservice.api`, `.qa`, `.emulator.tetotvet`, `.emulator.surveystudio`, `.persistence` |
| 17 | `Json.java`, `api/dto/ErrorResponse.java` |
| 18 | `src/test/java`, результаты в `docs/testing.md` |
| 19 | `application.properties`, `AppConfig.java` (плюс переопределение переменными окружения) |

Что добавилось по ходу работы:

- общие для эмуляторов и QA-сервиса типы (интерфейсы, событие, настройки сбоев) лежат в пакете `emulator`, модель QA-сервиса - в `qa.model`;
- доп. задание: сценарии `S6` (нет ответа Survey Studio, тайм-аут) и `S7` (повторная передача события возврата), веб-интерфейс в `resources/public`.
