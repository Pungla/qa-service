# QA-сервис для проверки интеграции Survey Studio и «Тет-о-твет»

Сервис проверяет, как «Тет-о-твет» обрабатывает результаты опросов Survey Studio. Обе системы работают как локальные эмуляторы на синтетических
данных. Для каждого запуска можно посмотреть, где прервалась цепочка, какие параметры пришли и совпали ли статус и сумма с ожиданиями.

## Быстрый запуск

Нужны JDK 17 и Docker с Compose v2. Для первого запуска потребуется доступ к сети, чтобы скачать Gradle, зависимости и образ PostgreSQL.

```bash
docker compose up -d --wait
./gradlew run
```

Откройте [веб-интерфейс](http://localhost:8080/), выберите S4 и нажмите «Создать и выполнить». В журнале на этапе передачи параметров появится
`MISSING_PARAMETER` для `ivId`. Это ожидаемый результат S4. Для сравнения запустите S1, где возвращаются статус `rewarded` и сумма 100.

Для проверки через терминал запустите `./scripts/demo.sh` во втором окне. Скрипту нужны Bash, curl и jq. На пустой базе он создаёт восемь запусков, из
них два успешных и шесть с запланированными расхождениями.

## Технологии

Java 17, Javalin 6 (HTTP-сервер), Jackson (JSON), JDBC + HikariCP, PostgreSQL, Gradle, JUnit 5 (в тестах H2 в режиме PostgreSQL). Spring, Quarkus,
Micronaut и похожие фреймворки не используются.

## Что нужно установить

| Инструмент | Версия                             | Зачем                                     |
|------------|------------------------------------|-------------------------------------------|
| JDK        | 17 или новее (проверяли на 17.0.9) | сборка и запуск                           |
| PostgreSQL | 14 или новее (проверяли на 16.13)  | хранилище результатов                     |
| Docker     | с Compose v2                       | только если не хочется ставить PostgreSQL |

Gradle отдельно ставить не нужно: в репозитории есть Gradle Wrapper (`gradlew`, `gradlew.bat`), при первом запуске он сам скачает Gradle 9.9.4. Для
тестов база данных не нужна.

## Запуск

### 1. База данных

Вариант А, Docker:

```
docker compose up -d --wait
```

Поднимется PostgreSQL 16 на порту 5432 с базой `qa_service`, пользователь `qa`, пароль `qa`.

Если порт 5432 занят, задайте другой порт при запуске обоих компонентов.

```bash
QA_DB_PORT=5433 docker compose up -d --wait
DB_URL=jdbc:postgresql://localhost:5433/qa_service ./gradlew run
```

Команда `docker compose down` остановит контейнер и сохранит данные в томе.

Вариант Б, установленный PostgreSQL:

```
psql -U postgres -f scripts/create-db.sql
```

Скрипт создаёт пользователя `qa` с паролем `qa` и базу `qa_service`.

Таблицы создавать не нужно: при старте сервис сам выполняет `db/schema.sql` и загружает тестовые данные из `db/seed.sql`.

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

Настройки лежат в `src/main/resources/application.properties`. Любой параметр можно переопределить переменной окружения или системным свойством
(`-Dserver.port=9090`), либо положить свой `application.properties` в папку, из которой запускается сервис.

| Параметр                       | Переменная окружения           | По умолчанию                                  |
|--------------------------------|--------------------------------|-----------------------------------------------|
| `server.port`                  | `SERVER_PORT`                  | `8080`                                        |
| `db.url`                       | `DB_URL`                       | `jdbc:postgresql://localhost:5432/qa_service` |
| `db.user`                      | `DB_USER`                      | `qa`                                          |
| `db.password`                  | `DB_PASSWORD`                  | `qa`                                          |
| `db.pool-size`                 | `DB_POOL_SIZE`                 | `5`                                           |
| `seed.enabled`                 | `SEED_ENABLED`                 | `true`                                        |
| `emulator.response-timeout-ms` | `EMULATOR_RESPONSE_TIMEOUT_MS` | `2000`                                        |

Например, если PostgreSQL на другом порту: `DB_URL=jdbc:postgresql://localhost:5433/qa_service ./gradlew run`, в PowerShell:
`$env:DB_URL="jdbc:postgresql://localhost:5433/qa_service"; .\gradlew.bat run`.

## Тестовые данные

Загружаются при каждом старте (если `seed.enabled=true`) из `src/main/resources/db/seed.sql`. Уже существующие записи не дублируются и не
перезаписываются.

| Наш идентификатор | В ТЗ                  | Что это                                                          |
|-------------------|-----------------------|------------------------------------------------------------------|
| `P1`              | P1                    | тестовый проект                                                  |
| `PR1`, `PR2`      | тестовый профиль      | синтетические респонденты                                        |
| `S1`              | сценарий 1            | успешное прохождение с вознаграждением, ожидается rewarded и 100 |
| `S2`              | сценарий 2            | завершение без вознаграждения, ожидается no_reward и 0           |
| `S3`              | сценарий 3            | Survey Studio не формирует событие возврата                      |
| `S4`              | сценарий 4            | в событии возврата нет параметра ivId                            |
| `S5A`             | сценарий 5, вариант 1 | «Тет-о-твет» возвращает no_reward и 100 вместо rewarded и 100    |
| `S5B`             | сценарий 5, вариант 2 | «Тет-о-твет» возвращает rewarded и 50 вместо rewarded и 100      |
| `S6`              | доп. задание          | Survey Studio не отвечает на запрос начала прохождения           |
| `S7`              | доп. задание          | Survey Studio передаёт событие возврата два раза                 |

QA_Run_ID, InterviewUUID и ivId - это UUID, их создают QA-сервис и эмуляторы во время работы.

## Как проверить сценарии

Пример для S3 в Bash с curl и jq. Вместо S3 можно подставить любой идентификатор из таблицы.

```bash
base=http://localhost:8080/api
id=$(curl -fsS "$base/runs" -H "Content-Type: application/json" -d '{"projectId":"P1","scenarioId":"S3","profileId":"PR1"}' | jq -er '.qaRunId')
curl -fsS -X POST "$base/runs/$id/execute"
curl -fsS "$base/runs/$id/journal"
curl -fsS "$base/projects/P1/summary"
```

В Windows PowerShell `curl` - это псевдоним `Invoke-WebRequest`, поэтому там нужен `curl.exe`, а JSON проще передать файлом (`-d "@body.json"`).
Удобнее взять готовое:

- `scripts/demo.ps1` - для Windows PowerShell: прогоняет S1-S5B, показывает журнал S3, повтор проверки, отказ на повторный execute, запуск с
  изменённой ожидаемой суммой и сводку. Запуск: `powershell -ExecutionPolicy Bypass -File scripts\demo.ps1`;
- `scripts/demo.sh` — тот же набор проверок для Bash с curl и jq;
- `http/requests.http` - все запросы для HTTP Client в IntelliJ IDEA;
- веб-интерфейс http://localhost:8080/.

Что должно получиться:

| Сценарий | Итог              | Этап первого расхождения | Код ошибки                 |
|----------|-------------------|--------------------------|----------------------------|
| S1       | SUCCESS (Успешно) | -                        | -                          |
| S2       | SUCCESS (Успешно) | -                        | -                          |
| S3       | ERROR (Ошибка)    | Возврат в «Тет-о-твет»   | `MISSING_EVENT`            |
| S4       | ERROR (Ошибка)    | Передача параметров      | `MISSING_PARAMETER` (ivId) |
| S5A      | ERROR (Ошибка)    | Обработка в «Тет-о-твет» | `STATUS_MISMATCH`          |
| S5B      | ERROR (Ошибка)    | Вознаграждение           | `AMOUNT_MISMATCH`          |
| S6       | ERROR (Ошибка)    | Начало прохождения       | `NO_RESPONSE`              |
| S7       | ERROR (Ошибка)    | Возврат в «Тет-о-твет»   | `DUPLICATE_EVENT`          |

Полные примеры запросов и ответов по всем сценариям - в [docs/examples.md](docs/examples.md).

## Тесты

```
./gradlew test
```

56 автотестов на JUnit 5 проверяют модуль сравнения, эмуляторы, все обязательные сценарии, повторы, сводка, ошибки API по HTTP и сохранность данных
после перезапуска. Отчёт: `build/reports/tests/test/index.html`. Подробно - в [docs/testing.md](docs/testing.md).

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

- Выполнение синхронное: `execute` отвечает, когда вся цепочка пройдена (ТЗ это допускает). Для S6 это занимает время тайм-аута, 2 секунды по
  умолчанию.
- Пользователей и ролей нет (по ТЗ не нужны), API открыт всем, кто может достучаться до порта.
- Проекты, профили и сценарии добавляются через `seed.sql`. Существующие записи редактируются напрямую в БД.
- Миграций схемы нет, таблицы создаются через `CREATE TABLE IF NOT EXISTS`. Если поменять структуру таблиц, базу придётся пересоздать.
- Веб-интерфейс сделан минимальным: без пагинации и фильтров.
