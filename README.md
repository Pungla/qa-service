# QA-сервис для проверки интеграции Survey Studio и «Тет-о-твет»

Проект нашей команды для хакатона по кейсу НАФИ. Сервис запускает заранее заданные тестовые сценарии, прогоняет цепочку «Тет-о-твет» -> Survey Studio -> возврат результата -> обработка в «Тет-о-твет» на двух эмуляторах, сравнивает фактические события с ожидаемыми и сохраняет подробный журнал проверки.

К настоящим системам НАФИ и Survey Studio сервис не подключается: обе системы заменены эмуляторами, которые мы написали сами.

## Что реализовано

- REST API: создание, выполнение и повтор запусков, результат и журнал запуска, история и сводка по проекту.
- Эмулятор Survey Studio и эмулятор «Тет-о-твет». От логики проверки они отделены интерфейсами и никакого готового вердикта не возвращают, только события.
- Все пять обязательных сценариев (пятый - в двух вариантах: S5A и S5B).
- Проверка цепочки по семи этапам из ТЗ, у каждой ошибки указан этап, а у запуска - этап первого расхождения.
- Журнал каждого запуска: время, этап, идентификаторы, источник, ожидаемое, фактическое, результат сравнения, описание ошибки.
- Хранение в PostgreSQL, данные сохраняются после перезапуска.
- Дополнительные задания: простой веб-интерфейс, сценарии «нет ответа эмулятора» (S6) и «повторная передача события» (S7).

## Технологии

Java 17, Javalin 6 (HTTP-сервер), Jackson (JSON), JDBC + HikariCP, PostgreSQL, Gradle, JUnit 5 (в тестах H2 в режиме PostgreSQL). Spring, Quarkus, Micronaut и похожие фреймворки не используются.

## Что нужно установить

| Инструмент | Версия | Зачем |
|---|---|---|
| JDK | 17 или новее (проверяли на 17.0.12) | сборка и запуск |
| PostgreSQL | 14 или новее (проверяли на 18.3) | хранилище результатов |
| Docker | любой свежий | только если не хочется ставить PostgreSQL |

Gradle отдельно ставить не нужно: в репозитории есть Gradle Wrapper (`gradlew`, `gradlew.bat`), при первом запуске он сам скачает Gradle 9.9.4. Для тестов база данных не нужна.

## Запуск

### 1. База данных

Вариант А, Docker:

```
docker compose up -d
```

Поднимется PostgreSQL 16 на порту 5432 с базой `qa_service`, пользователь `qa`, пароль `qa`.

Вариант Б, установленный PostgreSQL:

```
psql -U postgres -f scripts/create-db.sql
```

Скрипт создаёт пользователя `qa` с паролем `qa` и базу `qa_service`.

Таблицы создавать не нужно: при старте сервис сам выполняет `db/schema.sql` и заливает тестовые данные из `db/seed.sql`.

### 2. Сервис

```
./gradlew run
```

На Windows - `gradlew.bat run`. Если на Linux или macOS `./gradlew` пишет `Permission denied`, сначала выполните `chmod +x gradlew`.

Можно собрать один jar со всеми зависимостями и запускать его:

```
./gradlew fatJar
java -jar build/libs/qa-service-1.0.0-all.jar
```

Когда в логе появится `QA service is running: http://localhost:8080`, сервис готов.

### 3. Проверка, что всё работает

- http://localhost:8080/api/health должен вернуть `{"status" : "UP"}`;
- http://localhost:8080/ - веб-интерфейс.

## Настройки

Настройки лежат в `src/main/resources/application.properties`. Любой параметр можно переопределить переменной окружения или системным свойством (`-Dserver.port=9090`), либо положить свой `application.properties` в папку, из которой запускается сервис.

| Параметр | Переменная окружения | По умолчанию |
|---|---|---|
| `server.port` | `SERVER_PORT` | `8080` |
| `db.url` | `DB_URL` | `jdbc:postgresql://localhost:5432/qa_service` |
| `db.user` | `DB_USER` | `qa` |
| `db.password` | `DB_PASSWORD` | `qa` |
| `db.pool-size` | `DB_POOL_SIZE` | `5` |
| `seed.enabled` | `SEED_ENABLED` | `true` |
| `emulator.response-timeout-ms` | `EMULATOR_RESPONSE_TIMEOUT_MS` | `2000` |

Например, если PostgreSQL на другом порту: `DB_URL=jdbc:postgresql://localhost:5433/qa_service ./gradlew run`, в PowerShell: `$env:DB_URL="jdbc:postgresql://localhost:5433/qa_service"; .\gradlew.bat run`.

## Тестовые данные

Заливаются при каждом старте (если `seed.enabled=true`) из `src/main/resources/db/seed.sql`. Уже существующие записи не дублируются и не перезаписываются.

| Наш идентификатор | В ТЗ | Что это |
|---|---|---|
| `P1` | P1 | тестовый проект |
| `PR1`, `PR2` | тестовый профиль | синтетические респонденты |
| `S1` | сценарий 1 | успешное прохождение с вознаграждением, ожидается rewarded и 100 |
| `S2` | сценарий 2 | завершение без вознаграждения, ожидается no_reward и 0 |
| `S3` | сценарий 3 | Survey Studio не формирует событие возврата |
| `S4` | сценарий 4 | в событии возврата нет параметра ivId |
| `S5A` | сценарий 5, вариант 1 | «Тет-о-твет» возвращает no_reward и 100 вместо rewarded и 100 |
| `S5B` | сценарий 5, вариант 2 | «Тет-о-твет» возвращает rewarded и 50 вместо rewarded и 100 |
| `S6` | доп. задание | Survey Studio не отвечает на запрос начала прохождения |
| `S7` | доп. задание | Survey Studio передаёт событие возврата два раза |

