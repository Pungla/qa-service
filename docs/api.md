# Описание REST API

Базовый адрес по умолчанию: `http://localhost:8080`. Все ответы в JSON (UTF-8), время в формате ISO-8601 с часовым поясом сервера.

Маршруты и формат JSON мы выбрали сами, в ТЗ они не заданы. Внутренние операции эмуляторов и сравнения отдельных маршрутов не имеют (ТЗ это разрешает), они выполняются внутри `execute`.

## Список операций

| № ТЗ | Операция | Метод и маршрут | Успешный ответ |
|---|---|---|---|
| 1 | Создать тестовый запуск | `POST /api/runs` | 201 + запуск в статусе `PENDING` |
| 2 | Запустить сценарий | `POST /api/runs/{qaRunId}/execute` | 200 + итог проверки |
| 7 | Получить результат запуска | `GET /api/runs/{qaRunId}` | 200 |
| 8 | Получить журнал событий | `GET /api/runs/{qaRunId}/journal` | 200 |
| 9 | История запусков проекта | `GET /api/projects/{projectId}/runs` | 200 |
| 10 | Сводка по проекту | `GET /api/projects/{projectId}/summary` | 200 |
| 11 | Повторить проверку | `POST /api/runs/{qaRunId}/repeat` | 201 + итог нового запуска |
| - | Проекты | `GET /api/projects` | 200 |
| - | Сценарии проекта | `GET /api/projects/{projectId}/scenarios` | 200 |
| - | Тестовые профили | `GET /api/profiles` | 200 |
| - | Проверка, что сервис жив | `GET /api/health` | 200 `{"status":"UP"}` |

Операции 3-6 из ТЗ (эмуляция прохождения, возврата, обработки и сравнение) выполняются при вызове `execute`.

## Статусы проверки

| В API | В ТЗ | Когда |
|---|---|---|
| `PENDING` | Ожидает проверки | запуск создан, но ещё не выполнен |
| `SUCCESS` | Успешно | все обязательные события и значения совпали с ожидаемыми |
| `ERROR` | Ошибка | нет обязательного события, некорректные параметры, расхождение статуса или суммы |

В каждом ответе рядом со `status` есть `statusText` с русской формулировкой.

## 1. Создать запуск

`POST /api/runs`

```json
{
  "projectId": "P1",
  "scenarioId": "S1",
  "profileId": "PR1",
  "expectedStatus": "rewarded",
  "expectedAmount": 100
}
```

| Поле | Обязательное | Описание |
|---|---|---|
| `projectId` | да | Project_ID |
| `scenarioId` | да | Scenario_ID, сценарий должен относиться к проекту |
| `profileId` | да | Profile_ID синтетического респондента |
| `expectedStatus` | нет | ожидаемый итоговый статус: `rewarded` или `no_reward`. Если не передан - берётся из сценария |
| `expectedAmount` | нет | ожидаемая сумма, целое от 0 до 1000000. Если не передана - берётся из сценария |

Настройки сбоя в запросе не передаются: они берутся из сценария и копируются в запуск вместе с остальными настройками (снимок сценария). Поэтому повтор запуска воспроизводит тот же сбой, даже если сценарий потом поменяют.

Ожидаемые значения можно переопределить, чтобы проверить, что QA-сервис сам находит расхождение (п. 6.2 ТЗ): например, для S1 передать `"expectedAmount": 200` - эмулятор по своим правилам начислит 100, и проверка закончится ошибкой `AMOUNT_MISMATCH`.

Ответ `201 Created`, заголовок `Location: /api/runs/{qaRunId}`:

```json
{
  "qaRunId" : "5b7f1c8e-3f0a-4a59-9d0e-2a4f0c6f1e21",
  "projectId" : "P1",
  "scenarioId" : "S1",
  "scenarioName" : "Успешное прохождение с вознаграждением",
  "profileId" : "PR1",
  "status" : "PENDING",
  "statusText" : "Ожидает проверки",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : { "surveyStatus" : "completed", "status" : "rewarded", "amount" : 100 },
  "actual" : { "interviewUuid" : null, "ivId" : null, "surveyStatus" : null, "status" : null, "amount" : null },
  "errorStage" : null,
  "errorStageName" : null,
  "errorCount" : 0,
  "errors" : [ ],
  "createdAt" : "2026-12-14T22:10:31.512+03:00",
  "finishedAt" : null
}
```

## 2. Выполнить запуск

`POST /api/runs/{qaRunId}/execute`, тело не нужно.

Выполняется синхронно: эмуляторы проходят цепочку, QA-сервис сравнивает события с ожидаемыми значениями, сохраняет журнал, ошибки и итог (всё в одной транзакции) и возвращает запуск в том же формате, что и при создании, но уже с `actual`, `errors` и итоговым статусом.

Пример ответа для сценария S4 (нет `ivId`), сокращённо:

```json
{
  "qaRunId" : "…",
  "scenarioId" : "S4",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "actual" : { "interviewUuid" : "…", "ivId" : "…", "surveyStatus" : "completed", "status" : null, "amount" : null },
  "errorStage" : "PARAMETERS",
  "errorStageName" : "Передача параметров",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "code" : "MISSING_PARAMETER",
    "codeDescription" : "Отсутствует обязательный параметр",
    "message" : "Отсутствует обязательный параметр ivId",
    "expected" : "…ожидаемый ivId…",
    "actual" : "отсутствует",
    "detectedAt" : "…"
  } ]
}
```

Запуск выполняется один раз. Повторный `execute` для завершённого запуска возвращает `409 RUN_ALREADY_EXECUTED`, сохранённые данные при этом не меняются. Два одновременных `execute` одного запуска тоже не пройдут оба: строка запуска блокируется (`SELECT ... FOR UPDATE`), а итог записывается только если запуск ещё в `PENDING`.

## 7. Результат запуска

`GET /api/runs/{qaRunId}` - тот же формат, что у `execute`.

## 8. Журнал запуска

`GET /api/runs/{qaRunId}/journal`

```json
{
  "qaRunId" : "…",
  "projectId" : "P1",
  "scenarioId" : "S3",
  "scenarioName" : "Ошибка возврата",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "total" : 10,
  "entries" : [ {
    "seq" : 6,
    "time" : "2026-12-14T22:11:02.418+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в «Тет-о-твет»",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "…",
    "interviewUuid" : "…",
    "ivId" : "…",
    "expected" : "Survey Studio формирует событие возврата результата в «Тет-о-твет»",
    "actual" : "Событие отсутствует",
    "result" : "MISSING",
    "resultText" : "Событие отсутствует",
    "error" : "Событие возврата в «Тет-о-твет» не сформировано после завершения опроса",
    "data" : null
  } ]
}
```

Поля записи (они же требования п. 3.3 ТЗ):

| Поле | Что это |
|---|---|
| `seq` | порядковый номер, записи отдаются по возрастанию |
| `time` | время события эмулятора, а для отсутствующего события - время, когда QA-сервис зафиксировал его отсутствие |
| `stage` / `stageName` | этап проверки |
| `projectId`, `qaRunId`, `interviewUuid`, `ivId` | идентификаторы, если они уже сформированы к этому этапу |
| `source` / `sourceName` | `SURVEY_STUDIO`, `TET_O_TVET` или `QA_SERVICE` |
| `eventType` | тип события эмулятора, к которому относится запись |
| `expected` | ожидаемый результат |
| `actual` | фактический результат или «Событие отсутствует» |
| `result` / `resultText` | результат сравнения (см. ниже) |
| `error` | описание ошибки, если она есть |
| `data` | исходные данные события, например полное сообщение возврата |

Значения `result`:

| Значение | Смысл |
|---|---|
| `OK` | совпадает с ожидаемым |
| `MISMATCH` | расхождение |
| `MISSING` | обязательного события нет |
| `SKIPPED` | этап не выполнялся, потому что цепочка прервалась раньше (это следствие первой ошибки, отдельной ошибкой не считается) |
| `INFO` | информационная запись (создание запуска, сообщение «Тет-о-твет» о том, что Survey Studio не ответил) |

Этапы (`stage`) в порядке прохождения: `RUN_CREATED` (создание запуска), `SURVEY_START` (начало прохождения), `SURVEY_COMPLETE` (завершение опроса), `SURVEY_STATUS` (статус Survey Studio), `RESULT_RETURN` (возврат в «Тет-о-твет»), `PARAMETERS` (передача параметров), `PROCESSING` (обработка в «Тет-о-твет»), `REWARD` (вознаграждение), `RESULT` (итог проверки).

## 9. История запусков

`GET /api/projects/{projectId}/runs` - все запуски проекта, новые сверху.

```json
{
  "projectId" : "P1",
  "total" : 2,
  "runs" : [ {
    "qaRunId" : "…",
    "scenarioId" : "S3",
    "scenarioName" : "Ошибка возврата",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : "…",
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : null,
    "actualAmount" : null,
    "errorStage" : "RESULT_RETURN",
    "errorStageName" : "Возврат в «Тет-о-твет»",
    "errorCount" : 1,
    "createdAt" : "…",
    "finishedAt" : "…"
  } ]
}
```

## 10. Сводка по проекту

`GET /api/projects/{projectId}/summary`

```json
{
  "projectId" : "P1",
  "projectName" : "Тестовый проект P1",
  "total" : 7,
  "success" : 2,
  "error" : 4,
  "pending" : 1,
  "byScenario" : [ {
    "scenarioId" : "S1",
    "scenarioName" : "Успешное прохождение с вознаграждением",
    "total" : 2,
    "success" : 1,
    "error" : 0,
    "pending" : 1
  } ],
  "errorCount" : 4,
  "errors" : [ {
    "qaRunId" : "…",
    "scenarioId" : "S3",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в «Тет-о-твет»",
    "code" : "MISSING_EVENT",
    "message" : "Событие возврата в «Тет-о-твет» не сформировано после завершения опроса",
    "expected" : "…",
    "actual" : "событие отсутствует",
    "detectedAt" : "…"
  } ]
}
```

