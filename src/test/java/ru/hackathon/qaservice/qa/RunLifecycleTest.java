package ru.hackathon.qaservice.qa;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.hackathon.qaservice.TestEnv;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.ProjectError;
import ru.hackathon.qaservice.qa.model.ProjectSummary;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunDetails;
import ru.hackathon.qaservice.qa.model.RunListItem;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.ScenarioStats;
import ru.hackathon.qaservice.qa.model.Stage;

import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Повторные действия, история, сводка и обработка некорректных запросов.
 */
class RunLifecycleTest {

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
    void finishedRunCannotBeExecutedAgain() {
        RunDetails result = env.createAndExecute("S1");
        String id = result.run().id();
        List<JournalEntry> journalBefore = env.qa.getJournal(id).entries();

        ConflictException e = assertThrows(ConflictException.class, () -> env.qa.executeRun(id));

        assertEquals("RUN_ALREADY_EXECUTED", e.code());
        assertEquals(journalBefore, env.qa.getJournal(id).entries());
        assertEquals(RunStatus.SUCCESS, env.qa.getRun(id).run().status());
    }

    @Test
    void repeatCreatesNewRunAndKeepsHistory() {
        RunDetails first = env.createAndExecute("S3");
        String firstId = first.run().id();
        List<JournalEntry> firstJournal = env.qa.getJournal(firstId).entries();

        RunDetails repeat = env.qa.repeatRun(firstId);

        assertNotEquals(firstId, repeat.run().id());
        assertEquals(firstId, repeat.run().repeatedFrom());
        assertEquals(first.run().settings(), repeat.run().settings());
        assertEquals(first.run().expected(), repeat.run().expected());
        // тот же сбой воспроизводится снова
        assertEquals(RunStatus.ERROR, repeat.run().status());
        assertEquals(Stage.RESULT_RETURN, repeat.run().errorStage());
        // а первый запуск не тронут
        assertEquals(firstJournal, env.qa.getJournal(firstId).entries());
        assertEquals(first.run(), env.qa.getRun(firstId).run());
        assertEquals(2, env.qa.getHistory("P1").size());
    }

    @Test
    void repeatKeepsChangedExpectedValues() {
        QaRun run = env.qa.createRun(new CreateRunCommand("P1", "S1", "PR1", null, 200)).run();
        env.qa.executeRun(run.id());

        RunDetails repeat = env.qa.repeatRun(run.id());

        assertEquals(200, repeat.run().expected().amount());
        assertEquals(RunStatus.ERROR, repeat.run().status());
    }

    @Test
    void pendingRunCannotBeRepeated() {
        String id = env.create("S1").run().id();

        ConflictException e = assertThrows(ConflictException.class, () -> env.qa.repeatRun(id));

        assertEquals("RUN_NOT_FINISHED", e.code());
    }

    @Test
    void summaryCountsRunsByStatus() {
        env.createAndExecute("S1");
        env.createAndExecute("S2");
        env.createAndExecute("S3");
        env.createAndExecute("S5B");
        env.create("S1");

        ProjectSummary summary = env.qa.getSummary("P1");

        assertEquals(5, summary.total());
        assertEquals(2, summary.success());
        assertEquals(2, summary.error());
        assertEquals(1, summary.pending());
        assertEquals(List.of(Stage.RESULT_RETURN, Stage.REWARD),
                summary.errors().stream().map(ProjectError::stage).sorted().toList());
        ScenarioStats s1 = summary.byScenario().stream().filter(s -> s.scenarioId().equals("S1")).findFirst().orElseThrow();
        assertEquals(2, s1.total());
        assertEquals(1, s1.success());
        assertEquals(1, s1.pending());
    }

