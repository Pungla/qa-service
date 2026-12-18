# Примеры запросов и ответов

Примеры получены на PostgreSQL 18.3 с данными из `seed.sql`. При повторении запросов подставляйте `qaRunId` из ответа на создание запуска. Значения
`InterviewUUID`, `ivId` и время событий тоже будут отличаться.

Повторить те же проверки можно:

- командами curl из этого файла (в Windows PowerShell пишите `curl.exe`, а JSON удобнее передавать файлом: `-d "@body.json"`);
- для обязательных сценариев — скриптом `scripts/demo.ps1` (Windows) или `scripts/demo.sh` (Bash, curl и jq);
- файлом `http/requests.http` в IntelliJ IDEA;
- через веб-интерфейс http://localhost:8080/.

Что внутри:

1. Справочные данные (проект, профили, сценарии)
2. Сценарий 1 - создание, выполнение, полный журнал
3. Сценарий 2 - выполнение
4. Сценарий 3 - выполнение и журнал (нет события возврата)
5. Сценарий 4 - выполнение и журнал (нет ivId)
6. Сценарий 5, варианты 1 и 2 - неверный статус, неверная сумма
7. Изменённая ожидаемая сумма - QA-сервис сам находит расхождение
8. Повторные действия - 409 на повторный execute, повтор проверки, исходный запуск не изменился
9. Доп. задание - сценарии S6 и S7 с журналами
10. Незавершённый запуск, история и сводка по проекту
11. Ошибки API

## Справочные данные

### Проекты

```bash
curl http://localhost:8080/api/projects
```

Ответ: `HTTP/1.1 200 OK`

```json
[ {
  "id" : "P1",
  "name" : "Тестовый проект P1",
  "description" : "Синтетический проект для проверки цепочки Survey Studio и \"Тет-о-твет\""
} ]
```

### Тестовые профили

```bash
curl http://localhost:8080/api/profiles
```

Ответ: `HTTP/1.1 200 OK`

```json
[ {
  "id" : "PR1",
  "name" : "Тестовый респондент 1",
  "description" : "Синтетический профиль: 30 лет, Москва"
}, {
  "id" : "PR2",
  "name" : "Тестовый респондент 2",
  "description" : "Синтетический профиль: 45 лет, Казань"
} ]
```

### Сценарии проекта P1

```bash
curl http://localhost:8080/api/projects/P1/scenarios
```

Ответ: `HTTP/1.1 200 OK`

```json
[ {
  "id" : "S1",
  "projectId" : "P1",
  "name" : "Успешное прохождение с вознаграждением",
  "description" : "Опрос завершён, reward_eligible = true, возврат содержит все параметры. Ожидается rewarded и 100",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
}, {
  "id" : "S2",
  "projectId" : "P1",
  "name" : "Завершение без вознаграждения",
  "description" : "Опрос завершён, reward_eligible = false, возврат корректный. Ожидается no_reward и 0",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : false,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "no_reward",
    "amount" : 0
  }
}, {
  "id" : "S3",
  "projectId" : "P1",
  "name" : "Ошибка возврата",
  "description" : "Опрос завершён, но Survey Studio не формирует событие возврата в \"Тет-о-твет\"",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NO_CALLBACK",
    "failureDescription" : "Survey Studio не формирует событие возврата",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
}, {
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
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
}, {
  "id" : "S5A",
  "projectId" : "P1",
  "name" : "Несоответствие статуса",
  "description" : "\"Тет-о-твет\" возвращает no_reward и 100, а ожидается rewarded и 100",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "WRONG_STATUS",
    "failureDescription" : "\"Тет-о-твет\" присваивает другой статус",
    "failureValue" : "no_reward"
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
}, {
  "id" : "S5B",
  "projectId" : "P1",
  "name" : "Несоответствие суммы",
  "description" : "\"Тет-о-твет\" возвращает rewarded и 50, а ожидается rewarded и 100",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "WRONG_AMOUNT",
    "failureDescription" : "\"Тет-о-твет\" определяет другую сумму",
    "failureValue" : "50"
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
}, {
  "id" : "S6",
  "projectId" : "P1",
  "name" : "Нет ответа Survey Studio (доп. задание)",
  "description" : "Survey Studio не отвечает на запрос начала прохождения, \"Тет-о-твет\" не дожидается ответа",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NO_RESPONSE",
    "failureDescription" : "Survey Studio не отвечает на запрос начала прохождения",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
}, {
  "id" : "S7",
  "projectId" : "P1",
  "name" : "Повторная передача возврата (доп. задание)",
  "description" : "Survey Studio отправляет событие возврата два раза в рамках одного прохождения",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "DUPLICATE_CALLBACK",
    "failureDescription" : "Survey Studio передаёт событие возврата повторно",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  }
} ]
```

## Сценарий 1. Успешное прохождение с вознаграждением

### Создать запуск

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S1", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`

