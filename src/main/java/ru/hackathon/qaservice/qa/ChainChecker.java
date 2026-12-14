package ru.hackathon.qaservice.qa;

import ru.hackathon.qaservice.emulator.EmulatorEvent;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.ResultFields;
import ru.hackathon.qaservice.emulator.Source;
import ru.hackathon.qaservice.qa.model.Actual;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.ErrorCode;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunError;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.Stage;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Сравнивает ожидаемый результат запуска с фактическими событиями эмуляторов и строит журнал.
 * <p>
 * Вердикт строится только по событиям и по ожидаемым значениям из настроек запуска.
 * Номер сценария и тип сбоя здесь не используются, готового признака «успешно» от эмуляторов нет.
 * <p>
 * Этапы проверяются по порядку цепочки. Если обязательного события нет, это ошибка, а все следующие
 * отсутствующие события помечаются как «этап не выполнялся» (следствие первой ошибки, а не новые ошибки).
 */
public class ChainChecker {

    private final Clock clock;

    public ChainChecker(Clock clock) {
        this.clock = clock;
    }

    /**
     * @param run             запуск с ожидаемыми значениями
     * @param events          события эмуляторов в порядке возникновения
     * @param emulatorFailure текст исключения, если вызов эмулятора упал (иначе null)
     */
    public CheckReport check(QaRun run, List<EmulatorEvent> events, String emulatorFailure) {
        OffsetDateTime checkTime = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        return new Check(run, events, checkTime).run(emulatorFailure);
    }

    /** Одна проверка - отдельный объект, чтобы не таскать состояние через параметры. */
    private static final class Check {

        private final QaRun run;
        private final List<EmulatorEvent> events;
        private final OffsetDateTime checkTime;
        private final Set<EmulatorEvent> used = Collections.newSetFromMap(new IdentityHashMap<>());
        private final List<JournalEntry> entries = new ArrayList<>();
        private final List<RunError> errors = new ArrayList<>();

        // что удалось узнать по ходу цепочки
        private String interviewUuid;
        private String ivId;
        private String actualSurveyStatus;
        private String actualStatus;
        private Integer actualAmount;
        private EmulatorEvent resultEvent;
        private Map<String, Object> resultMessage;
        private boolean parametersOk = true;

        /** Этап, на котором цепочка оборвалась (дальше событий быть не может). */
        private Stage brokenAt;

        Check(QaRun run, List<EmulatorEvent> events, OffsetDateTime checkTime) {
            this.run = run;
            this.events = events == null ? List.of() : events;
            this.checkTime = checkTime;
        }

        CheckReport run(String emulatorFailure) {
            if (emulatorFailure != null) {
                String message = "Вызов эмулятора «Тет-о-твет» завершился ошибкой: " + emulatorFailure;
                add(Stage.SURVEY_START, Source.QA_SERVICE, null, checkTime,
                        "Эмулятор отвечает без ошибок", message, CheckResult.MISMATCH, message, null);
                error(Stage.SURVEY_START, ErrorCode.EMULATOR_FAILURE, message, "ответ эмулятора", emulatorFailure);
                brokenAt = Stage.SURVEY_START;
            }

            checkInterviewCreated();
            checkSurveyStarted();
            checkSurveyCompleted();
            checkResultReturn();
            checkParameters();
            checkProcessing();
            checkReward();
            checkExtraEvents();
            addResult();

            RunStatus status = errors.isEmpty() ? RunStatus.SUCCESS : RunStatus.ERROR;
            Stage errorStage = errors.isEmpty() ? null : errors.get(0).stage();
            Actual actual = new Actual(interviewUuid, ivId, actualSurveyStatus, actualStatus, actualAmount);
            return new CheckReport(List.copyOf(entries), List.copyOf(errors), status, errorStage, actual);
        }

        // ---------- Начало прохождения: «Тет-о-твет» создаёт InterviewUUID ----------

