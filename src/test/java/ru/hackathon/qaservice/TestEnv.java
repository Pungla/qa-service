package ru.hackathon.qaservice;

import ru.hackathon.qaservice.emulator.surveystudio.SurveyStudioEmulator;
import ru.hackathon.qaservice.emulator.tetotvet.TetOtvetEmulator;
import ru.hackathon.qaservice.persistence.Database;
import ru.hackathon.qaservice.persistence.DbInitializer;
import ru.hackathon.qaservice.qa.CreateRunCommand;
import ru.hackathon.qaservice.qa.QaService;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.RunDetails;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Окружение для тестов: отдельная БД H2 (режим PostgreSQL) с теми же схемой и seed, что и в приложении.
 */
public final class TestEnv implements AutoCloseable {

    /** Тайм-аут ожидания Survey Studio в тестах маленький, чтобы сценарий S6 не тормозил прогон. */
    public static final long TIMEOUT_MS = 300;

    public final Database database;
    public final TetOtvetEmulator tetOtvet;
    public final QaService qa;

    private TestEnv(Database database, TetOtvetEmulator tetOtvet, QaService qa) {
        this.database = database;
        this.tetOtvet = tetOtvet;
        this.qa = qa;
    }

    public static TestEnv create() {
        Database database = new Database(memoryUrl(), "sa", "", 4);
        new DbInitializer(database).init(true);
        Clock clock = Clock.systemDefaultZone();
        TetOtvetEmulator tetOtvet = new TetOtvetEmulator(new SurveyStudioEmulator(clock), TIMEOUT_MS, clock);
        return new TestEnv(database, tetOtvet, new QaService(database, tetOtvet, clock));
    }

    /** Новая пустая БД в памяти на каждый вызов. */
    public static String memoryUrl() {
        return "jdbc:h2:mem:qa_" + UUID.randomUUID().toString().replace("-", "") + h2Options() + ";DB_CLOSE_DELAY=-1";
    }

    public static String h2Options() {
        return ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;LOCK_TIMEOUT=10000";
    }

    /** Настройки приложения для тестов: случайный свободный порт и H2. */
    public static AppConfig config(String dbUrl) {
        return new AppConfig(0, dbUrl, "sa", "", 4, true, TIMEOUT_MS);
    }

    public static CreateRunCommand command(String scenarioId) {
        return new CreateRunCommand("P1", scenarioId, "PR1", null, null);
    }

    public RunDetails create(String scenarioId) {
        return qa.createRun(command(scenarioId));
    }

    public RunDetails createAndExecute(String scenarioId) {
        return qa.executeRun(create(scenarioId).run().id());
    }

    public List<JournalEntry> journal(RunDetails details) {
        return qa.getJournal(details.run().id()).entries();
    }

    @Override
    public void close() {
        tetOtvet.close();
        database.close();
    }
}
