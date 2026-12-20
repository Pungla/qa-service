# Описание решения

## Общая схема

Сервис и оба эмулятора запускаются в одном процессе. `QaService` вызывает `TetOtvetSystem` и передаёт полученные события в `ChainChecker`. Обратный
вызов из Survey Studio принимает `ResultReceiver`.

```mermaid
flowchart LR
    client["Клиент: curl, Postman, веб-интерфейс"] -->|" REST, JSON "| api["api: Javalin, контроллеры, DTO"]
    api --> qa["qa: QaService"]
    qa --> checker["qa: ChainChecker - сравнение и журнал"]
    qa -->|" TetOtvetSystem "| tt["emulator.tetotvet: эмулятор #quot;Тет-о-твет#quot;"]
    tt -->|" SurveyStudioSystem "| ss["emulator.surveystudio: эмулятор Survey Studio"]
    ss -->|" ResultReceiver: возврат результата "| tt
    qa --> repo["persistence: JDBC-репозитории"]
    repo --> db[("PostgreSQL")]
```

| Пакет                   | Что внутри                                                                                                                              |
|-------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| `api`                   | маршруты Javalin, контроллеры, DTO запросов и ответов, единый формат ошибок                                                             |
| `qa`                    | `QaService` (создание, выполнение, повтор, история, сводка), `ChainChecker` (сравнение ожидаемого и фактического, построение журнала)   |
| `qa.model`              | модель: запуск, ожидаемые и фактические значения, запись журнала, ошибка, сводка                                                        |
| `emulator`              | контракт между системами: интерфейсы `TetOtvetSystem`, `SurveyStudioSystem`, `ResultReceiver`, событие `EmulatorEvent`, настройки сбоев |
| `emulator.tetotvet`     | эмулятор "Тет-о-твет"                                                                                                                   |
| `emulator.surveystudio` | эмулятор Survey Studio                                                                                                                  |
| `persistence`           | пул соединений, транзакции, репозитории на JDBC, создание схемы и тестовых данных                                                       |

## Как проходит проверка

```mermaid
sequenceDiagram
    participant C as Клиент
    participant QA as QaService
    participant TT as "Тет-о-твет" (эмулятор)
    participant SS as Survey Studio (эмулятор)
    participant DB as PostgreSQL
    C->>QA: POST /api/runs
    QA->>DB: запуск PENDING, снимок сценария, ожидаемые значения
    C->>QA: POST /api/runs/{id}/execute
    QA->>DB: SELECT ... FOR UPDATE (запуск ещё PENDING?)
    QA->>TT: runInterview(Project_ID, QA_Run_ID, Profile_ID, настройки)
    TT->>TT: создаёт InterviewUUID (INTERVIEW_CREATED)
    TT->>SS: startSurvey (ждёт не дольше тайм-аута)
    SS-->>TT: ivId (SURVEY_STARTED)
    TT->>SS: completeSurvey
    SS-->>TT: survey_status, reward_eligible (SURVEY_COMPLETED)
    TT->>SS: returnResult
    SS->>TT: acceptResult(сообщение возврата) (RESULT_SENT)
    TT-->>SS: RESULT_ACCEPTED, STATUS_ASSIGNED, REWARD_DETERMINED
    TT-->>QA: все события по порядку
    QA->>QA: ChainChecker сравнивает события с ожидаемыми значениями
    QA->>DB: итог, журнал и ошибки в одной транзакции
    QA-->>C: итог проверки
```

1. **Создание запуска.** QA-сервис создаёт запись с новым QA_Run_ID в статусе `PENDING`, копирует в неё настройки сценария (что вернёт Survey Studio,
   какой сбой воспроизвести) и сохраняет ожидаемые значения. Ожидаемые статус и сумму можно передать в запросе, иначе они берутся из сценария. В
   журнал пишется первая запись "Создание запуска".
2. **Выполнение.** QA-сервис блокирует строку запуска, вызывает "Тет-о-твет" и получает список событий. "Тет-о-твет" создаёт InterviewUUID и
   направляет респондента в Survey Studio, Survey Studio создаёт ivId, завершает прохождение и отправляет сообщение возврата в "Тет-о-твет" (в
   настоящей интеграции это ссылка возврата, у нас - вызов метода `acceptResult`). "Тет-о-твет" проверяет сообщение и по учебным правилам присваивает
   статус и сумму.
3. **Сравнение.** `ChainChecker` проходит по этапам из ТЗ и для каждого ищет нужное событие, сравнивает его данные с ожидаемыми и пишет запись
   журнала.
