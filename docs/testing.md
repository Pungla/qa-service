# Тестирование

## Как запустить

```
./gradlew test
```

На Windows - `gradlew.bat test`. База данных для тестов не нужна: каждый тест поднимает свою базу H2 в режиме совместимости с PostgreSQL и выполняет на ней те же `schema.sql` и `seed.sql`, что и приложение. HTTP-тесты поднимают приложение целиком на свободном порту.

HTML-отчёт после прогона: `build/reports/tests/test/index.html`.

## Результаты

Прогон от 14.12.2026, JDK 17.0.12, Gradle 9.9.4: **51 тест, 0 упавших, 0 пропущенных**, около 2,5 секунды (из них ~1 секунда - ожидание тайм-аута в сценарии S6).

| Класс | Тестов | Что проверяет |
|---|---|---|
| `ChainCheckerTest` | 12 | модуль сравнения без эмуляторов: события собираются вручную, поэтому можно проверить случаи, которых нет в обязательных сценариях |
| `EmulatorTest` | 9 | эмуляторы сами по себе: какие события они выдают при каждом типе сбоя |
| `MandatoryScenariosTest` | 10 | создание запуска и пять обязательных сценариев (S1, S2, S3, S4, S5A, S5B) на уровне `QaService` с настоящей схемой БД |
| `RunLifecycleTest` | 10 | повторный execute, повтор проверки, история, сводка, некорректные входные данные, параллельный execute |
| `AdditionalScenariosTest` | 3 | доп. задание: нет ответа Survey Studio (S6), повторная передача события возврата (S7) |
| `ApiHttpTest` | 6 | всё то же через HTTP: коды ответов, формат ошибок, заголовки, веб-интерфейс |
| `PersistenceRestartTest` | 1 | остановка и повторный старт приложения на той же (файловой) БД |

### Список тестов

`ChainCheckerTest`:
- `correctChainGivesSuccess` - корректная цепочка даёт `SUCCESS`, все записи журнала `OK`;
- `verdictDoesNotDependOnFailureSetting` - итог не зависит от настройки сбоя: при сбое в настройках, но корректных событиях будет `SUCCESS`, а без сбоя в настройках, но без события возврата - `ERROR`;
- `emptyStringParameterIsInvalid`, `nullParameterIsInvalid`, `rewardEligibleMustBeBoolean`, `foreignRunIdIsDetected` - пустая строка, null, строка `"true"` вместо логического значения, чужой QA_Run_ID в сообщении возврата;
- `acceptingInvalidMessageIsAnError` - «Тет-о-твет» принял сообщение без ivId: две ошибки, по параметру и по обработке;
- `rejectingValidMessageIsAnError` - «Тет-о-твет» отклонил корректное сообщение;
- `noEventsAtAll` - эмулятор ничего не вернул: одна ошибка на первом этапе, остальные 7 этапов «не выполнялся»;
- `duplicateRewardIsDetected` - повторное определение вознаграждения;
- `emulatorFailureIsRecorded` - вызов эмулятора упал с исключением;
- `wrongSurveyStatusIsDetected` - Survey Studio вернул не `completed`.

`EmulatorTest`: `fullChainWithReward`, `noRewardWhenNotEligible`, `noCallbackMeansNothingAfterCompletion`, `missingParamIsRemovedAndMessageRejected`, `wrongStatusKeepsAmount`, `wrongAmount`, `noResponseStopsChainAfterTimeout`, `duplicateCallbackIsProcessedOnce`, `unknownInterviewIsRejected`.

`MandatoryScenariosTest`: `createRunSavesSettingsAndExpectedValues`, `eachRunGetsOwnId`, `scenario1SuccessWithReward`, `scenario2SuccessWithoutReward`, `scenario3MissingReturnEvent`, `scenario4MissingIvIdParameter`, `scenario5aWrongStatus`, `scenario5bWrongAmount`, `changedExpectedAmountIsDetected`, `changedExpectedStatusIsDetected`.

`RunLifecycleTest`: `finishedRunCannotBeExecutedAgain`, `repeatCreatesNewRunAndKeepsHistory`, `repeatKeepsChangedExpectedValues`, `pendingRunCannotBeRepeated`, `summaryCountsRunsByStatus`, `historyContainsAllRunsOfProject`, `invalidInputIsRejected`, `scenarioMustBelongToProject`, `unknownRunIsNotFound`, `parallelExecuteRunsOnlyOnce`.

`AdditionalScenariosTest`: `scenario6NoResponseFromSurveyStudio`, `scenario6RepeatGivesSameError`, `scenario7DuplicateReturnEvent`.

`ApiHttpTest`: `fullCycle`, `missingParameterScenario`, `expectedValuesCanBeOverridden`, `badRequestsGiveClearErrors`, `referenceData`, `webInterfaceIsServed`.

`PersistenceRestartTest`: `dataSurvivesRestart`.

## Проверки из п. 6.2 ТЗ