        private void checkInterviewCreated() {
            String expected = "«Тет-о-твет» создаёт InterviewUUID и передаёт данные в Survey Studio";
            EmulatorEvent event = take(EventType.INTERVIEW_CREATED);
            if (event == null) {
                missing(Stage.SURVEY_START, Source.TET_O_TVET, EventType.INTERVIEW_CREATED, expected,
                        ErrorCode.MISSING_EVENT, "Эмулятор «Тет-о-твет» не создал прохождение (нет InterviewUUID)");
                return;
            }
            interviewUuid = event.interviewUuid();

            List<Problem> problems = new ArrayList<>();
            if (isBlank(event.interviewUuid())) {
                problems.add(new Problem(ErrorCode.ID_MISMATCH, "InterviewUUID не сформирован", "InterviewUUID", "пусто"));
            }
            checkLink(event, problems);
            String actual = "InterviewUUID=" + event.interviewUuid() + ", Project_ID=" + event.projectId()
                    + ", QA_Run_ID=" + event.qaRunId();
            compare(Stage.SURVEY_START, event, expected, actual, problems);
        }

        // ---------- Начало прохождения: Survey Studio создаёт ivId ----------

        private void checkSurveyStarted() {
            EmulatorEvent noResponse = take(EventType.SURVEY_NO_RESPONSE);
            String reason = null;
            if (noResponse != null) {
                reason = text(noResponse.data().get("reason"));
                add(Stage.SURVEY_START, noResponse.source(), noResponse.type(), noResponse.time(),
                        "Survey Studio отвечает на запрос начала прохождения",
                        "«Тет-о-твет» не получил ответ от Survey Studio: " + reason,
                        CheckResult.INFO, null, noResponse.data());
            }

            String expected = "Survey Studio создаёт ivId, событие начала связано с Project_ID, QA_Run_ID и InterviewUUID";
            EmulatorEvent event = take(EventType.SURVEY_STARTED);
            if (event == null) {
                if (noResponse != null) {
                    missing(Stage.SURVEY_START, Source.SURVEY_STUDIO, EventType.SURVEY_STARTED, expected,
                            ErrorCode.NO_RESPONSE, "Нет ответа от эмулятора Survey Studio: событие начала прохождения "
                                    + "не получено (" + reason + ")");
                } else {
                    missing(Stage.SURVEY_START, Source.SURVEY_STUDIO, EventType.SURVEY_STARTED, expected,
                            ErrorCode.MISSING_EVENT, "Нет события начала прохождения от Survey Studio");
                }
                return;
            }
            ivId = event.ivId();

            List<Problem> problems = new ArrayList<>();
            if (isBlank(event.ivId())) {
                problems.add(new Problem(ErrorCode.ID_MISMATCH, "ivId не сформирован", "ivId", "пусто"));
            }
            checkLink(event, problems);
            if (interviewUuid != null && !interviewUuid.equals(event.interviewUuid())) {
                problems.add(new Problem(ErrorCode.ID_MISMATCH, "InterviewUUID в событии начала (" + event.interviewUuid()
                        + ") не совпадает с созданным в «Тет-о-твет»", interviewUuid, event.interviewUuid()));
            }
            String actual = "ivId=" + event.ivId() + ", InterviewUUID=" + event.interviewUuid()
                    + ", Project_ID=" + event.projectId() + ", QA_Run_ID=" + event.qaRunId();
            compare(Stage.SURVEY_START, event, expected, actual, problems);
        }

        // ---------- Завершение опроса и статус Survey Studio ----------