4. **Сохранение.** Итог запуска, журнал и найденные ошибки сохраняются в одной транзакции. Если что-то пошло не так, откатывается всё, и запуск
   остаётся в `PENDING`.

Эмуляторы отдают только факты (события). Признака "тест прошёл" у них нет, итоговый статус определяет только `ChainChecker`, и он не смотрит ни на
номер сценария, ни на тип сбоя (это проверяет отдельный тест `verdictDoesNotDependOnFailureSetting`).

### Этапы и что на них проверяется

| Этап                     | Источник      | Что проверяется                                                                                          |
|--------------------------|---------------|----------------------------------------------------------------------------------------------------------|
| Начало прохождения       | "Тет-о-твет"  | создан InterviewUUID, событие относится к нашему Project_ID и QA_Run_ID                                  |
| Начало прохождения       | Survey Studio | создан ivId, событие связано с Project_ID, QA_Run_ID и InterviewUUID из "Тет-о-твет"                     |
| Завершение опроса        | Survey Studio | получен результат прохождения, ivId совпадает                                                            |
| Статус Survey Studio     | Survey Studio | `survey_status` равен ожидаемому (`completed`), `reward_eligible` соответствует сценарию                 |
| Возврат в "Тет-о-твет"   | Survey Studio | событие возврата сформировано                                                                            |
| Передача параметров      | Survey Studio | все 6 обязательных параметров есть, не null, не пустые, нужного типа и совпадают с ожидаемыми значениями |
| Обработка в "Тет-о-твет" | "Тет-о-твет"  | корректное сообщение принято, некорректное - отклонено; присвоенный статус равен ожидаемому              |
| Вознаграждение           | "Тет-о-твет"  | сумма и факт начисления совпадают с ожидаемыми                                                           |
| Итог проверки            | QA-сервис     | `SUCCESS`, если ошибок нет, иначе `ERROR` и этап первого расхождения                                     |

Если обязательного события нет, это ошибка `MISSING_EVENT` на этом этапе, и цепочка считается прерванной: следующие этапы попадают в журнал как "Этап
не выполнялся" с указанием, на каком этапе цепочка прервалась. Так из журнала сразу видно, где было первое расхождение и что дальше обработки не было,
а в списке ошибок только настоящая причина, без каскада из её последствий.

Порядок событий определяется их позицией в ответе эмулятора. Это позволяет различать повторные доставки даже при одинаковом времени и содержимом.

События, которые не вошли в основную цепочку (например, второе событие возврата), проверяются отдельно и пишутся в журнал в порядке возникновения.

### Учебные правила "Тет-о-твет"

- `survey_status = completed` и `reward_eligible = true` -> статус `rewarded`, сумма 100;
- `survey_status = completed` и `reward_eligible = false` -> статус `no_reward`, сумма 0;
- нет сообщения возврата -> обработка не начинается;
- в сообщении нет обязательного параметра, параметр пустой или не совпадает с прохождением -> сообщение отклоняется, статус и сумма не определяются;
- повторное сообщение по уже обработанному прохождению -> игнорируется, второго начисления нет.

### Воспроизводимые сбои

Сбой задаётся в сценарии (`failure_type`, `failure_value`), копируется в запуск и меняет только поведение эмулятора, а не ожидаемые значения.

| Тип сбоя             | Сценарий | Где воспроизводится | Что меняется                                                                                                |
|----------------------|----------|---------------------|-------------------------------------------------------------------------------------------------------------|
| `NO_CALLBACK`        | S3       | Survey Studio       | после завершения опроса событие возврата не формируется                                                     |
| `MISSING_PARAM`      | S4       | Survey Studio       | из сообщения возврата убирается параметр из `failure_value` (`ivId`)                                        |
| `WRONG_STATUS`       | S5A      | "Тет-о-твет"        | статус заменяется на `failure_value` (`no_reward`), сумма считается по правилам (100)                       |
| `WRONG_AMOUNT`       | S5B      | "Тет-о-твет"        | сумма заменяется на `failure_value` (50)                                                                    |
| `NO_RESPONSE`        | S6       | Survey Studio       | не отвечает на запрос начала прохождения, "Тет-о-твет" перестаёт ждать через `emulator.response-timeout-ms` |
| `DUPLICATE_CALLBACK` | S7       | Survey Studio       | сообщение возврата отправляется дважды                                                                      |

## Модель данных