`total = success + error + pending`. В `errors` - все ошибки всех запусков проекта с указанием запуска и этапа.

## 11. Повторить проверку

`POST /api/runs/{qaRunId}/repeat`, тело не нужно.

Создаёт новый запуск с новым `qaRunId` и настройками исходного запуска (снимок сценария и ожидаемые значения), сразу выполняет его и возвращает `201` с итогом нового запуска. У нового запуска `repeatedFrom` = исходный `qaRunId`. Исходный запуск, его журнал и итог не меняются.

Повторять можно только завершённый запуск: для запуска в `PENDING` вернётся `409 RUN_NOT_FINISHED` (его нужно просто выполнить).

## Справочники

`GET /api/projects` - список проектов `[{"id","name","description"}]`.

`GET /api/projects/{projectId}/scenarios` - сценарии проекта с настройками эмуляции и ожидаемыми значениями по умолчанию:

```json
[ {
  "id" : "S4",
  "projectId" : "P1",
  "name" : "Ошибка передачи параметров",
  "description" : "Событие возврата сформировано, но в нём нет обязательного параметра ivId",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "MISSING_PARAM",
    "failureDescription" : "Survey Studio не передаёт обязательный параметр",
    "failureValue" : "ivId"
  },
  "expected" : { "surveyStatus" : "completed", "status" : "rewarded", "amount" : 100 }
} ]
```

`GET /api/profiles` - тестовые профили `[{"id","name","description"}]`.

## Ошибки API

Формат всегда один:

```json
{
  "code" : "RUN_NOT_FOUND",
  "message" : "Запуск с QA_Run_ID=… не найден"
}
```

| HTTP | code | Когда |
|---|---|---|
| 400 | `EMPTY_BODY` | у `POST /api/runs` нет тела |
| 400 | `BAD_JSON` | битый JSON, неизвестное поле, значение не того типа (например `"expectedAmount": "abc"` или `100.5`) |
| 400 | `VALIDATION_ERROR` | не заполнено обязательное поле, неизвестный `expectedStatus`, сумма вне диапазона |
| 400 | `SCENARIO_NOT_IN_PROJECT` | сценарий относится к другому проекту |
| 404 | `PROJECT_NOT_FOUND` | нет такого проекта |
| 404 | `SCENARIO_NOT_FOUND` | нет такого сценария |
| 404 | `PROFILE_NOT_FOUND` | нет такого профиля |
| 404 | `RUN_NOT_FOUND` | нет такого запуска |
| 404 | `NOT_FOUND` | нет такого маршрута |
| 409 | `RUN_ALREADY_EXECUTED` | запуск уже выполнен, повторный `execute` запрещён |
| 409 | `RUN_NOT_FINISHED` | повторить можно только выполненный запуск |
| 500 | `INTERNAL_ERROR` | непредвиденная ошибка (подробности в логе сервиса) |

Ошибочные запросы ничего не записывают в БД: создание запуска и выполнение идут в транзакции и при ошибке откатываются целиком.

## Коды ошибок проверки

Это не ошибки API, а расхождения, которые QA-сервис нашёл в цепочке (поле `errors[].code` у запуска и в сводке).

| code | Этап | Что значит |
|---|---|---|
| `MISSING_EVENT` | любой | обязательное событие не сформировано |
| `NO_RESPONSE` | Начало прохождения | Survey Studio не ответил на запрос начала прохождения (доп. сценарий S6) |
| `EMULATOR_FAILURE` | Начало прохождения | вызов эмулятора завершился исключением |
| `ID_MISMATCH` | Начало / Завершение | событие не связано с запуском (чужой Project_ID, QA_Run_ID, InterviewUUID или ivId) |
| `WRONG_SURVEY_STATUS` | Статус Survey Studio | survey_status не совпал с ожидаемым |
| `REWARD_ELIGIBLE_MISMATCH` | Статус Survey Studio | reward_eligible не соответствует сценарию |
| `MISSING_PARAMETER` | Передача параметров | в сообщении возврата нет обязательного параметра |
| `INVALID_PARAMETER` | Передача параметров | параметр null, пустой, не того типа или не совпадает с ожидаемым значением |
| `UNEXPECTED_REJECT` | Обработка | «Тет-о-твет» отклонил корректное сообщение |
| `INVALID_ACCEPTED` | Обработка | «Тет-о-твет» принял сообщение с некорректными параметрами |
| `STATUS_MISMATCH` | Обработка | итоговый статус не совпал с ожидаемым |
| `AMOUNT_MISMATCH` | Вознаграждение | сумма не совпала с ожидаемой |
| `REWARD_FLAG_MISMATCH` | Вознаграждение | факт начисления не совпал с ожидаемым |
| `DUPLICATE_EVENT` | Возврат | событие возврата передано повторно в рамках одного запуска (доп. сценарий S7) |
| `DUPLICATE_PROCESSING` | Обработка / Вознаграждение | результат обработан или вознаграждение определено повторно |