```json
{
  "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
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
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : null,
    "ivId" : null,
    "surveyStatus" : null,
    "status" : null,
    "amount" : null
  },
  "errorStage" : null,
  "errorStageName" : null,
  "errorCount" : 0,
  "errors" : [ ],
  "createdAt" : "2026-12-14T21:58:53.783+03:00",
  "finishedAt" : null
}
```

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/91978fe2-4688-40e0-80f7-acf5c37894f2/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
  "projectId" : "P1",
  "scenarioId" : "S1",
  "scenarioName" : "Успешное прохождение с вознаграждением",
  "profileId" : "PR1",
  "status" : "SUCCESS",
  "statusText" : "Успешно",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "errorStage" : null,
  "errorStageName" : null,
  "errorCount" : 0,
  "errors" : [ ],
  "createdAt" : "2026-12-14T21:58:53.783+03:00",
  "finishedAt" : "2026-12-14T21:58:53.865+03:00"
}
```

### Журнал запуска

```bash
curl http://localhost:8080/api/runs/91978fe2-4688-40e0-80f7-acf5c37894f2/journal
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
  "projectId" : "P1",
  "scenarioId" : "S1",
  "scenarioName" : "Успешное прохождение с вознаграждением",
  "status" : "SUCCESS",
  "statusText" : "Успешно",
  "total" : 11,
  "entries" : [ {
    "seq" : 1,
    "time" : "2026-12-14T21:58:53.783+03:00",
    "stage" : "RUN_CREATED",
    "stageName" : "Создание запуска",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : null,
    "ivId" : null,
    "expected" : "Ожидается: survey_status=completed, status=rewarded, amount=100",
    "actual" : "Запуск создан: сценарий S1 \"Успешное прохождение с вознаграждением\", профиль PR1, сбой: нет",
    "result" : "INFO",
    "resultText" : "Информация",
    "error" : null,
    "data" : null
  }, {
    "seq" : 2,
    "time" : "2026-12-14T21:58:53.84+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "INTERVIEW_CREATED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : null,
    "expected" : "\"Тет-о-твет\" создаёт InterviewUUID и передаёт данные в Survey Studio",
    "actual" : "InterviewUUID=e0e374cb-9f54-4617-8797-ac41d3535996, Project_ID=P1, QA_Run_ID=91978fe2-4688-40e0-80f7-acf5c37894f2",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 3,
    "time" : "2026-12-14T21:58:53.841+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_STARTED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "ivId=40186b73-ab06-4b2f-88d0-3dece58b1752, InterviewUUID=e0e374cb-9f54-4617-8797-ac41d3535996, Project_ID=P1, QA_Run_ID=91978fe2-4688-40e0-80f7-acf5c37894f2",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 4,
    "time" : "2026-12-14T21:58:53.841+03:00",
    "stage" : "SURVEY_COMPLETE",
    "stageName" : "Завершение опроса",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "Survey Studio сообщает о завершении прохождения и передаёт результат",
    "actual" : "Прохождение ivId=40186b73-ab06-4b2f-88d0-3dece58b1752 завершено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 5,
    "time" : "2026-12-14T21:58:53.841+03:00",
    "stage" : "SURVEY_STATUS",
    "stageName" : "Статус Survey Studio",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "survey_status=completed, reward_eligible=true",
    "actual" : "survey_status=completed, reward_eligible=true",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 6,
    "time" : "2026-12-14T21:58:53.842+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "Событие возврата сформировано и отправлено в \"Тет-о-твет\"",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "attempt" : 1,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
        "InterviewUUID" : "e0e374cb-9f54-4617-8797-ac41d3535996",
        "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 7,
    "time" : "2026-12-14T21:58:53.842+03:00",
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "Project_ID=P1, QA_Run_ID=91978fe2-4688-40e0-80f7-acf5c37894f2, InterviewUUID=e0e374cb-9f54-4617-8797-ac41d3535996, ivId=40186b73-ab06-4b2f-88d0-3dece58b1752, survey_status=completed, reward_eligible=true",
    "actual" : "Получено: Project_ID=P1, QA_Run_ID=91978fe2-4688-40e0-80f7-acf5c37894f2, InterviewUUID=e0e374cb-9f54-4617-8797-ac41d3535996, ivId=40186b73-ab06-4b2f-88d0-3dece58b1752, survey_status=completed, reward_eligible=true",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "attempt" : 1,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
        "InterviewUUID" : "e0e374cb-9f54-4617-8797-ac41d3535996",
        "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 8,
    "time" : "2026-12-14T21:58:53.842+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "RESULT_ACCEPTED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "\"Тет-о-твет\" принимает сообщение к обработке",
    "actual" : "Сообщение принято к обработке",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : null
  }, {
    "seq" : 9,
    "time" : "2026-12-14T21:58:53.842+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "STATUS_ASSIGNED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "status=rewarded",
    "actual" : "status=rewarded",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "status" : "rewarded"
    }
  }, {
    "seq" : 10,
    "time" : "2026-12-14T21:58:53.842+03:00",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "REWARD_DETERMINED",
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "amount=100, вознаграждение начисляется",
    "actual" : "amount=100, вознаграждение начислено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "amount" : 100,
      "accrued" : true
    }
  }, {
    "seq" : 11,
    "time" : "2026-12-14T21:58:53.842+03:00",
    "stage" : "RESULT",
    "stageName" : "Итог проверки",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "interviewUuid" : "e0e374cb-9f54-4617-8797-ac41d3535996",
    "ivId" : "40186b73-ab06-4b2f-88d0-3dece58b1752",
    "expected" : "Все обязательные события и значения соответствуют ожидаемым",
    "actual" : "Успешно: расхождений не найдено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : null
  } ]
}
```

## Сценарий 2. Завершение без вознаграждения

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S2", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/9e3dedb3-c9be-4cc5-9d35-62cea999215b/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "9e3dedb3-c9be-4cc5-9d35-62cea999215b",
  "projectId" : "P1",
  "scenarioId" : "S2",
  "scenarioName" : "Завершение без вознаграждения",
  "profileId" : "PR1",
  "status" : "SUCCESS",
  "statusText" : "Успешно",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : false,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "no_reward",
    "amount" : 0
  },
  "actual" : {
    "interviewUuid" : "b06c67f1-2b97-4f48-8057-7e47456482b8",
    "ivId" : "8c5e1c1f-653a-4ed8-b716-facd92ea96b3",
    "surveyStatus" : "completed",
    "status" : "no_reward",
    "amount" : 0
  },
  "errorStage" : null,
  "errorStageName" : null,
  "errorCount" : 0,
  "errors" : [ ],
  "createdAt" : "2026-12-14T21:58:53.951+03:00",
  "finishedAt" : "2026-12-14T21:58:53.98+03:00"
}
```

