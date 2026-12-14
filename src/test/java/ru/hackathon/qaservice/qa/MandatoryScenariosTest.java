package ru.hackathon.qaservice.qa;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.hackathon.qaservice.TestEnv;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.ErrorCode;
import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunDetails;
import ru.hackathon.qaservice.qa.model.RunError;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.Stage;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.hackathon.qaservice.qa.model.Stage.PARAMETERS;
import static ru.hackathon.qaservice.qa.model.Stage.PROCESSING;
import static ru.hackathon.qaservice.qa.model.Stage.RESULT;
import static ru.hackathon.qaservice.qa.model.Stage.RESULT_RETURN;
import static ru.hackathon.qaservice.qa.model.Stage.REWARD;
import static ru.hackathon.qaservice.qa.model.Stage.RUN_CREATED;
import static ru.hackathon.qaservice.qa.model.Stage.SURVEY_COMPLETE;
import static ru.hackathon.qaservice.qa.model.Stage.SURVEY_START;
import static ru.hackathon.qaservice.qa.model.Stage.SURVEY_STATUS;

/**
 * Пять обязательных сценариев ТЗ (сценарий 5 - в двух вариантах) на уровне QaService.
 */
class MandatoryScenariosTest {

    private TestEnv env;

    @BeforeEach
    void setUp() {
        env = TestEnv.create();
    }

    @AfterEach
    void tearDown() {
        env.close();
    }

    @Test
    void createRunSavesSettingsAndExpectedValues() {
        QaRun run = env.create("S1").run();

        assertDoesNotThrow(() -> UUID.fromString(run.id()));
        assertEquals(RunStatus.PENDING, run.status());
        assertEquals(new Expected("completed", "rewarded", 100), run.expected());
        assertEquals(FailureType.NONE, run.settings().failureType());
        assertTrue(run.settings().rewardEligible());

        // всё это реально лежит в БД
        assertEquals(run, env.qa.getRun(run.id()).run());
        List<JournalEntry> journal = env.qa.getJournal(run.id()).entries();
        assertEquals(1, journal.size());
        assertEquals(RUN_CREATED, journal.get(0).stage());
    }

    @Test
    void eachRunGetsOwnId() {
        String first = env.create("S1").run().id();
        String second = env.create("S1").run().id();

        assertNotEquals(first, second);
    }

    @Test
    void scenario1SuccessWithReward() {
        RunDetails result = env.createAndExecute("S1");

        assertEquals(RunStatus.SUCCESS, result.run().status());
        assertTrue(result.errors().isEmpty());
        assertNull(result.run().errorStage());
        assertEquals("rewarded", result.run().actual().status());
        assertEquals(100, result.run().actual().amount());
        assertNotNull(result.run().actual().interviewUuid());
        assertNotNull(result.run().actual().ivId());

        List<JournalEntry> journal = env.journal(result);
        assertEquals(List.of(RUN_CREATED, SURVEY_START, SURVEY_START, SURVEY_COMPLETE, SURVEY_STATUS, RESULT_RETURN,
                PARAMETERS, PROCESSING, PROCESSING, REWARD, RESULT), stages(journal));
        assertTrue(journal.stream().allMatch(e -> e.result() == CheckResult.OK || e.result() == CheckResult.INFO));
        for (int i = 0; i < journal.size(); i++) {
            assertEquals(i + 1, journal.get(i).seq());
        }
    }

    @Test
    void scenario2SuccessWithoutReward() {
        RunDetails result = env.createAndExecute("S2");

        assertEquals(RunStatus.SUCCESS, result.run().status());
        assertTrue(result.errors().isEmpty());
        assertEquals("no_reward", result.run().actual().status());
        assertEquals(0, result.run().actual().amount());
        // отсутствие вознаграждения ошибкой не считается
        assertEquals(CheckResult.OK, last(env.journal(result), REWARD).result());
    }