        private void checkSurveyCompleted() {
            String expected = "Survey Studio сообщает о завершении прохождения и передаёт результат";
            String expectedResult = "survey_status=" + run.expected().surveyStatus()
                    + ", reward_eligible=" + run.settings().rewardEligible();

            EmulatorEvent event = take(EventType.SURVEY_COMPLETED);
            if (event == null) {
                missing(Stage.SURVEY_COMPLETE, Source.SURVEY_STUDIO, EventType.SURVEY_COMPLETED, expected,
                        ErrorCode.MISSING_EVENT, "Не получен результат прохождения от Survey Studio");
                skip(Stage.SURVEY_STATUS, Source.SURVEY_STUDIO, EventType.SURVEY_COMPLETED, expectedResult,
                        "Не проверялся: нет результата прохождения");
                return;
            }

            List<Problem> problems = new ArrayList<>();
            if (ivId != null && !ivId.equals(event.ivId())) {
                problems.add(new Problem(ErrorCode.ID_MISMATCH, "Результат относится к другому прохождению (ivId="
                        + event.ivId() + ")", ivId, event.ivId()));
            }
            compare(Stage.SURVEY_COMPLETE, event, expected, "Прохождение ivId=" + event.ivId() + " завершено", problems);

            Object status = event.data().get(ResultFields.SURVEY_STATUS);
            Object eligible = event.data().get(ResultFields.REWARD_ELIGIBLE);
            actualSurveyStatus = text(status);

            List<Problem> statusProblems = new ArrayList<>();
            if (!Objects.equals(run.expected().surveyStatus(), status)) {
                statusProblems.add(new Problem(ErrorCode.WRONG_SURVEY_STATUS, "Неверный статус прохождения: ожидался "
                        + run.expected().surveyStatus() + ", получен " + status, run.expected().surveyStatus(), text(status)));
            }
            if (!Objects.equals(run.settings().rewardEligible(), eligible)) {
                statusProblems.add(new Problem(ErrorCode.REWARD_ELIGIBLE_MISMATCH, "reward_eligible=" + eligible
                        + " не соответствует настройкам сценария (" + run.settings().rewardEligible() + ")",
                        String.valueOf(run.settings().rewardEligible()), text(eligible)));
            }
            compare(Stage.SURVEY_STATUS, event, expectedResult,
                    "survey_status=" + status + ", reward_eligible=" + eligible, statusProblems);
        }

        // ---------- Возврат в «Тет-о-твет» ----------

        private void checkResultReturn() {
            String expected = "Survey Studio формирует событие возврата результата в «Тет-о-твет»";
            EmulatorEvent event = take(EventType.RESULT_SENT);
            if (event == null) {
                missing(Stage.RESULT_RETURN, Source.SURVEY_STUDIO, EventType.RESULT_SENT, expected,
                        ErrorCode.MISSING_EVENT, "Событие возврата в «Тет-о-твет» не сформировано после завершения опроса");
                return;
            }
            resultEvent = event;
            resultMessage = messageOf(event);
            add(Stage.RESULT_RETURN, event.source(), event.type(), event.time(), expected,
                    "Событие возврата сформировано и отправлено в «Тет-о-твет»", CheckResult.OK, null, event.data());
        }

        // ---------- Передача параметров ----------

        private void checkParameters() {
            String expected = ResultFields.PROJECT_ID + "=" + run.projectId()
                    + ", " + ResultFields.QA_RUN_ID + "=" + run.id()
                    + ", " + ResultFields.INTERVIEW_UUID + "=" + orDash(interviewUuid)
                    + ", " + ResultFields.IV_ID + "=" + orDash(ivId)
                    + ", " + ResultFields.SURVEY_STATUS + "=" + run.expected().surveyStatus()
                    + ", " + ResultFields.REWARD_ELIGIBLE + "=" + run.settings().rewardEligible();
            if (resultEvent == null) {
                skip(Stage.PARAMETERS, Source.SURVEY_STUDIO, EventType.RESULT_SENT, expected,
                        "Параметры не проверялись: нет события возврата");
                return;
            }

            List<Problem> problems = new ArrayList<>();
            checkText(ResultFields.PROJECT_ID, run.projectId(), problems);
            checkText(ResultFields.QA_RUN_ID, run.id(), problems);
            checkText(ResultFields.INTERVIEW_UUID, interviewUuid, problems);
            checkText(ResultFields.IV_ID, ivId, problems);
            checkText(ResultFields.SURVEY_STATUS, run.expected().surveyStatus(), problems);
            checkFlag(ResultFields.REWARD_ELIGIBLE, run.settings().rewardEligible(), problems);
            parametersOk = problems.isEmpty();

            compare(Stage.PARAMETERS, resultEvent, expected, "Получено: " + formatMessage(resultMessage), problems);
        }

