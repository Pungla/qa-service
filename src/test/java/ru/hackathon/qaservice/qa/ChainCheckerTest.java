package ru.hackathon.qaservice.qa;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ru.hackathon.qaservice.emulator.EmulationSettings;
import ru.hackathon.qaservice.emulator.EmulatorEvent;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.emulator.Source;
import ru.hackathon.qaservice.qa.model.Actual;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.ErrorCode;
import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunError;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.Stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.hackathon.qaservice.emulator.EventType.INTERVIEW_CREATED;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_ACCEPTED;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_REJECTED;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_SENT;
import static ru.hackathon.qaservice.emulator.EventType.REWARD_DETERMINED;
import static ru.hackathon.qaservice.emulator.EventType.STATUS_ASSIGNED;
import static ru.hackathon.qaservice.emulator.EventType.SURVEY_COMPLETED;
import static ru.hackathon.qaservice.emulator.EventType.SURVEY_STARTED;

/**
 * Проверка модуля сравнения отдельно от эмуляторов: события собираем руками, поэтому можно проверить случаи, которых нет в обязательных сценариях.
 */
class ChainCheckerTest {

    private static final String RUN_ID = "11111111-1111-1111-1111-111111111111";
    private static final String INTERVIEW = "22222222-2222-2222-2222-222222222222";
    private static final String IV_ID = "33333333-3333-3333-3333-333333333333";

    private final ChainChecker checker = new ChainChecker(Clock.systemDefaultZone());

    @Test
    void correctChainGivesSuccess() {
        CheckReport report = checker.check(run(FailureType.NONE), chain(message(), RESULT_ACCEPTED, "rewarded", 100), null);

        assertEquals(RunStatus.SUCCESS, report.status());
        assertTrue(report.errors().isEmpty());
        assertTrue(report.entries().stream().allMatch(e -> e.result() == CheckResult.OK));
        assertEquals(new Actual(INTERVIEW, IV_ID, "completed", "rewarded", 100), report.actual());
    }

    @Test
    void verdictDoesNotDependOnFailureSetting() {
        // в настройках указан сбой, но события корректные - значит "Успешно"
        CheckReport withFlag = checker.check(run(FailureType.NO_CALLBACK), chain(message(), RESULT_ACCEPTED, "rewarded", 100), null);
        assertEquals(RunStatus.SUCCESS, withFlag.status());

        // сбоя в настройках нет, но события возврата нет - значит "Ошибка"
        List<EmulatorEvent> noReturn = chain(message(), RESULT_ACCEPTED, "rewarded", 100).subList(0, 3);
        CheckReport withoutFlag = checker.check(run(FailureType.NONE), noReturn, null);
        assertEquals(RunStatus.ERROR, withoutFlag.status());
        assertEquals(Stage.RESULT_RETURN, withoutFlag.errorStage());
    }

    @Test
    void emptyStringParameterIsInvalid() {
        Map<String, Object> message = message();
        message.put("ivId", "");

        CheckReport report = checker.check(run(FailureType.NONE), chain(message, RESULT_REJECTED, null, 0), null);

        assertEquals(RunStatus.ERROR, report.status());
        assertEquals(Stage.PARAMETERS, report.errorStage());
        RunError error = report.errors().get(0);
        assertEquals(ErrorCode.INVALID_PARAMETER, error.code());
        assertTrue(error.message().contains("ivId"));
        assertEquals(CheckResult.SKIPPED, find(report, Stage.PROCESSING).result());
        assertEquals(CheckResult.SKIPPED, find(report, Stage.REWARD).result());
    }

    @Test
    void nullParameterIsInvalid() {
        Map<String, Object> message = message();
        message.put("QA_Run_ID", null);

        CheckReport report = checker.check(run(FailureType.NONE), chain(message, RESULT_REJECTED, null, 0), null);

        assertEquals(ErrorCode.INVALID_PARAMETER, report.errors().get(0).code());
        assertTrue(report.errors().get(0).message().contains("QA_Run_ID"));
    }