## Сценарий 3. Нет события возврата

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S3", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/5ab25b82-d7ef-4119-b1f0-6d8a751ae883/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
  "projectId" : "P1",
  "scenarioId" : "S3",
  "scenarioName" : "Ошибка возврата",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NO_CALLBACK",
    "failureDescription" : "Survey Studio не формирует событие возврата",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "surveyStatus" : "completed",
    "status" : null,
    "amount" : null
  },
  "errorStage" : "RESULT_RETURN",
  "errorStageName" : "Возврат в \"Тет-о-твет\"",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "MISSING_EVENT",
    "codeDescription" : "Отсутствует обязательное событие",
    "message" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.028+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.006+03:00",
  "finishedAt" : "2026-12-14T21:58:54.031+03:00"
}
```

### Журнал запуска

```bash
curl http://localhost:8080/api/runs/5ab25b82-d7ef-4119-b1f0-6d8a751ae883/journal
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
  "projectId" : "P1",
  "scenarioId" : "S3",
  "scenarioName" : "Ошибка возврата",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "total" : 10,
  "entries" : [ {
    "seq" : 1,
    "time" : "2026-12-14T21:58:54.006+03:00",
    "stage" : "RUN_CREATED",
    "stageName" : "Создание запуска",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : null,
    "ivId" : null,
    "expected" : "Ожидается: survey_status=completed, status=rewarded, amount=100",
    "actual" : "Запуск создан: сценарий S3 \"Ошибка возврата\", профиль PR1, сбой: NO_CALLBACK",
    "result" : "INFO",
    "resultText" : "Информация",
    "error" : null,
    "data" : null
  }, {
    "seq" : 2,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "INTERVIEW_CREATED",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : null,
    "expected" : "\"Тет-о-твет\" создаёт InterviewUUID и передаёт данные в Survey Studio",
    "actual" : "InterviewUUID=b75ab36f-631c-40a9-9b26-6811bc59c81e, Project_ID=P1, QA_Run_ID=5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 3,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_STARTED",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "ivId=158f1c22-bee6-4235-a706-384e47c5406d, InterviewUUID=b75ab36f-631c-40a9-9b26-6811bc59c81e, Project_ID=P1, QA_Run_ID=5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 4,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "SURVEY_COMPLETE",
    "stageName" : "Завершение опроса",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "Survey Studio сообщает о завершении прохождения и передаёт результат",
    "actual" : "Прохождение ivId=158f1c22-bee6-4235-a706-384e47c5406d завершено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 5,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "SURVEY_STATUS",
    "stageName" : "Статус Survey Studio",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "survey_status=completed, reward_eligible=true",
    "actual" : "survey_status=completed, reward_eligible=true",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 6,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "Событие отсутствует",
    "result" : "MISSING",
    "resultText" : "Событие отсутствует",
    "error" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "data" : null
  }, {
    "seq" : 7,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "Project_ID=P1, QA_Run_ID=5ab25b82-d7ef-4119-b1f0-6d8a751ae883, InterviewUUID=b75ab36f-631c-40a9-9b26-6811bc59c81e, ivId=158f1c22-bee6-4235-a706-384e47c5406d, survey_status=completed, reward_eligible=true",
    "actual" : "Параметры не проверялись: нет события возврата",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 8,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "status=rewarded",
    "actual" : "Обработка не начиналась: событие возврата не поступало",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 9,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "REWARD_DETERMINED",
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "amount=100, вознаграждение начисляется",
    "actual" : "Этап не выполнялся: цепочка прервана на этапе Возврат в \"Тет-о-твет\"",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 10,
    "time" : "2026-12-14T21:58:54.028+03:00",
    "stage" : "RESULT",
    "stageName" : "Итог проверки",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "expected" : "Все обязательные события и значения соответствуют ожидаемым",
    "actual" : "Ошибка: найдено расхождений - 1. Первое расхождение на этапе: Возврат в \"Тет-о-твет\". Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "result" : "MISMATCH",
    "resultText" : "Расхождение",
    "error" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "data" : null
  } ]
}
```

## Сценарий 4. В сообщении возврата нет ivId

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S4", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/e61e132d-32ee-4b96-91f9-4b43ea84f725/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
  "projectId" : "P1",
  "scenarioId" : "S4",
  "scenarioName" : "Ошибка передачи параметров",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "MISSING_PARAM",
    "failureDescription" : "Survey Studio не передаёт обязательный параметр",
    "failureValue" : "ivId"
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "surveyStatus" : "completed",
    "status" : null,
    "amount" : null
  },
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
    "expected" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "actual" : "отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.109+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.086+03:00",
  "finishedAt" : "2026-12-14T21:58:54.109+03:00"
}
```

### Журнал запуска

```bash
curl http://localhost:8080/api/runs/e61e132d-32ee-4b96-91f9-4b43ea84f725/journal
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
  "projectId" : "P1",
  "scenarioId" : "S4",
  "scenarioName" : "Ошибка передачи параметров",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "total" : 10,
  "entries" : [ {
    "seq" : 1,
    "time" : "2026-12-14T21:58:54.086+03:00",
    "stage" : "RUN_CREATED",
    "stageName" : "Создание запуска",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : null,
    "ivId" : null,
    "expected" : "Ожидается: survey_status=completed, status=rewarded, amount=100",
    "actual" : "Запуск создан: сценарий S4 \"Ошибка передачи параметров\", профиль PR1, сбой: MISSING_PARAM (ivId)",
    "result" : "INFO",
    "resultText" : "Информация",
    "error" : null,
    "data" : null
  }, {
    "seq" : 2,
    "time" : "2026-12-14T21:58:54.108+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "INTERVIEW_CREATED",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : null,
    "expected" : "\"Тет-о-твет\" создаёт InterviewUUID и передаёт данные в Survey Studio",
    "actual" : "InterviewUUID=6e48faac-c576-4c17-a3ec-db3505701b69, Project_ID=P1, QA_Run_ID=e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 3,
    "time" : "2026-12-14T21:58:54.108+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_STARTED",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "ivId=a2fe457a-85ef-4608-bc70-a0298a78db26, InterviewUUID=6e48faac-c576-4c17-a3ec-db3505701b69, Project_ID=P1, QA_Run_ID=e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 4,
    "time" : "2026-12-14T21:58:54.108+03:00",
    "stage" : "SURVEY_COMPLETE",
    "stageName" : "Завершение опроса",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "Survey Studio сообщает о завершении прохождения и передаёт результат",
    "actual" : "Прохождение ivId=a2fe457a-85ef-4608-bc70-a0298a78db26 завершено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 5,
    "time" : "2026-12-14T21:58:54.108+03:00",
    "stage" : "SURVEY_STATUS",
    "stageName" : "Статус Survey Studio",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "survey_status=completed, reward_eligible=true",
    "actual" : "survey_status=completed, reward_eligible=true",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 6,
    "time" : "2026-12-14T21:58:54.108+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "Событие возврата сформировано и отправлено в \"Тет-о-твет\"",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "attempt" : 1,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
        "InterviewUUID" : "6e48faac-c576-4c17-a3ec-db3505701b69",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 7,
    "time" : "2026-12-14T21:58:54.108+03:00",
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "Project_ID=P1, QA_Run_ID=e61e132d-32ee-4b96-91f9-4b43ea84f725, InterviewUUID=6e48faac-c576-4c17-a3ec-db3505701b69, ivId=a2fe457a-85ef-4608-bc70-a0298a78db26, survey_status=completed, reward_eligible=true",
    "actual" : "Получено: Project_ID=P1, QA_Run_ID=e61e132d-32ee-4b96-91f9-4b43ea84f725, InterviewUUID=6e48faac-c576-4c17-a3ec-db3505701b69, survey_status=completed, reward_eligible=true",
    "result" : "MISMATCH",
    "resultText" : "Расхождение",
    "error" : "Отсутствует обязательный параметр ivId",
    "data" : {
      "attempt" : 1,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
        "InterviewUUID" : "6e48faac-c576-4c17-a3ec-db3505701b69",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 8,
    "time" : "2026-12-14T21:58:54.109+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "RESULT_REJECTED",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "status=rewarded",
    "actual" : "Сообщение отклонено \"Тет-о-твет\" (отсутствует обязательный параметр ivId). Статус и вознаграждение не определялись",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : {
      "reason" : "отсутствует обязательный параметр ivId"
    }
  }, {
    "seq" : 9,
    "time" : "2026-12-14T21:58:54.109+03:00",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "REWARD_DETERMINED",
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "amount=100, вознаграждение начисляется",
    "actual" : "Этап не выполнялся: цепочка прервана на этапе Передача параметров",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 10,
    "time" : "2026-12-14T21:58:54.109+03:00",
    "stage" : "RESULT",
    "stageName" : "Итог проверки",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "interviewUuid" : "6e48faac-c576-4c17-a3ec-db3505701b69",
    "ivId" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "expected" : "Все обязательные события и значения соответствуют ожидаемым",
    "actual" : "Ошибка: найдено расхождений - 1. Первое расхождение на этапе: Передача параметров. Отсутствует обязательный параметр ivId",
    "result" : "MISMATCH",
    "resultText" : "Расхождение",
    "error" : "Отсутствует обязательный параметр ivId",
    "data" : null
  } ]
}
```