        /** Обязательный строковый параметр: есть, не null, не пустой и совпадает с ожидаемым. */
        private void checkText(String name, String expectedValue, List<Problem> problems) {
            if (!resultMessage.containsKey(name)) {
                problems.add(new Problem(ErrorCode.MISSING_PARAMETER, "Отсутствует обязательный параметр " + name,
                        expectedValue, "отсутствует"));
                return;
            }
            Object value = resultMessage.get(name);
            if (value == null) {
                problems.add(new Problem(ErrorCode.INVALID_PARAMETER, "Параметр " + name + " равен null",
                        expectedValue, "null"));
            } else if (!(value instanceof String textValue)) {
                problems.add(new Problem(ErrorCode.INVALID_PARAMETER, "Параметр " + name + " должен быть строкой",
                        expectedValue, String.valueOf(value)));
            } else if (textValue.isBlank()) {
                problems.add(new Problem(ErrorCode.INVALID_PARAMETER, "Параметр " + name + " - пустая строка",
                        expectedValue, "\"" + textValue + "\""));
            } else if (expectedValue != null && !expectedValue.equals(textValue)) {
                problems.add(new Problem(ErrorCode.INVALID_PARAMETER, "Параметр " + name + "=" + textValue
                        + " не совпадает с ожидаемым значением " + expectedValue, expectedValue, textValue));
            }
        }

        /** Обязательный логический параметр: есть, именно true/false и совпадает с настройкой сценария. */
        private void checkFlag(String name, boolean expectedValue, List<Problem> problems) {
            if (!resultMessage.containsKey(name)) {
                problems.add(new Problem(ErrorCode.MISSING_PARAMETER, "Отсутствует обязательный параметр " + name,
                        String.valueOf(expectedValue), "отсутствует"));
                return;
            }
            Object value = resultMessage.get(name);
            if (!(value instanceof Boolean flag)) {
                problems.add(new Problem(ErrorCode.INVALID_PARAMETER, "Параметр " + name
                        + " должен иметь значение true или false", String.valueOf(expectedValue), String.valueOf(value)));
            } else if (flag != expectedValue) {
                problems.add(new Problem(ErrorCode.INVALID_PARAMETER, "Параметр " + name + "=" + flag
                        + " не соответствует настройкам сценария (" + expectedValue + ")",
                        String.valueOf(expectedValue), String.valueOf(flag)));
            }
        }

        // ---------- Обработка в «Тет-о-твет» ----------