    @Test
    void rewardEligibleMustBeBoolean() {
        Map<String, Object> message = message();
        message.put("reward_eligible", "true");

        CheckReport report = checker.check(run(FailureType.NONE), chain(message, RESULT_REJECTED, null, 0), null);

        assertEquals(ErrorCode.INVALID_PARAMETER, report.errors().get(0).code());
        assertTrue(report.errors().get(0).message().contains("reward_eligible"));
    }

    @Test
    void foreignRunIdIsDetected() {
        Map<String, Object> message = message();
        message.put("QA_Run_ID", "99999999-9999-9999-9999-999999999999");

        CheckReport report = checker.check(run(FailureType.NONE), chain(message, RESULT_REJECTED, null, 0), null);

        RunError error = report.errors().get(0);
        assertEquals(ErrorCode.INVALID_PARAMETER, error.code());
        assertEquals(RUN_ID, error.expected());
        assertEquals("99999999-9999-9999-9999-999999999999", error.actual());
    }

    @Test
    void acceptingInvalidMessageIsAnError() {
        // "Тет-о-твет" не должен был принимать сообщение без ivId
        Map<String, Object> message = message();
        message.remove("ivId");

        CheckReport report = checker.check(run(FailureType.NONE), chain(message, RESULT_ACCEPTED, "rewarded", 100), null);

        assertEquals(List.of(ErrorCode.MISSING_PARAMETER, ErrorCode.INVALID_ACCEPTED), codes(report));
    }

    @Test
    void rejectingValidMessageIsAnError() {
        CheckReport report = checker.check(run(FailureType.NONE), chain(message(), RESULT_REJECTED, null, 0), null);

        assertEquals(List.of(ErrorCode.UNEXPECTED_REJECT), codes(report));
        assertEquals(Stage.PROCESSING, report.errorStage());
        assertEquals(CheckResult.SKIPPED, find(report, Stage.REWARD).result());
    }

    @Test
    void noEventsAtAll() {
        CheckReport report = checker.check(run(FailureType.NONE), List.of(), null);

        assertEquals(RunStatus.ERROR, report.status());
        // ошибка одна - самая первая, остальные этапы просто не выполнялись
        assertEquals(List.of(ErrorCode.MISSING_EVENT), codes(report));
        assertEquals(Stage.SURVEY_START, report.errorStage());
        long skipped = report.entries().stream().filter(e -> e.result() == CheckResult.SKIPPED).count();
        assertEquals(7, skipped);
    }

    @Test
    void duplicateRewardIsDetected() {
        List<EmulatorEvent> events = chain(message(), RESULT_ACCEPTED, "rewarded", 100);
        events.add(event(REWARD_DETERMINED, Source.TET_O_TVET, Map.of("amount", 100, "accrued", true)));

        CheckReport report = checker.check(run(FailureType.NONE), events, null);

        assertEquals(List.of(ErrorCode.DUPLICATE_PROCESSING), codes(report));
        assertEquals(Stage.REWARD, report.errorStage());
    }

    @Test
    void emulatorFailureIsRecorded() {
        CheckReport report = checker.check(run(FailureType.NONE), List.of(), "connection refused");

        assertEquals(RunStatus.ERROR, report.status());
        assertEquals(ErrorCode.EMULATOR_FAILURE, report.errors().get(0).code());
        assertEquals(1, report.errors().size());
    }

    @Test
    void wrongSurveyStatusIsDetected() {
        List<EmulatorEvent> events = chain(message(), RESULT_ACCEPTED, "rewarded", 100);
        events.set(2, event(SURVEY_COMPLETED, Source.SURVEY_STUDIO, Map.of("survey_status", "screened_out", "reward_eligible", true)));

        CheckReport report = checker.check(run(FailureType.NONE), events, null);

        assertEquals(ErrorCode.WRONG_SURVEY_STATUS, report.errors().get(0).code());
        assertEquals(Stage.SURVEY_STATUS, report.errorStage());
    }

    @Test
    void shouldReportOrderErrorWhenRewardPrecedesStatus() {
        final var events = chain(message(), RESULT_ACCEPTED, "rewarded", 100);
        Collections.swap(events, 5, 6);

        final var report = checker.check(run(FailureType.NONE), events, null);

        assertEquals(List.of(ErrorCode.EVENT_OUT_OF_ORDER), codes(report));
        assertEquals(CheckResult.MISMATCH, find(report, Stage.REWARD).result());
    }