    @Test
    void historyContainsAllRunsOfProject() {
        env.createAndExecute("S1");
        env.createAndExecute("S4");
        env.create("S2");

        List<RunListItem> history = env.qa.getHistory("P1");

        assertEquals(3, history.size());
        RunListItem s4 = history.stream().filter(i -> i.run().scenarioId().equals("S4")).findFirst().orElseThrow();
        assertEquals(RunStatus.ERROR, s4.run().status());
        assertEquals(1, s4.errorCount());
        assertEquals("Ошибка передачи параметров", s4.scenarioName());
    }

    @Test
    void invalidInputIsRejected() {
        assertCode("PROJECT_NOT_FOUND", NotFoundException.class, new CreateRunCommand("P9", "S1", "PR1", null, null));
        assertCode("SCENARIO_NOT_FOUND", NotFoundException.class, new CreateRunCommand("P1", "S9", "PR1", null, null));
        assertCode("PROFILE_NOT_FOUND", NotFoundException.class, new CreateRunCommand("P1", "S1", "PR9", null, null));
        assertCode("VALIDATION_ERROR", ValidationException.class, new CreateRunCommand(null, "S1", "PR1", null, null));
        assertCode("VALIDATION_ERROR", ValidationException.class, new CreateRunCommand("P1", " ", "PR1", null, null));
        assertCode("VALIDATION_ERROR", ValidationException.class, new CreateRunCommand("P1", "S1", "PR1", "paid", null));
        assertCode("VALIDATION_ERROR", ValidationException.class, new CreateRunCommand("P1", "S1", "PR1", null, -5));

        // ничего из этого не создало запусков
        assertTrue(env.qa.getHistory("P1").isEmpty());
    }

    @Test
    void scenarioMustBelongToProject() {
        env.database.inTransaction(c -> {
            try (Statement st = c.createStatement()) {
                st.execute("INSERT INTO project (id, name) VALUES ('P2', 'Второй проект')");
            }
            return null;
        });

        assertCode("SCENARIO_NOT_IN_PROJECT", ValidationException.class, new CreateRunCommand("P2", "S1", "PR1", null, null));
    }

    @Test
    void unknownRunIsNotFound() {
        String id = "00000000-0000-0000-0000-000000000000";

        assertEquals("RUN_NOT_FOUND", assertThrows(NotFoundException.class, () -> env.qa.getRun(id)).code());
        assertEquals("RUN_NOT_FOUND", assertThrows(NotFoundException.class, () -> env.qa.executeRun(id)).code());
        assertEquals("RUN_NOT_FOUND", assertThrows(NotFoundException.class, () -> env.qa.getJournal(id)).code());
        assertEquals("RUN_NOT_FOUND", assertThrows(NotFoundException.class, () -> env.qa.repeatRun(id)).code());
        assertEquals("PROJECT_NOT_FOUND", assertThrows(NotFoundException.class, () -> env.qa.getSummary("P9")).code());
    }

    @Test
    void parallelExecuteRunsOnlyOnce() throws Exception {
        String id = env.create("S1").run().id();
        CountDownLatch start = new CountDownLatch(1);
        Callable<RunDetails> task = () -> {
            start.await();
            return env.qa.executeRun(id);
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Throwable> failures = new ArrayList<>();
        int succeeded = 0;
        try {
            Future<RunDetails> a = pool.submit(task);
            Future<RunDetails> b = pool.submit(task);
            start.countDown();
            for (Future<RunDetails> future : List.of(a, b)) {
                try {
                    future.get();
                    succeeded++;
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, succeeded);
        assertEquals(1, failures.size());
        assertInstanceOf(ConflictException.class, failures.get(0));
        long results = env.qa.getJournal(id).entries().stream()
                .filter(e -> e.stage() == Stage.RESULT && e.result() == CheckResult.OK).count();
        assertEquals(1, results);
    }

    private void assertCode(String code, Class<? extends QaException> type, CreateRunCommand command) {
        QaException e = assertThrows(type, () -> env.qa.createRun(command));
        assertEquals(code, e.code());
    }
}