        private void checkProcessing() {
            String expectedStatus = "status=" + run.expected().status();
            if (resultEvent == null) {
                // возврата не было - значит и обработки быть не должно
                skip(Stage.PROCESSING, Source.TET_O_TVET, null, expectedStatus,
                        "Обработка не начиналась: событие возврата не поступало");
                return;
            }

            String expectedReaction = parametersOk
                    ? "«Тет-о-твет» принимает сообщение к обработке"
                    : "«Тет-о-твет» отклоняет сообщение с некорректными параметрами";
            EmulatorEvent response = takeFirstAfter(resultEvent,
                    EventType.RESULT_ACCEPTED, EventType.RESULT_REJECTED, EventType.RESULT_DUPLICATE);
            if (response == null) {
                missing(Stage.PROCESSING, Source.TET_O_TVET, EventType.RESULT_ACCEPTED, expectedReaction,
                        ErrorCode.MISSING_EVENT, "«Тет-о-твет» не отреагировал на событие возврата");
                return;
            }

            if (response.type() != EventType.RESULT_ACCEPTED) {
                String reason = text(response.data().get("reason"));
                if (!parametersOk) {
                    // ожидаемая реакция на ошибку передачи параметров, новой ошибки здесь нет
                    add(Stage.PROCESSING, response.source(), response.type(), response.time(), expectedStatus,
                            "Сообщение отклонено «Тет-о-твет» (" + reason + "). Статус и вознаграждение не определялись",
                            CheckResult.SKIPPED, null, response.data());
                    breakChain(Stage.PARAMETERS);
                } else {
                    String message = "«Тет-о-твет» отклонил корректное сообщение: " + reason;
                    add(Stage.PROCESSING, response.source(), response.type(), response.time(), expectedReaction,
                            "Сообщение отклонено: " + reason, CheckResult.MISMATCH, message, response.data());
                    error(Stage.PROCESSING, ErrorCode.UNEXPECTED_REJECT, message, expectedReaction, reason);
                    breakChain(Stage.PROCESSING);
                }
                return;
            }

            if (parametersOk) {
                add(Stage.PROCESSING, response.source(), response.type(), response.time(), expectedReaction,
                        "Сообщение принято к обработке", CheckResult.OK, null, response.data());
            } else {
                String message = "«Тет-о-твет» принял сообщение с некорректными параметрами";
                add(Stage.PROCESSING, response.source(), response.type(), response.time(), expectedReaction,
                        "Сообщение принято к обработке", CheckResult.MISMATCH, message, response.data());
                error(Stage.PROCESSING, ErrorCode.INVALID_ACCEPTED, message, expectedReaction, "сообщение принято");
            }

            EmulatorEvent statusEvent = take(EventType.STATUS_ASSIGNED);
            if (statusEvent == null) {
                missing(Stage.PROCESSING, Source.TET_O_TVET, EventType.STATUS_ASSIGNED, expectedStatus,
                        ErrorCode.MISSING_EVENT, "«Тет-о-твет» не присвоил итоговый статус прохождения");
                return;
            }
            actualStatus = text(statusEvent.data().get("status"));
            List<Problem> problems = new ArrayList<>();
            if (!Objects.equals(run.expected().status(), actualStatus)) {
                problems.add(new Problem(ErrorCode.STATUS_MISMATCH, "Неверный статус: ожидался " + run.expected().status()
                        + ", получен " + actualStatus, run.expected().status(), actualStatus));
            }
            compare(Stage.PROCESSING, statusEvent, expectedStatus, "status=" + actualStatus, problems);
        }

        // ---------- Вознаграждение ----------

        private void checkReward() {
            int expectedAmount = run.expected().amount();
            boolean expectedAccrued = expectedAmount > 0;
            String expected = "amount=" + expectedAmount
                    + (expectedAccrued ? ", вознаграждение начисляется" : ", вознаграждение не начисляется");

            EmulatorEvent event = take(EventType.REWARD_DETERMINED);
            if (event == null) {
                missing(Stage.REWARD, Source.TET_O_TVET, EventType.REWARD_DETERMINED, expected,
                        ErrorCode.MISSING_EVENT, "«Тет-о-твет» не определил вознаграждение");
                return;
            }

            Object amountValue = event.data().get("amount");
            Object accruedValue = event.data().get("accrued");
            actualAmount = amountValue instanceof Number number ? number.intValue() : null;

            List<Problem> problems = new ArrayList<>();
            if (actualAmount == null || actualAmount != expectedAmount) {
                problems.add(new Problem(ErrorCode.AMOUNT_MISMATCH, "Неверная сумма вознаграждения: ожидалось "
                        + expectedAmount + ", получено " + amountValue, String.valueOf(expectedAmount), String.valueOf(amountValue)));
            }
            if (!Objects.equals(expectedAccrued, accruedValue)) {
                problems.add(new Problem(ErrorCode.REWARD_FLAG_MISMATCH, "Факт начисления не совпадает: ожидалось "
                        + (expectedAccrued ? "начисление" : "без начисления") + ", получено accrued=" + accruedValue,
                        String.valueOf(expectedAccrued), String.valueOf(accruedValue)));
            }
            String actual = "amount=" + amountValue
                    + (Boolean.TRUE.equals(accruedValue) ? ", вознаграждение начислено" : ", вознаграждение не начислено");
            compare(Stage.REWARD, event, expected, actual, problems);
        }