## Сценарий 5, вариант 1. Неверный статус (no_reward и 100 вместо rewarded и 100)

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S5A", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/0e1c24fa-75ee-4822-908c-2aef0e398567/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "0e1c24fa-75ee-4822-908c-2aef0e398567",
  "projectId" : "P1",
  "scenarioId" : "S5A",
  "scenarioName" : "Несоответствие статуса",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "WRONG_STATUS",
    "failureDescription" : "\"Тет-о-твет\" присваивает другой статус",
    "failureValue" : "no_reward"
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "c3a789b0-a9ab-4e80-9394-4b883a8ec9f5",
    "ivId" : "fdb356e9-aadd-4c47-8fc5-1916308fffa4",
    "surveyStatus" : "completed",
    "status" : "no_reward",
    "amount" : 100
  },
  "errorStage" : "PROCESSING",
  "errorStageName" : "Обработка в \"Тет-о-твет\"",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "code" : "STATUS_MISMATCH",
    "codeDescription" : "Неверный итоговый статус",
    "message" : "Неверный статус: ожидался rewarded, получен no_reward",
    "expected" : "rewarded",
    "actual" : "no_reward",
    "detectedAt" : "2026-12-14T21:58:54.179+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.157+03:00",
  "finishedAt" : "2026-12-14T21:58:54.18+03:00"
}
```

## Сценарий 5, вариант 2. Неверная сумма (rewarded и 50 вместо rewarded и 100)

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S5B", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/6e17faa3-8844-47e3-975d-a1e6bdebda11/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "6e17faa3-8844-47e3-975d-a1e6bdebda11",
  "projectId" : "P1",
  "scenarioId" : "S5B",
  "scenarioName" : "Несоответствие суммы",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "WRONG_AMOUNT",
    "failureDescription" : "\"Тет-о-твет\" определяет другую сумму",
    "failureValue" : "50"
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "bb49e736-9b26-4d12-b9a3-f9528c18603f",
    "ivId" : "80c80e0c-1fd9-4518-80a1-5d3ed77db4c2",
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 50
  },
  "errorStage" : "REWARD",
  "errorStageName" : "Вознаграждение",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "code" : "AMOUNT_MISMATCH",
    "codeDescription" : "Неверная сумма вознаграждения",
    "message" : "Неверная сумма вознаграждения: ожидалось 100, получено 50",
    "expected" : "100",
    "actual" : "50",
    "detectedAt" : "2026-12-14T21:58:54.224+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.204+03:00",
  "finishedAt" : "2026-12-14T21:58:54.225+03:00"
}
```

## Изменённая ожидаемая сумма

Эмуляторы не меняем: по учебным правилам "Тет-о-твет" начислит 100. В запуске ожидаем 200 - QA-сервис должен сам найти расхождение.

### Создать запуск

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S1", "profileId": "PR1", "expectedAmount": 200}'
```

Ответ: `HTTP/1.1 201 Created`

```json
{
  "qaRunId" : "37bb5976-2fe1-4caa-b1c5-2fb9bf13490c",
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
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 200
  },
  "actual" : {
    "interviewUuid" : null,
    "ivId" : null,
    "surveyStatus" : null,
    "status" : null,
    "amount" : null
  },
  "errorStage" : null,
  "errorStageName" : null,
  "errorCount" : 0,
  "errors" : [ ],
  "createdAt" : "2026-12-14T21:58:54.247+03:00",
  "finishedAt" : null
}
```

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/37bb5976-2fe1-4caa-b1c5-2fb9bf13490c/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "37bb5976-2fe1-4caa-b1c5-2fb9bf13490c",
  "projectId" : "P1",
  "scenarioId" : "S1",
  "scenarioName" : "Успешное прохождение с вознаграждением",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 200
  },
  "actual" : {
    "interviewUuid" : "958f5987-22f2-4433-9cfc-927587dbfd71",
    "ivId" : "df28d89c-979a-4768-82ae-a18a42e18d0c",
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "errorStage" : "REWARD",
  "errorStageName" : "Вознаграждение",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "code" : "AMOUNT_MISMATCH",
    "codeDescription" : "Неверная сумма вознаграждения",
    "message" : "Неверная сумма вознаграждения: ожидалось 200, получено 100",
    "expected" : "200",
    "actual" : "100",
    "detectedAt" : "2026-12-14T21:58:54.266+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.247+03:00",
  "finishedAt" : "2026-12-14T21:58:54.266+03:00"
}
```

## Повторные действия

### Повторный execute завершённого запуска отклоняется

```bash
curl -X POST http://localhost:8080/api/runs/91978fe2-4688-40e0-80f7-acf5c37894f2/execute
```

Ответ: `HTTP/1.1 409 Conflict`

```json
{
  "code" : "RUN_ALREADY_EXECUTED",
  "message" : "Запуск 91978fe2-4688-40e0-80f7-acf5c37894f2 уже выполнен (статус SUCCESS), повторно выполнить его нельзя. Для новой проверки используйте POST /api/runs/91978fe2-4688-40e0-80f7-acf5c37894f2/repeat"
}
```

### Повторить проверку сценария 3

Создаётся новый запуск с новым QA_Run_ID и настройками исходного, исходный запуск не меняется.

```bash
curl -X POST http://localhost:8080/api/runs/5ab25b82-d7ef-4119-b1f0-6d8a751ae883/repeat
```

Ответ: `HTTP/1.1 201 Created`

```json
{
  "qaRunId" : "171ca41a-1bff-493f-bf55-35d0a559b4f4",
  "projectId" : "P1",
  "scenarioId" : "S3",
  "scenarioName" : "Ошибка возврата",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NO_CALLBACK",
    "failureDescription" : "Survey Studio не формирует событие возврата",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "fbf3989d-4db9-4caa-96e8-b3ef313d8c36",
    "ivId" : "5d9b3d4d-7319-4d3e-a953-9db6bc9726c6",
    "surveyStatus" : "completed",
    "status" : null,
    "amount" : null
  },
  "errorStage" : "RESULT_RETURN",
  "errorStageName" : "Возврат в \"Тет-о-твет\"",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "MISSING_EVENT",
    "codeDescription" : "Отсутствует обязательное событие",
    "message" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.313+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.309+03:00",
  "finishedAt" : "2026-12-14T21:58:54.313+03:00"
}
```

### Исходный запуск после повтора

```bash
curl http://localhost:8080/api/runs/5ab25b82-d7ef-4119-b1f0-6d8a751ae883
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
  "projectId" : "P1",
  "scenarioId" : "S3",
  "scenarioName" : "Ошибка возврата",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NO_CALLBACK",
    "failureDescription" : "Survey Studio не формирует событие возврата",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "b75ab36f-631c-40a9-9b26-6811bc59c81e",
    "ivId" : "158f1c22-bee6-4235-a706-384e47c5406d",
    "surveyStatus" : "completed",
    "status" : null,
    "amount" : null
  },
  "errorStage" : "RESULT_RETURN",
  "errorStageName" : "Возврат в \"Тет-о-твет\"",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "MISSING_EVENT",
    "codeDescription" : "Отсутствует обязательное событие",
    "message" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.028+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.006+03:00",
  "finishedAt" : "2026-12-14T21:58:54.031+03:00"
}
```