    @Test
    void scenario3MissingReturnEvent() {
        RunDetails result = env.createAndExecute("S3");

        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(RESULT_RETURN, result.run().errorStage());
        assertEquals(List.of(ErrorCode.MISSING_EVENT), codes(result));

        List<JournalEntry> journal = env.journal(result);
        JournalEntry returnEntry = last(journal, RESULT_RETURN);
        assertEquals(CheckResult.MISSING, returnEntry.result());
        assertEquals("Событие отсутствует", returnEntry.actual());
        // дальше обработки не было - это видно в журнале
        assertEquals(CheckResult.SKIPPED, last(journal, PARAMETERS).result());
        assertEquals(CheckResult.SKIPPED, last(journal, PROCESSING).result());
        assertEquals(CheckResult.SKIPPED, last(journal, REWARD).result());
        assertNull(result.run().actual().status());
        assertNull(result.run().actual().amount());
    }

    @Test
    void scenario4MissingIvIdParameter() {
        RunDetails result = env.createAndExecute("S4");

        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(PARAMETERS, result.run().errorStage());
        assertEquals(List.of(ErrorCode.MISSING_PARAMETER), codes(result));
        RunError error = result.errors().get(0);
        assertTrue(error.message().contains("ivId"));
        assertEquals("отсутствует", error.actual());

        List<JournalEntry> journal = env.journal(result);
        JournalEntry parameters = last(journal, PARAMETERS);
        assertEquals(CheckResult.MISMATCH, parameters.result());
        assertTrue(parameters.error().contains("ivId"));
        JournalEntry processing = last(journal, PROCESSING);
        assertEquals(EventType.RESULT_REJECTED, processing.eventType());
        assertEquals(CheckResult.SKIPPED, processing.result());
        assertEquals(CheckResult.SKIPPED, last(journal, REWARD).result());
    }

    @Test
    void scenario5aWrongStatus() {
        RunDetails result = env.createAndExecute("S5A");

        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(PROCESSING, result.run().errorStage());
        assertEquals(List.of(ErrorCode.STATUS_MISMATCH), codes(result));
        assertEquals("rewarded", result.errors().get(0).expected());
        assertEquals("no_reward", result.errors().get(0).actual());

        // сумма при этом верная - журнал показывает расхождение только по статусу
        assertEquals(CheckResult.OK, last(env.journal(result), REWARD).result());
        assertEquals(100, result.run().actual().amount());
    }

    @Test
    void scenario5bWrongAmount() {
        RunDetails result = env.createAndExecute("S5B");

        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(REWARD, result.run().errorStage());
        assertEquals(List.of(ErrorCode.AMOUNT_MISMATCH), codes(result));
        assertEquals("100", result.errors().get(0).expected());
        assertEquals("50", result.errors().get(0).actual());

        JournalEntry status = env.journal(result).stream()
                .filter(e -> e.eventType() == EventType.STATUS_ASSIGNED).findFirst().orElseThrow();
        assertEquals(CheckResult.OK, status.result());
    }

    @Test
    void changedExpectedAmountIsDetected() {
        // эмулятор по правилам начислит 100, а мы ожидаем 200
        QaRun run = env.qa.createRun(new CreateRunCommand("P1", "S1", "PR1", null, 200)).run();
        RunDetails result = env.qa.executeRun(run.id());

        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(List.of(ErrorCode.AMOUNT_MISMATCH), codes(result));
        assertEquals("200", result.errors().get(0).expected());
        assertEquals("100", result.errors().get(0).actual());
    }

    @Test
    void changedExpectedStatusIsDetected() {
        QaRun run = env.qa.createRun(new CreateRunCommand("P1", "S2", "PR1", "rewarded", 100)).run();
        RunDetails result = env.qa.executeRun(run.id());

        assertEquals(RunStatus.ERROR, result.run().status());
        assertTrue(codes(result).contains(ErrorCode.STATUS_MISMATCH));
        assertTrue(codes(result).contains(ErrorCode.AMOUNT_MISMATCH));
    }

    private static List<Stage> stages(List<JournalEntry> journal) {
        return journal.stream().map(JournalEntry::stage).toList();
    }

    private static List<ErrorCode> codes(RunDetails result) {
        return result.errors().stream().map(RunError::code).toList();
    }

    /** Последняя запись журнала на этапе. */
    private static JournalEntry last(List<JournalEntry> journal, Stage stage) {
        return journal.stream().filter(e -> e.stage() == stage).reduce((a, b) -> b).orElseThrow();
    }
}