        // ---------- Повторы и всё, что не вошло в основную цепочку ----------

        private void checkExtraEvents() {
            for (EmulatorEvent event : events) {
                if (used.contains(event)) {
                    continue;
                }
                used.add(event);
                switch (event.type()) {
                    case RESULT_SENT -> {
                        String message = "Событие возврата передано повторно в рамках одного запуска (попытка "
                                + event.data().get("attempt") + ")";
                        add(Stage.RESULT_RETURN, event.source(), event.type(), event.time(),
                                "Событие возврата передаётся один раз", message, CheckResult.MISMATCH, message, event.data());
                        error(Stage.RESULT_RETURN, ErrorCode.DUPLICATE_EVENT, message, "1 событие возврата", "повторное событие");
                    }
                    case RESULT_DUPLICATE, RESULT_REJECTED -> add(Stage.PROCESSING, event.source(), event.type(), event.time(),
                            "Повторное сообщение не обрабатывается и не даёт второго начисления",
                            event.type().title() + ": " + text(event.data().get("reason")), CheckResult.OK, null, event.data());
                    case RESULT_ACCEPTED, STATUS_ASSIGNED ->
                            duplicateProcessing(Stage.PROCESSING, event, "«Тет-о-твет» повторно обработал результат прохождения");
                    case REWARD_DETERMINED -> duplicateProcessing(Stage.REWARD, event,
                            "Вознаграждение определено повторно (amount=" + event.data().get("amount")
                                    + "), возможно двойное начисление");
                    default -> add(stageOf(event.type()), event.source(), event.type(), event.time(), "-",
                            "Дополнительное событие: " + event.type().title(), CheckResult.INFO, null, event.data());
                }
            }
        }

        private void duplicateProcessing(Stage stage, EmulatorEvent event, String message) {
            add(stage, event.source(), event.type(), event.time(), "Прохождение обрабатывается один раз",
                    message, CheckResult.MISMATCH, message, event.data());
            error(stage, ErrorCode.DUPLICATE_PROCESSING, message, "одна обработка", "повторная обработка");
        }

        private static Stage stageOf(EventType type) {
            return switch (type) {
                case INTERVIEW_CREATED, SURVEY_NO_RESPONSE, SURVEY_STARTED -> Stage.SURVEY_START;
                case SURVEY_COMPLETED -> Stage.SURVEY_COMPLETE;
                case RESULT_SENT -> Stage.RESULT_RETURN;
                case REWARD_DETERMINED -> Stage.REWARD;
                default -> Stage.PROCESSING;
            };
        }

        // ---------- Итог ----------

        private void addResult() {
            String expected = "Все обязательные события и значения соответствуют ожидаемым";
            if (errors.isEmpty()) {
                add(Stage.RESULT, Source.QA_SERVICE, null, checkTime, expected,
                        "Успешно: расхождений не найдено", CheckResult.OK, null, null);
                return;
            }
            RunError first = errors.get(0);
            String actual = "Ошибка: найдено расхождений - " + errors.size()
                    + ". Первое расхождение на этапе: " + first.stage().title() + ". " + first.message();
            add(Stage.RESULT, Source.QA_SERVICE, null, checkTime, expected, actual, CheckResult.MISMATCH, first.message(), null);
        }

        // ---------- вспомогательное ----------

        /** Событие должно относиться к текущему проекту и запуску. */
        private void checkLink(EmulatorEvent event, List<Problem> problems) {
            if (!Objects.equals(run.projectId(), event.projectId())) {
                problems.add(new Problem(ErrorCode.ID_MISMATCH, "Project_ID события (" + event.projectId()
                        + ") не совпадает с проектом запуска", run.projectId(), event.projectId()));
            }
            if (!Objects.equals(run.id(), event.qaRunId())) {
                problems.add(new Problem(ErrorCode.ID_MISMATCH, "QA_Run_ID события (" + event.qaRunId()
                        + ") не совпадает с запуском", run.id(), event.qaRunId()));
            }
        }