## Дополнительное задание: нет ответа Survey Studio (S6)

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S6", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/38fa7997-12a9-41b6-b0b2-c96257253a51/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
  "projectId" : "P1",
  "scenarioId" : "S6",
  "scenarioName" : "Нет ответа Survey Studio (доп. задание)",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "NO_RESPONSE",
    "failureDescription" : "Survey Studio не отвечает на запрос начала прохождения",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "surveyStatus" : null,
    "status" : null,
    "amount" : null
  },
  "errorStage" : "SURVEY_START",
  "errorStageName" : "Начало прохождения",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "code" : "NO_RESPONSE",
    "codeDescription" : "Нет ответа эмулятора",
    "message" : "Нет ответа от эмулятора Survey Studio: событие начала прохождения не получено (нет ответа за 2000 мс)",
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:56.387+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:54.361+03:00",
  "finishedAt" : "2026-12-14T21:58:56.388+03:00"
}
```

### Журнал запуска

```bash
curl http://localhost:8080/api/runs/38fa7997-12a9-41b6-b0b2-c96257253a51/journal
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
  "projectId" : "P1",
  "scenarioId" : "S6",
  "scenarioName" : "Нет ответа Survey Studio (доп. задание)",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "total" : 11,
  "entries" : [ {
    "seq" : 1,
    "time" : "2026-12-14T21:58:54.361+03:00",
    "stage" : "RUN_CREATED",
    "stageName" : "Создание запуска",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : null,
    "ivId" : null,
    "expected" : "Ожидается: survey_status=completed, status=rewarded, amount=100",
    "actual" : "Запуск создан: сценарий S6 \"Нет ответа Survey Studio (доп. задание)\", профиль PR1, сбой: NO_RESPONSE",
    "result" : "INFO",
    "resultText" : "Информация",
    "error" : null,
    "data" : null
  }, {
    "seq" : 2,
    "time" : "2026-12-14T21:58:54.381+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "INTERVIEW_CREATED",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "\"Тет-о-твет\" создаёт InterviewUUID и передаёт данные в Survey Studio",
    "actual" : "InterviewUUID=0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc, Project_ID=P1, QA_Run_ID=38fa7997-12a9-41b6-b0b2-c96257253a51",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 3,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "SURVEY_NO_RESPONSE",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "Survey Studio отвечает на запрос начала прохождения",
    "actual" : "\"Тет-о-твет\" не получил ответ от Survey Studio: нет ответа за 2000 мс",
    "result" : "INFO",
    "resultText" : "Информация",
    "error" : null,
    "data" : {
      "reason" : "нет ответа за 2000 мс",
      "timeoutMs" : 2000
    }
  }, {
    "seq" : 4,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_STARTED",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "Событие отсутствует",
    "result" : "MISSING",
    "resultText" : "Событие отсутствует",
    "error" : "Нет ответа от эмулятора Survey Studio: событие начала прохождения не получено (нет ответа за 2000 мс)",
    "data" : null
  }, {
    "seq" : 5,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "SURVEY_COMPLETE",
    "stageName" : "Завершение опроса",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "Survey Studio сообщает о завершении прохождения и передаёт результат",
    "actual" : "Этап не выполнялся: цепочка прервана на этапе Начало прохождения",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 6,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "SURVEY_STATUS",
    "stageName" : "Статус Survey Studio",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "survey_status=completed, reward_eligible=true",
    "actual" : "Не проверялся: нет результата прохождения",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 7,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "Этап не выполнялся: цепочка прервана на этапе Начало прохождения",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 8,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "Project_ID=P1, QA_Run_ID=38fa7997-12a9-41b6-b0b2-c96257253a51, InterviewUUID=0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc, ivId=-, survey_status=completed, reward_eligible=true",
    "actual" : "Параметры не проверялись: нет события возврата",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 9,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "status=rewarded",
    "actual" : "Обработка не начиналась: событие возврата не поступало",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 10,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "REWARD_DETERMINED",
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "amount=100, вознаграждение начисляется",
    "actual" : "Этап не выполнялся: цепочка прервана на этапе Начало прохождения",
    "result" : "SKIPPED",
    "resultText" : "Этап не выполнялся",
    "error" : null,
    "data" : null
  }, {
    "seq" : 11,
    "time" : "2026-12-14T21:58:56.387+03:00",
    "stage" : "RESULT",
    "stageName" : "Итог проверки",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "interviewUuid" : "0e4e7dac-2457-4df6-ad03-24b9ab0fa8cc",
    "ivId" : null,
    "expected" : "Все обязательные события и значения соответствуют ожидаемым",
    "actual" : "Ошибка: найдено расхождений - 1. Первое расхождение на этапе: Начало прохождения. Нет ответа от эмулятора Survey Studio: событие начала прохождения не получено (нет ответа за 2000 мс)",
    "result" : "MISMATCH",
    "resultText" : "Расхождение",
    "error" : "Нет ответа от эмулятора Survey Studio: событие начала прохождения не получено (нет ответа за 2000 мс)",
    "data" : null
  } ]
}
```

## Дополнительное задание: повторная передача события возврата (S7)

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S7", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`, в ответе `qaRunId`, статус `PENDING` (формат как в примере создания S1).

### Выполнить запуск

```bash
curl -X POST http://localhost:8080/api/runs/499b7322-2de9-453d-99bb-c8412ed9e106/execute
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
  "projectId" : "P1",
  "scenarioId" : "S7",
  "scenarioName" : "Повторная передача возврата (доп. задание)",
  "profileId" : "PR1",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : true,
    "failureType" : "DUPLICATE_CALLBACK",
    "failureDescription" : "Survey Studio передаёт событие возврата повторно",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "actual" : {
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "surveyStatus" : "completed",
    "status" : "rewarded",
    "amount" : 100
  },
  "errorStage" : "RESULT_RETURN",
  "errorStageName" : "Возврат в \"Тет-о-твет\"",
  "errorCount" : 1,
  "errors" : [ {
    "seq" : 1,
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "DUPLICATE_EVENT",
    "codeDescription" : "Повторное событие",
    "message" : "Событие возврата передано повторно в рамках одного запуска (попытка 2)",
    "expected" : "1 событие возврата",
    "actual" : "повторное событие",
    "detectedAt" : "2026-12-14T21:58:56.457+03:00"
  } ],
  "createdAt" : "2026-12-14T21:58:56.434+03:00",
  "finishedAt" : "2026-12-14T21:58:56.458+03:00"
}
```

### Журнал запуска