| № | Проверка | Автотесты | Вручную на PostgreSQL |
|---|---|---|---|
| 1 | Создание запуска | `createRunSavesSettingsAndExpectedValues`, `eachRunGetsOwnId`, `fullCycle` | да |
| 2 | Успешный сценарий с вознаграждением | `scenario1SuccessWithReward` | да |
| 3 | Успешный сценарий без вознаграждения | `scenario2SuccessWithoutReward` | да |
| 4 | Не выполнен возврат результата | `scenario3MissingReturnEvent` | да |
| 5 | Отсутствует или некорректен обязательный параметр | `scenario4MissingIvIdParameter`, `missingParameterScenario` + 4 теста `ChainCheckerTest` на пустые, null, неверного типа и чужие значения | да |
| 6 | Неверный статус и неверная сумма | `scenario5aWrongStatus`, `scenario5bWrongAmount`, `changedExpectedAmountIsDetected`, `changedExpectedStatusIsDetected`, `expectedValuesCanBeOverridden` | да |
| 7 | Получение журнала | `scenario1SuccessWithReward` (порядок этапов и номера `seq`), `fullCycle` | да |
| 8 | Повторный запуск | `repeatCreatesNewRunAndKeepsHistory`, `finishedRunCannotBeExecutedAgain`, `parallelExecuteRunsOnlyOnce`, `pendingRunCannotBeRepeated` | да |
| 9 | Сводка по проекту | `summaryCountsRunsByStatus`, `historyContainsAllRunsOfProject` | да |
| 10 | Сохранность данных | `dataSurvivesRestart` | да, см. ниже |

## Ручная проверка на PostgreSQL

Автотесты идут на H2, поэтому отдельно проверили всё на настоящем PostgreSQL 18.3 (Windows), сервис запускали из собранного jar (`./gradlew fatJar`).

**Сценарии.** Скрипт `scripts/demo.ps1` выполнил все обязательные сценарии:

| Сценарий | Получили | Этап и ошибка |
|---|---|---|
| S1 | SUCCESS | - |
| S2 | SUCCESS | - |
| S3 | ERROR | Возврат в «Тет-о-твет»: MISSING_EVENT, событие возврата не сформировано |
| S4 | ERROR | Передача параметров: MISSING_PARAMETER, нет ivId |
| S5A | ERROR | Обработка в «Тет-о-твет»: STATUS_MISMATCH, ожидался rewarded, получен no_reward |
| S5B | ERROR | Вознаграждение: AMOUNT_MISMATCH, ожидалось 100, получено 50 |
| S1, ожидаемая сумма 200 | ERROR | Вознаграждение: AMOUNT_MISMATCH, ожидалось 200, получено 100 |
| S6 | ERROR | Начало прохождения: NO_RESPONSE, нет ответа за 2000 мс |
| S7 | ERROR | Возврат в «Тет-о-твет»: DUPLICATE_EVENT, вознаграждение при этом начислено один раз |

Повтор S3 создал новый запуск с тем же сбоем, журнал исходного запуска не изменился (10 записей до и после). Повторный execute завершённого запуска вернул `409 RUN_ALREADY_EXECUTED`. Все запросы и ответы этого прогона - в [examples.md](examples.md).

**Сохранность после перезапуска.** Сохранили ответы сводки, истории и журнала одного из запусков, остановили сервис (убедились, что он перестал отвечать), запустили заново на той же базе и запросили то же самое. Ответы совпали полностью, сценариев в базе осталось 8 (seed ничего не задублировал).

**Веб-интерфейс.** Через браузер создали и выполнили запуск S4, открыли журнал, нажали «Повторить проверку» - появился новый запуск с пометкой «Повтор запуска», сводка и история обновились, ошибок в консоли браузера нет.

## Что нашли и исправили по ходу тестирования

- **Кириллица в Windows PowerShell.** `Invoke-RestMethod` в Windows PowerShell 5.1 читал ответы как Latin-1, потому что в `Content-Type` не было `charset`. Теперь все JSON-ответы идут с `application/json;charset=utf-8`, это проверяется в `ApiHttpTest`.
- **Несуществующий маршрут.** Javalin отдавал свой формат ошибки (`HTTP_404`), сделали единый `NOT_FOUND` в нашем формате.
- **Параллельный execute.** Кроме блокировки строки (`SELECT ... FOR UPDATE`) добавили условие `WHERE status = 'PENDING'` при записи итога, чтобы второй одновременный execute гарантированно получал 409, а не записывал второй журнал.
- **Скрипты PowerShell с русским текстом** нужно сохранять в UTF-8 с BOM, иначе Windows PowerShell 5.1 читает их в другой кодировке. `scripts/demo.ps1` сохранён с BOM.

## Ограничения тестирования

- Автотесты используют H2 в режиме PostgreSQL, а не настоящий PostgreSQL, чтобы их можно было запустить без установки БД. Схема и seed выполняются одни и те же, но поведение блокировок у баз может немного отличаться, поэтому всё дополнительно проверено вручную на PostgreSQL 18.3.
- Нагрузочного тестирования не было: сервис учебный, запуски выполняются синхронно.
- Сценарий S6 в тестах использует тайм-аут 300 мс, в приложении - 2000 мс (настраивается `emulator.response-timeout-ms`).