    @Test
    void shouldRejectRewardWhenRunIdDiffers() {
        final var events = chain(message(), RESULT_ACCEPTED, "rewarded", 100);
        events.set(6, new EmulatorEvent(REWARD_DETERMINED, Source.TET_O_TVET, OffsetDateTime.now(),
            "P1", "another-run", INTERVIEW, IV_ID, Map.of("amount", 100, "accrued", true)));

        final var report = checker.check(run(FailureType.NONE), events, null);

        assertEquals(List.of(ErrorCode.ID_MISMATCH), codes(report));
        assertEquals(Stage.REWARD, report.errorStage());
    }

    @Test
    void shouldReportMismatchWhenRewardIsFractional() {
        final var events = chain(message(), RESULT_ACCEPTED, "rewarded", 100);
        events.set(6, event(REWARD_DETERMINED, Source.TET_O_TVET, Map.of("amount", 100.5, "accrued", true)));

        final var report = checker.check(run(FailureType.NONE), events, null);

        assertEquals(List.of(ErrorCode.AMOUNT_MISMATCH), codes(report));
        assertEquals("100.5", report.errors().get(0).actual());
    }

    @Test
    void shouldDetectDuplicateWhenSameEventIsDeliveredTwice() {
        final var events = chain(message(), RESULT_ACCEPTED, "rewarded", 100);
        events.add(events.get(6));

        final var report = checker.check(run(FailureType.NONE), events, null);

        assertEquals(List.of(ErrorCode.DUPLICATE_PROCESSING), codes(report));
    }


    private static QaRun run(FailureType failure) {
        return new QaRun(RUN_ID, "P1", "S1", "PR1", null, RunStatus.PENDING,
            new EmulationSettings("completed", true, failure, null),
            new Expected("completed", "rewarded", 100), Actual.EMPTY, null, OffsetDateTime.now(), null);
    }

    private static Map<String, Object> message() {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("Project_ID", "P1");
        message.put("QA_Run_ID", RUN_ID);
        message.put("InterviewUUID", INTERVIEW);
        message.put("ivId", IV_ID);
        message.put("survey_status", "completed");
        message.put("reward_eligible", true);
        return message;
    }

    /**
     * Цепочка событий; reaction - как "Тет-о-твет" отреагировал на сообщение возврата.
     */
    private static List<EmulatorEvent> chain(Map<String, Object> message, EventType reaction, String status, int amount) {
        List<EmulatorEvent> events = new ArrayList<>();
        events.add(event(INTERVIEW_CREATED, Source.TET_O_TVET, Map.of()));
        events.add(event(SURVEY_STARTED, Source.SURVEY_STUDIO, Map.of()));
        events.add(event(SURVEY_COMPLETED, Source.SURVEY_STUDIO, Map.of("survey_status", "completed", "reward_eligible", true)));
        events.add(event(RESULT_SENT, Source.SURVEY_STUDIO, Map.of("attempt", 1, "message", message)));
        if (reaction == RESULT_REJECTED) {
            events.add(event(RESULT_REJECTED, Source.TET_O_TVET, Map.of("reason", "некорректное сообщение")));
            return events;
        }
        events.add(event(RESULT_ACCEPTED, Source.TET_O_TVET, Map.of()));
        events.add(event(STATUS_ASSIGNED, Source.TET_O_TVET, Map.of("status", status)));
        events.add(event(REWARD_DETERMINED, Source.TET_O_TVET, Map.of("amount", amount, "accrued", amount > 0)));
        return events;
    }

    private static EmulatorEvent event(EventType type, Source source, Map<String, Object> data) {
        String ivId = type == INTERVIEW_CREATED
            ? null
            : IV_ID;
        return new EmulatorEvent(type, source, OffsetDateTime.now(), "P1", RUN_ID, INTERVIEW, ivId, data);
    }

    private static List<ErrorCode> codes(CheckReport report) {
        return report.errors().stream().map(RunError::code).toList();
    }

    private static JournalEntry find(CheckReport report, Stage stage) {
        return report.entries().stream().filter(e -> e.stage() == stage).reduce((first, second) -> second).orElseThrow();
    }
}