        /** Запись в журнал по событию: OK, если проблем нет, иначе расхождение и ошибки по каждой проблеме. */
        private void compare(Stage stage, EmulatorEvent event, String expected, String actual, List<Problem> problems) {
            if (problems.isEmpty()) {
                add(stage, event.source(), event.type(), event.time(), expected, actual, CheckResult.OK, null, event.data());
                return;
            }
            StringJoiner text = new StringJoiner("; ");
            for (Problem problem : problems) {
                text.add(problem.message());
                error(stage, problem.code(), problem.message(), problem.expected(), problem.actual());
            }
            add(stage, event.source(), event.type(), event.time(), expected, actual, CheckResult.MISMATCH,
                    text.toString(), event.data());
        }

        /** Обязательного события нет. Если цепочка уже оборвалась раньше - это не новая ошибка. */
        private void missing(Stage stage, Source source, EventType type, String expected, ErrorCode code, String message) {
            if (brokenAt != null) {
                skip(stage, source, type, expected, "Этап не выполнялся: цепочка прервана на этапе " + brokenAt.title());
                return;
            }
            add(stage, source, type, checkTime, expected, "Событие отсутствует", CheckResult.MISSING, message, null);
            error(stage, code, message, expected, "событие отсутствует");
            brokenAt = stage;
        }

        private void skip(Stage stage, Source source, EventType type, String expected, String reason) {
            add(stage, source, type, checkTime, expected, reason, CheckResult.SKIPPED, null, null);
        }

        private void breakChain(Stage stage) {
            if (brokenAt == null) {
                brokenAt = stage;
            }
        }

        private EmulatorEvent take(EventType type) {
            for (EmulatorEvent event : events) {
                if (event.type() == type && !used.contains(event)) {
                    used.add(event);
                    return event;
                }
            }
            return null;
        }

        /** Первое неиспользованное событие одного из типов, случившееся после anchor. */
        private EmulatorEvent takeFirstAfter(EmulatorEvent anchor, EventType... types) {
            boolean after = false;
            for (EmulatorEvent event : events) {
                if (event == anchor) {
                    after = true;
                    continue;
                }
                if (after && !used.contains(event) && List.of(types).contains(event.type())) {
                    used.add(event);
                    return event;
                }
            }
            return null;
        }

        private void add(Stage stage, Source source, EventType type, OffsetDateTime time, String expected,
                         String actual, CheckResult result, String error, Map<String, Object> data) {
            entries.add(new JournalEntry(0, time, stage, source, type, run.projectId(), run.id(),
                    interviewUuid, ivId, expected, actual, result, error, data));
        }

        private void error(Stage stage, ErrorCode code, String message, String expected, String actual) {
            errors.add(new RunError(errors.size() + 1, stage, code, message, expected, actual, checkTime));
        }

        @SuppressWarnings("unchecked")
        private static Map<String, Object> messageOf(EmulatorEvent event) {
            Object message = event.data().get("message");
            return message instanceof Map ? (Map<String, Object>) message : Map.of();
        }

        private static String formatMessage(Map<String, Object> message) {
            if (message.isEmpty()) {
                return "пустое сообщение";
            }
            StringJoiner joiner = new StringJoiner(", ");
            message.forEach((key, value) -> joiner.add(key + "=" + value));
            return joiner.toString();
        }

        private static boolean isBlank(String value) {
            return value == null || value.isBlank();
        }

        private static String text(Object value) {
            return value == null ? null : value.toString();
        }

        private static String orDash(String value) {
            return value == null ? "-" : value;
        }
    }

    /** Одна найденная проблема с деталями для таблицы ошибок. */
    private record Problem(ErrorCode code, String message, String expected, String actual) {
    }
}