QA_Run_ID, InterviewUUID и ivId - это UUID, их создают QA-сервис и эмуляторы во время работы.

## Как проверить сценарии

Каждый сценарий проверяется тремя запросами: создать запуск, выполнить его, посмотреть журнал.

```
curl -X POST http://localhost:8080/api/runs -H "Content-Type: application/json" -d '{"projectId":"P1","scenarioId":"S3","profileId":"PR1"}'
curl -X POST http://localhost:8080/api/runs/<qaRunId>/execute
curl http://localhost:8080/api/runs/<qaRunId>/journal
curl http://localhost:8080/api/projects/P1/summary
```

В Windows PowerShell `curl` - это псевдоним `Invoke-WebRequest`, поэтому там нужен `curl.exe`, а JSON проще передать файлом (`-d "@body.json"`). Удобнее взять готовое:

- `scripts/demo.ps1` - для Windows PowerShell: прогоняет S1-S5B, показывает журнал S3, повтор проверки, отказ на повторный execute, запуск с изменённой ожидаемой суммой и сводку. Запуск: `powershell -ExecutionPolicy Bypass -File scripts\demo.ps1`;
- `scripts/demo.sh` - то же на curl для Linux, macOS и Git Bash;
- `http/requests.http` - все запросы для HTTP Client в IntelliJ IDEA;
- веб-интерфейс http://localhost:8080/.

Что должно получиться:

| Сценарий | Итог | Этап первого расхождения | Код ошибки |
|---|---|---|---|
| S1 | SUCCESS (Успешно) | - | - |
| S2 | SUCCESS (Успешно) | - | - |
| S3 | ERROR (Ошибка) | Возврат в «Тет-о-твет» | `MISSING_EVENT` |
| S4 | ERROR (Ошибка) | Передача параметров | `MISSING_PARAMETER` (ivId) |
| S5A | ERROR (Ошибка) | Обработка в «Тет-о-твет» | `STATUS_MISMATCH` |
| S5B | ERROR (Ошибка) | Вознаграждение | `AMOUNT_MISMATCH` |
| S6 | ERROR (Ошибка) | Начало прохождения | `NO_RESPONSE` |
| S7 | ERROR (Ошибка) | Возврат в «Тет-о-твет» | `DUPLICATE_EVENT` |

Полные примеры запросов и ответов по всем сценариям - в [docs/examples.md](docs/examples.md).

## Тесты

```
./gradlew test
```

51 автотест (JUnit 5): модуль сравнения отдельно, эмуляторы, все обязательные сценарии, повторы, сводка, ошибки API по HTTP и сохранность данных после перезапуска. Отчёт: `build/reports/tests/test/index.html`. Подробно - в [docs/testing.md](docs/testing.md).

## Структура проекта

```
src/main/java/ru/hackathon/qaservice/
    Main.java, QaApplication.java      запуск и сборка компонентов
    AppConfig.java, Json.java          настройки, общий ObjectMapper
    api/                               REST API: маршруты, контроллеры, DTO, обработка ошибок
    qa/                                логика QA-сервиса: QaService, ChainChecker (сравнение и журнал)
    qa/model/                          запуск, ожидаемые и фактические значения, журнал, ошибки
    emulator/                          контракт между системами: интерфейсы, события, сбои
    emulator/surveystudio/             эмулятор Survey Studio
    emulator/tetotvet/                 эмулятор «Тет-о-твет»
    persistence/                       JDBC-репозитории, транзакции, создание схемы и seed
src/main/resources/
    application.properties             настройки
    db/schema.sql, db/seed.sql         схема БД и тестовые данные
    public/                            веб-интерфейс (HTML + JS)
src/test/java/                         тесты
docs/                                  документация
http/requests.http                     запросы для IntelliJ IDEA
scripts/                               создание БД и демо-скрипты
```

## Документация

- [docs/architecture.md](docs/architecture.md) - архитектура, компоненты, логика проверки, модель данных
- [docs/api.md](docs/api.md) - описание API: маршруты, форматы, ошибки
- [docs/testing.md](docs/testing.md) - тесты, результаты, ручные проверки, ограничения
- [docs/examples.md](docs/examples.md) - примеры запросов и ответов по всем сценариям
- [docs/decisions.md](docs/decisions.md) - архитектурные решения команды

## Известные ограничения

- Выполнение синхронное: `execute` отвечает, когда вся цепочка пройдена (ТЗ это допускает). Для S6 это занимает время тайм-аута, 2 секунды по умолчанию.
- Пользователей и ролей нет (по ТЗ не нужны), API открыт всем, кто может достучаться до порта.
- Проекты, профили и сценарии меняются только через `seed.sql` или напрямую в БД, API для их редактирования нет (по ТЗ не требуется).
- Миграций схемы нет, таблицы создаются через `CREATE TABLE IF NOT EXISTS`. Если поменять структуру таблиц, базу придётся пересоздать.
- Веб-интерфейс сделан минимальным: без пагинации и фильтров.
