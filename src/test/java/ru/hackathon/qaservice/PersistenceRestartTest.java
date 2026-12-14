package ru.hackathon.qaservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.hackathon.qaservice.qa.QaService;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.ProjectSummary;
import ru.hackathon.qaservice.qa.model.RunStatus;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Сохранность данных: приложение останавливается и поднимается заново на той же БД (файловая H2).
 * С PostgreSQL то же самое проверяли руками, см. docs/testing.md.
 */
class PersistenceRestartTest {

    @TempDir
    Path tempDir;

    @Test
    void dataSurvivesRestart() {
        String url = "jdbc:h2:file:" + tempDir.resolve("qa").toAbsolutePath().toString().replace('\\', '/')
                + TestEnv.h2Options();
        String successId;
        String errorId;
        String pendingId;
        List<JournalEntry> journalBefore;
        ProjectSummary summaryBefore;

        try (QaApplication app = QaApplication.start(TestEnv.config(url))) {
            QaService qa = app.qaService();
            successId = qa.executeRun(qa.createRun(TestEnv.command("S1")).run().id()).run().id();
            errorId = qa.executeRun(qa.createRun(TestEnv.command("S3")).run().id()).run().id();
            pendingId = qa.createRun(TestEnv.command("S2")).run().id();
            journalBefore = qa.getJournal(errorId).entries();
            summaryBefore = qa.getSummary("P1");
        }

        try (QaApplication app = QaApplication.start(TestEnv.config(url))) {
            QaService qa = app.qaService();
            assertEquals(RunStatus.SUCCESS, qa.getRun(successId).run().status());
            assertEquals(RunStatus.ERROR, qa.getRun(errorId).run().status());
            assertEquals(RunStatus.PENDING, qa.getRun(pendingId).run().status());
            assertEquals(journalBefore, qa.getJournal(errorId).entries());
            assertEquals(summaryBefore, qa.getSummary("P1"));
            // seed при втором старте ничего не задублировал
            assertEquals(8, qa.listScenarios("P1").size());
            // незавершённый запуск можно выполнить и после перезапуска
            assertEquals(RunStatus.SUCCESS, qa.executeRun(pendingId).run().status());
        }
    }
}
