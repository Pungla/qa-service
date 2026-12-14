package ru.hackathon.qaservice.qa;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.hackathon.qaservice.TestEnv;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.ErrorCode;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.RunDetails;
import ru.hackathon.qaservice.qa.model.RunError;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.Stage;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Дополнительное задание: нет ответа эмулятора (S6) и повторная передача события (S7).
 */
class AdditionalScenariosTest {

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
    void scenario6NoResponseFromSurveyStudio() {
        long started = System.nanoTime();
        RunDetails result = env.createAndExecute("S6");
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        // запуск не висит в «Ожидает проверки», а завершается с ошибкой
        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(Stage.SURVEY_START, result.run().errorStage());
        assertEquals(List.of(ErrorCode.NO_RESPONSE), codes(result));
        assertTrue(elapsedMs >= TestEnv.TIMEOUT_MS);

        List<JournalEntry> journal = env.journal(result);
        JournalEntry noResponse = journal.stream()
                .filter(e -> e.eventType() == EventType.SURVEY_NO_RESPONSE).findFirst().orElseThrow();
        assertEquals(CheckResult.INFO, noResponse.result());
        // InterviewUUID успел создаться, а ivId - нет
        assertEquals(CheckResult.OK, journal.get(1).result());
        assertTrue(result.run().actual().interviewUuid() != null && result.run().actual().ivId() == null);
        assertEquals(CheckResult.SKIPPED, journal.stream().filter(e -> e.stage() == Stage.REWARD).findFirst().orElseThrow().result());
    }

    @Test
    void scenario6RepeatGivesSameError() {
        RunDetails first = env.createAndExecute("S6");

        RunDetails repeat = env.qa.repeatRun(first.run().id());

        assertEquals(RunStatus.ERROR, repeat.run().status());
        assertEquals(List.of(ErrorCode.NO_RESPONSE), codes(repeat));
    }

    @Test
    void scenario7DuplicateReturnEvent() {
        RunDetails result = env.createAndExecute("S7");

        assertEquals(RunStatus.ERROR, result.run().status());
        assertEquals(List.of(ErrorCode.DUPLICATE_EVENT), codes(result));
        assertEquals(Stage.RESULT_RETURN, result.run().errorStage());
        // вознаграждение начислено один раз и с верной суммой
        assertEquals("rewarded", result.run().actual().status());
        assertEquals(100, result.run().actual().amount());

        List<JournalEntry> journal = env.journal(result);
        List<JournalEntry> sent = journal.stream().filter(e -> e.eventType() == EventType.RESULT_SENT
                && e.stage() == Stage.RESULT_RETURN).toList();
        assertEquals(2, sent.size());
        assertEquals(CheckResult.OK, sent.get(0).result());
        assertEquals(CheckResult.MISMATCH, sent.get(1).result());
        JournalEntry duplicate = journal.stream()
                .filter(e -> e.eventType() == EventType.RESULT_DUPLICATE).findFirst().orElseThrow();
        assertEquals(CheckResult.OK, duplicate.result());
        // повтор записан в журнале после основной цепочки, то есть в порядке возникновения
        assertTrue(journal.indexOf(duplicate) > journal.indexOf(sent.get(1)));
    }

    private static List<ErrorCode> codes(RunDetails result) {
        return result.errors().stream().map(RunError::code).toList();
    }
}