```bash
curl http://localhost:8080/api/runs/499b7322-2de9-453d-99bb-c8412ed9e106/journal
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
  "projectId" : "P1",
  "scenarioId" : "S7",
  "scenarioName" : "Повторная передача возврата (доп. задание)",
  "status" : "ERROR",
  "statusText" : "Ошибка",
  "total" : 13,
  "entries" : [ {
    "seq" : 1,
    "time" : "2026-12-14T21:58:56.434+03:00",
    "stage" : "RUN_CREATED",
    "stageName" : "Создание запуска",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : null,
    "ivId" : null,
    "expected" : "Ожидается: survey_status=completed, status=rewarded, amount=100",
    "actual" : "Запуск создан: сценарий S7 \"Повторная передача возврата (доп. задание)\", профиль PR1, сбой: DUPLICATE_CALLBACK",
    "result" : "INFO",
    "resultText" : "Информация",
    "error" : null,
    "data" : null
  }, {
    "seq" : 2,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "INTERVIEW_CREATED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : null,
    "expected" : "\"Тет-о-твет\" создаёт InterviewUUID и передаёт данные в Survey Studio",
    "actual" : "InterviewUUID=da292e29-fc01-4fe5-8111-100787083471, Project_ID=P1, QA_Run_ID=499b7322-2de9-453d-99bb-c8412ed9e106",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 3,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_STARTED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "ivId=54dac0aa-22c4-4019-aef4-150c26aad4f2, InterviewUUID=da292e29-fc01-4fe5-8111-100787083471, Project_ID=P1, QA_Run_ID=499b7322-2de9-453d-99bb-c8412ed9e106",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "profileId" : "PR1"
    }
  }, {
    "seq" : 4,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "SURVEY_COMPLETE",
    "stageName" : "Завершение опроса",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Survey Studio сообщает о завершении прохождения и передаёт результат",
    "actual" : "Прохождение ivId=54dac0aa-22c4-4019-aef4-150c26aad4f2 завершено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 5,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "SURVEY_STATUS",
    "stageName" : "Статус Survey Studio",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "SURVEY_COMPLETED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "survey_status=completed, reward_eligible=true",
    "actual" : "survey_status=completed, reward_eligible=true",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "survey_status" : "completed",
      "reward_eligible" : true
    }
  }, {
    "seq" : 6,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "Событие возврата сформировано и отправлено в \"Тет-о-твет\"",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "attempt" : 1,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "499b7322-2de9-453d-99bb-c8412ed9e106",
        "InterviewUUID" : "da292e29-fc01-4fe5-8111-100787083471",
        "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 7,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Project_ID=P1, QA_Run_ID=499b7322-2de9-453d-99bb-c8412ed9e106, InterviewUUID=da292e29-fc01-4fe5-8111-100787083471, ivId=54dac0aa-22c4-4019-aef4-150c26aad4f2, survey_status=completed, reward_eligible=true",
    "actual" : "Получено: Project_ID=P1, QA_Run_ID=499b7322-2de9-453d-99bb-c8412ed9e106, InterviewUUID=da292e29-fc01-4fe5-8111-100787083471, ivId=54dac0aa-22c4-4019-aef4-150c26aad4f2, survey_status=completed, reward_eligible=true",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "attempt" : 1,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "499b7322-2de9-453d-99bb-c8412ed9e106",
        "InterviewUUID" : "da292e29-fc01-4fe5-8111-100787083471",
        "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 8,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "RESULT_ACCEPTED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "\"Тет-о-твет\" принимает сообщение к обработке",
    "actual" : "Сообщение принято к обработке",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : null
  }, {
    "seq" : 9,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "STATUS_ASSIGNED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "status=rewarded",
    "actual" : "status=rewarded",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "status" : "rewarded"
    }
  }, {
    "seq" : 10,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "REWARD_DETERMINED",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "amount=100, вознаграждение начисляется",
    "actual" : "amount=100, вознаграждение начислено",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "amount" : 100,
      "accrued" : true
    }
  }, {
    "seq" : 11,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "source" : "SURVEY_STUDIO",
    "sourceName" : "Эмулятор Survey Studio",
    "eventType" : "RESULT_SENT",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Событие возврата передаётся один раз",
    "actual" : "Событие возврата передано повторно в рамках одного запуска (попытка 2)",
    "result" : "MISMATCH",
    "resultText" : "Расхождение",
    "error" : "Событие возврата передано повторно в рамках одного запуска (попытка 2)",
    "data" : {
      "attempt" : 2,
      "message" : {
        "Project_ID" : "P1",
        "QA_Run_ID" : "499b7322-2de9-453d-99bb-c8412ed9e106",
        "InterviewUUID" : "da292e29-fc01-4fe5-8111-100787083471",
        "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
        "survey_status" : "completed",
        "reward_eligible" : true
      }
    }
  }, {
    "seq" : 12,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "source" : "TET_O_TVET",
    "sourceName" : "Эмулятор \"Тет-о-твет\"",
    "eventType" : "RESULT_DUPLICATE",
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Повторное сообщение не обрабатывается и не даёт второго начисления",
    "actual" : "\"Тет-о-твет\" получил повторный результат: прохождение уже обработано, повторное сообщение проигнорировано",
    "result" : "OK",
    "resultText" : "Совпадает",
    "error" : null,
    "data" : {
      "reason" : "прохождение уже обработано, повторное сообщение проигнорировано"
    }
  }, {
    "seq" : 13,
    "time" : "2026-12-14T21:58:56.457+03:00",
    "stage" : "RESULT",
    "stageName" : "Итог проверки",
    "source" : "QA_SERVICE",
    "sourceName" : "QA-сервис",
    "eventType" : null,
    "projectId" : "P1",
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "interviewUuid" : "da292e29-fc01-4fe5-8111-100787083471",
    "ivId" : "54dac0aa-22c4-4019-aef4-150c26aad4f2",
    "expected" : "Все обязательные события и значения соответствуют ожидаемым",
    "actual" : "Ошибка: найдено расхождений - 1. Первое расхождение на этапе: Возврат в \"Тет-о-твет\". Событие возврата передано повторно в рамках одного запуска (попытка 2)",
    "result" : "MISMATCH",
    "resultText" : "Расхождение",
    "error" : "Событие возврата передано повторно в рамках одного запуска (попытка 2)",
    "data" : null
  } ]
}
```

## Незавершённый запуск

Создан, но не выполнен - в сводке он попадает в "Ожидает проверки".

### Создать запуск

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S2", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 201 Created`

```json
{
  "qaRunId" : "0587557e-a41e-476d-8b6e-45c0171d796d",
  "projectId" : "P1",
  "scenarioId" : "S2",
  "scenarioName" : "Завершение без вознаграждения",
  "profileId" : "PR1",
  "status" : "PENDING",
  "statusText" : "Ожидает проверки",
  "repeatedFrom" : null,
  "settings" : {
    "surveyStatus" : "completed",
    "rewardEligible" : false,
    "failureType" : "NONE",
    "failureDescription" : "Без сбоя",
    "failureValue" : null
  },
  "expected" : {
    "surveyStatus" : "completed",
    "status" : "no_reward",
    "amount" : 0
  },
  "actual" : {
    "interviewUuid" : null,
    "ivId" : null,
    "surveyStatus" : null,
    "status" : null,
    "amount" : null
  },
  "errorStage" : null,
  "errorStageName" : null,
  "errorCount" : 0,
  "errors" : [ ],
  "createdAt" : "2026-12-14T21:58:56.568+03:00",
  "finishedAt" : null
}
```