```mermaid
erDiagram
    project ||--o{ scenario : "сценарии"
    project ||--o{ qa_run : "запуски"
    scenario ||--o{ qa_run : "по сценарию"
    test_profile ||--o{ qa_run : "профиль"
    qa_run ||--o{ journal_entry : "журнал"
    qa_run ||--o{ run_error : "ошибки"
    qa_run |o--o{ qa_run : "repeated_from"

    project {
        varchar id PK
        varchar name
        varchar description
    }
    test_profile {
        varchar id PK
        varchar name
        varchar description
    }
    scenario {
        varchar id PK
        varchar project_id FK
        varchar name
        varchar survey_status
        boolean reward_eligible
        varchar failure_type
        varchar failure_value
        varchar expected_survey_status
        varchar expected_status
        int expected_amount
    }
    qa_run {
        varchar id PK "QA_Run_ID"
        varchar project_id FK
        varchar scenario_id FK
        varchar profile_id FK
        varchar repeated_from FK
        varchar status "PENDING, SUCCESS, ERROR"
        varchar failure_type "снимок сценария"
        varchar expected_status
        int expected_amount
        varchar interview_uuid
        varchar iv_id
        varchar actual_status
        int actual_amount
        varchar error_stage
        timestamptz created_at
        timestamptz finished_at
    }
    journal_entry {
        bigint id PK
        varchar run_id FK
        int seq
        timestamptz event_time
        varchar stage
        varchar source
        varchar event_type
        varchar expected
        varchar actual
        varchar result
        varchar error_text
        varchar data_json
    }
    run_error {
        bigint id PK
        varchar run_id FK
        int seq
        varchar stage
        varchar code
        varchar message
        varchar expected
        varchar actual
        timestamptz detected_at
    }
```

| Таблица         | Что хранит                                                                                                                                                                                                                    |
|-----------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `project`       | тестовые проекты (P1)                                                                                                                                                                                                         |
| `test_profile`  | синтетические респонденты (PR1, PR2)                                                                                                                                                                                          |
| `scenario`      | определения сценариев: поведение эмуляторов (`survey_status`, `reward_eligible`, `failure_type`, `failure_value`) и ожидаемый результат по умолчанию                                                                          |
| `qa_run`        | запуски: связи QA_Run_ID с Project_ID, Scenario_ID, Profile_ID, InterviewUUID и ivId; снимок настроек сценария; ожидаемые и фактические значения; итоговый статус и этап первой ошибки; ссылка на исходный запуск при повторе |
| `journal_entry` | журнал: события и сравнения по этапам, упорядочены по `seq` внутри запуска (уникальность `run_id + seq`); в `data_json` - исходные данные события, например полное сообщение возврата                                         |
| `run_error`     | найденные ошибки с этапом и кодом, по ним строится сводка по проекту                                                                                                                                                          |

Полный DDL - в `src/main/resources/db/schema.sql`. Схема создаётся при старте (`CREATE TABLE IF NOT EXISTS`), тестовые данные заливаются из `seed.sql`
(`INSERT ... ON CONFLICT DO NOTHING`), поэтому перезапуск ничего не ломает и не дублирует.

## Согласованность данных и повторные действия

- **Снимок сценария.** Настройки сценария копируются в запуск при создании. Повтор берёт настройки из исходного запуска, а не из сценария, поэтому
  воспроизводит ту же проверку.
- **Запуск выполняется один раз.** `execute` блокирует строку запуска (`SELECT ... FOR UPDATE`), а итог записывается условием
  `WHERE status = 'PENDING'`. Повторный `execute` завершённого запуска получает `409`, два одновременных `execute` не пройдут оба (это проверяет тест
  `parallelExecuteRunsOnlyOnce`).
- **Одна транзакция.** Итог запуска, все записи журнала и ошибки сохраняются вместе. Ошибочный запрос (неизвестный проект, битый JSON) ничего в БД не
  пишет.
- **Чтение результатов.** Для результата, журнала и сводки каждый запрос API читает данные в транзакции `REPEATABLE READ`. Счётчики и список ошибок в
  одном ответе относятся к одному состоянию БД.
- **Журнал только дополняется.** Записи журнала не меняются и не удаляются, повтор проверки создаёт новый запуск со своим журналом.
- **Упавший эмулятор.** Если вызов эмулятора выбросил исключение, запуск не теряется: проверка завершается статусом `ERROR` с кодом
  `EMULATOR_FAILURE`.

## Идентификаторы и статусы

- Project_ID, Scenario_ID, Profile_ID - читаемые идентификаторы из seed (`P1`, `S1`...`S7`, `PR1`).
- QA_Run_ID создаёт QA-сервис, InterviewUUID - эмулятор "Тет-о-твет", ivId - эмулятор Survey Studio. Все три - UUID.
- Статусы проверки в API: `PENDING` (Ожидает проверки), `SUCCESS` (Успешно), `ERROR` (Ошибка). Русская формулировка отдаётся рядом в поле
  `statusText`.