## История запусков и сводка

### История запусков проекта P1

```bash
curl http://localhost:8080/api/projects/P1/runs
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "projectId" : "P1",
  "total" : 11,
  "runs" : [ {
    "qaRunId" : "0587557e-a41e-476d-8b6e-45c0171d796d",
    "scenarioId" : "S2",
    "scenarioName" : "Завершение без вознаграждения",
    "profileId" : "PR1",
    "status" : "PENDING",
    "statusText" : "Ожидает проверки",
    "repeatedFrom" : null,
    "expectedStatus" : "no_reward",
    "expectedAmount" : 0,
    "actualStatus" : null,
    "actualAmount" : null,
    "errorStage" : null,
    "errorStageName" : null,
    "errorCount" : 0,
    "createdAt" : "2026-12-14T21:58:56.568+03:00",
    "finishedAt" : null
  }, {
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "scenarioId" : "S7",
    "scenarioName" : "Повторная передача возврата (доп. задание)",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : "rewarded",
    "actualAmount" : 100,
    "errorStage" : "RESULT_RETURN",
    "errorStageName" : "Возврат в \"Тет-о-твет\"",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:56.434+03:00",
    "finishedAt" : "2026-12-14T21:58:56.458+03:00"
  }, {
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "scenarioId" : "S6",
    "scenarioName" : "Нет ответа Survey Studio (доп. задание)",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : null,
    "actualAmount" : null,
    "errorStage" : "SURVEY_START",
    "errorStageName" : "Начало прохождения",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.361+03:00",
    "finishedAt" : "2026-12-14T21:58:56.388+03:00"
  }, {
    "qaRunId" : "171ca41a-1bff-493f-bf55-35d0a559b4f4",
    "scenarioId" : "S3",
    "scenarioName" : "Ошибка возврата",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : null,
    "actualAmount" : null,
    "errorStage" : "RESULT_RETURN",
    "errorStageName" : "Возврат в \"Тет-о-твет\"",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.309+03:00",
    "finishedAt" : "2026-12-14T21:58:54.313+03:00"
  }, {
    "qaRunId" : "37bb5976-2fe1-4caa-b1c5-2fb9bf13490c",
    "scenarioId" : "S1",
    "scenarioName" : "Успешное прохождение с вознаграждением",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 200,
    "actualStatus" : "rewarded",
    "actualAmount" : 100,
    "errorStage" : "REWARD",
    "errorStageName" : "Вознаграждение",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.247+03:00",
    "finishedAt" : "2026-12-14T21:58:54.266+03:00"
  }, {
    "qaRunId" : "6e17faa3-8844-47e3-975d-a1e6bdebda11",
    "scenarioId" : "S5B",
    "scenarioName" : "Несоответствие суммы",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : "rewarded",
    "actualAmount" : 50,
    "errorStage" : "REWARD",
    "errorStageName" : "Вознаграждение",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.204+03:00",
    "finishedAt" : "2026-12-14T21:58:54.225+03:00"
  }, {
    "qaRunId" : "0e1c24fa-75ee-4822-908c-2aef0e398567",
    "scenarioId" : "S5A",
    "scenarioName" : "Несоответствие статуса",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : "no_reward",
    "actualAmount" : 100,
    "errorStage" : "PROCESSING",
    "errorStageName" : "Обработка в \"Тет-о-твет\"",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.157+03:00",
    "finishedAt" : "2026-12-14T21:58:54.18+03:00"
  }, {
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "scenarioId" : "S4",
    "scenarioName" : "Ошибка передачи параметров",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : null,
    "actualAmount" : null,
    "errorStage" : "PARAMETERS",
    "errorStageName" : "Передача параметров",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.086+03:00",
    "finishedAt" : "2026-12-14T21:58:54.109+03:00"
  }, {
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "scenarioId" : "S3",
    "scenarioName" : "Ошибка возврата",
    "profileId" : "PR1",
    "status" : "ERROR",
    "statusText" : "Ошибка",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : null,
    "actualAmount" : null,
    "errorStage" : "RESULT_RETURN",
    "errorStageName" : "Возврат в \"Тет-о-твет\"",
    "errorCount" : 1,
    "createdAt" : "2026-12-14T21:58:54.006+03:00",
    "finishedAt" : "2026-12-14T21:58:54.031+03:00"
  }, {
    "qaRunId" : "9e3dedb3-c9be-4cc5-9d35-62cea999215b",
    "scenarioId" : "S2",
    "scenarioName" : "Завершение без вознаграждения",
    "profileId" : "PR1",
    "status" : "SUCCESS",
    "statusText" : "Успешно",
    "repeatedFrom" : null,
    "expectedStatus" : "no_reward",
    "expectedAmount" : 0,
    "actualStatus" : "no_reward",
    "actualAmount" : 0,
    "errorStage" : null,
    "errorStageName" : null,
    "errorCount" : 0,
    "createdAt" : "2026-12-14T21:58:53.951+03:00",
    "finishedAt" : "2026-12-14T21:58:53.98+03:00"
  }, {
    "qaRunId" : "91978fe2-4688-40e0-80f7-acf5c37894f2",
    "scenarioId" : "S1",
    "scenarioName" : "Успешное прохождение с вознаграждением",
    "profileId" : "PR1",
    "status" : "SUCCESS",
    "statusText" : "Успешно",
    "repeatedFrom" : null,
    "expectedStatus" : "rewarded",
    "expectedAmount" : 100,
    "actualStatus" : "rewarded",
    "actualAmount" : 100,
    "errorStage" : null,
    "errorStageName" : null,
    "errorCount" : 0,
    "createdAt" : "2026-12-14T21:58:53.783+03:00",
    "finishedAt" : "2026-12-14T21:58:53.865+03:00"
  } ]
}
```

### Сводка по проекту P1

```bash
curl http://localhost:8080/api/projects/P1/summary
```

Ответ: `HTTP/1.1 200 OK`

```json
{
  "projectId" : "P1",
  "projectName" : "Тестовый проект P1",
  "total" : 11,
  "success" : 2,
  "error" : 8,
  "pending" : 1,
  "byScenario" : [ {
    "scenarioId" : "S1",
    "scenarioName" : "Успешное прохождение с вознаграждением",
    "total" : 2,
    "success" : 1,
    "error" : 1,
    "pending" : 0
  }, {
    "scenarioId" : "S2",
    "scenarioName" : "Завершение без вознаграждения",
    "total" : 2,
    "success" : 1,
    "error" : 0,
    "pending" : 1
  }, {
    "scenarioId" : "S3",
    "scenarioName" : "Ошибка возврата",
    "total" : 2,
    "success" : 0,
    "error" : 2,
    "pending" : 0
  }, {
    "scenarioId" : "S4",
    "scenarioName" : "Ошибка передачи параметров",
    "total" : 1,
    "success" : 0,
    "error" : 1,
    "pending" : 0
  }, {
    "scenarioId" : "S5A",
    "scenarioName" : "Несоответствие статуса",
    "total" : 1,
    "success" : 0,
    "error" : 1,
    "pending" : 0
  }, {
    "scenarioId" : "S5B",
    "scenarioName" : "Несоответствие суммы",
    "total" : 1,
    "success" : 0,
    "error" : 1,
    "pending" : 0
  }, {
    "scenarioId" : "S6",
    "scenarioName" : "Нет ответа Survey Studio (доп. задание)",
    "total" : 1,
    "success" : 0,
    "error" : 1,
    "pending" : 0
  }, {
    "scenarioId" : "S7",
    "scenarioName" : "Повторная передача возврата (доп. задание)",
    "total" : 1,
    "success" : 0,
    "error" : 1,
    "pending" : 0
  } ],
  "errorCount" : 8,
  "errors" : [ {
    "qaRunId" : "5ab25b82-d7ef-4119-b1f0-6d8a751ae883",
    "scenarioId" : "S3",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "MISSING_EVENT",
    "message" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.028+03:00"
  }, {
    "qaRunId" : "e61e132d-32ee-4b96-91f9-4b43ea84f725",
    "scenarioId" : "S4",
    "stage" : "PARAMETERS",
    "stageName" : "Передача параметров",
    "code" : "MISSING_PARAMETER",
    "message" : "Отсутствует обязательный параметр ivId",
    "expected" : "a2fe457a-85ef-4608-bc70-a0298a78db26",
    "actual" : "отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.109+03:00"
  }, {
    "qaRunId" : "0e1c24fa-75ee-4822-908c-2aef0e398567",
    "scenarioId" : "S5A",
    "stage" : "PROCESSING",
    "stageName" : "Обработка в \"Тет-о-твет\"",
    "code" : "STATUS_MISMATCH",
    "message" : "Неверный статус: ожидался rewarded, получен no_reward",
    "expected" : "rewarded",
    "actual" : "no_reward",
    "detectedAt" : "2026-12-14T21:58:54.179+03:00"
  }, {
    "qaRunId" : "6e17faa3-8844-47e3-975d-a1e6bdebda11",
    "scenarioId" : "S5B",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "code" : "AMOUNT_MISMATCH",
    "message" : "Неверная сумма вознаграждения: ожидалось 100, получено 50",
    "expected" : "100",
    "actual" : "50",
    "detectedAt" : "2026-12-14T21:58:54.224+03:00"
  }, {
    "qaRunId" : "37bb5976-2fe1-4caa-b1c5-2fb9bf13490c",
    "scenarioId" : "S1",
    "stage" : "REWARD",
    "stageName" : "Вознаграждение",
    "code" : "AMOUNT_MISMATCH",
    "message" : "Неверная сумма вознаграждения: ожидалось 200, получено 100",
    "expected" : "200",
    "actual" : "100",
    "detectedAt" : "2026-12-14T21:58:54.266+03:00"
  }, {
    "qaRunId" : "171ca41a-1bff-493f-bf55-35d0a559b4f4",
    "scenarioId" : "S3",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "MISSING_EVENT",
    "message" : "Событие возврата в \"Тет-о-твет\" не сформировано после завершения опроса",
    "expected" : "Survey Studio формирует событие возврата результата в \"Тет-о-твет\"",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:54.313+03:00"
  }, {
    "qaRunId" : "38fa7997-12a9-41b6-b0b2-c96257253a51",
    "scenarioId" : "S6",
    "stage" : "SURVEY_START",
    "stageName" : "Начало прохождения",
    "code" : "NO_RESPONSE",
    "message" : "Нет ответа от эмулятора Survey Studio: событие начала прохождения не получено (нет ответа за 2000 мс)",
    "expected" : "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID",
    "actual" : "событие отсутствует",
    "detectedAt" : "2026-12-14T21:58:56.387+03:00"
  }, {
    "qaRunId" : "499b7322-2de9-453d-99bb-c8412ed9e106",
    "scenarioId" : "S7",
    "stage" : "RESULT_RETURN",
    "stageName" : "Возврат в \"Тет-о-твет\"",
    "code" : "DUPLICATE_EVENT",
    "message" : "Событие возврата передано повторно в рамках одного запуска (попытка 2)",
    "expected" : "1 событие возврата",
    "actual" : "повторное событие",
    "detectedAt" : "2026-12-14T21:58:56.457+03:00"
  } ]
}
```

## Ошибки API

### Некорректный JSON

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1",'
```

Ответ: `HTTP/1.1 400 Bad Request`

```json
{
  "code" : "BAD_JSON",
  "message" : "Некорректный JSON: Unexpected end-of-input within/between Object entries"
}
```

### Не заполнено обязательное поле

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"scenarioId": "S1", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 400 Bad Request`

```json
{
  "code" : "VALIDATION_ERROR",
  "message" : "Не заполнено обязательное поле projectId"
}
```

### Неверная ожидаемая сумма

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P1", "scenarioId": "S1", "profileId": "PR1", "expectedAmount": -10}'
```

Ответ: `HTTP/1.1 400 Bad Request`

```json
{
  "code" : "VALIDATION_ERROR",
  "message" : "expectedAmount должен быть от 0 до 1000000, получено: -10"
}
```

### Несуществующий проект

```bash
curl -X POST http://localhost:8080/api/runs \
  -H "Content-Type: application/json" \
  -d '{"projectId": "P9", "scenarioId": "S1", "profileId": "PR1"}'
```

Ответ: `HTTP/1.1 404 Not Found`

```json
{
  "code" : "PROJECT_NOT_FOUND",
  "message" : "Проект P9 не найден"
}
```

### Несуществующий запуск

```bash
curl http://localhost:8080/api/runs/00000000-0000-0000-0000-000000000000
```

Ответ: `HTTP/1.1 404 Not Found`

```json
{
  "code" : "RUN_NOT_FOUND",
  "message" : "Запуск с QA_Run_ID=00000000-0000-0000-0000-000000000000 не найден"
}
```

### Повтор незавершённого запуска

```bash
curl -X POST http://localhost:8080/api/runs/0587557e-a41e-476d-8b6e-45c0171d796d/repeat
```

Ответ: `HTTP/1.1 409 Conflict`

```json
{
  "code" : "RUN_NOT_FINISHED",
  "message" : "Запуск 0587557e-a41e-476d-8b6e-45c0171d796d ещё не выполнен, повторять нечего. Выполните его: POST /api/runs/0587557e-a41e-476d-8b6e-45c0171d796d/execute"
}
```

