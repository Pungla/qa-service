package ru.hackathon.qaservice;

import io.javalin.Javalin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.hackathon.qaservice.api.ApiServer;
import ru.hackathon.qaservice.emulator.surveystudio.SurveyStudioEmulator;
import ru.hackathon.qaservice.emulator.tetotvet.TetOtvetEmulator;
import ru.hackathon.qaservice.persistence.Database;
import ru.hackathon.qaservice.persistence.DbInitializer;
import ru.hackathon.qaservice.qa.QaService;

import java.time.Clock;

/**
 * Сборка приложения: БД, эмуляторы, QA-сервис и HTTP-сервер.
 * Используется и в Main, и в тестах.
 */
public final class QaApplication implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(QaApplication.class);

    private final Database database;
    private final TetOtvetEmulator tetOtvet;
    private final QaService qaService;
    private final Javalin server;

    private QaApplication(Database database, TetOtvetEmulator tetOtvet, QaService qaService, Javalin server) {
        this.database = database;
        this.tetOtvet = tetOtvet;
        this.qaService = qaService;
        this.server = server;
    }

    public static QaApplication start(AppConfig config) {
        log.info("Starting QA service: {}", config);
        Database database = new Database(config.dbUrl(), config.dbUser(), config.dbPassword(), config.dbPoolSize());
        TetOtvetEmulator tetOtvet = null;
        try {
            new DbInitializer(database).init(config.seedEnabled());

            Clock clock = Clock.systemDefaultZone();
            SurveyStudioEmulator surveyStudio = new SurveyStudioEmulator(clock);
            tetOtvet = new TetOtvetEmulator(surveyStudio, config.emulatorTimeoutMs(), clock);
            QaService qaService = new QaService(database, tetOtvet, clock);

            Javalin server = ApiServer.create(qaService).start(config.serverPort());
            log.info("QA service is running: http://localhost:{}", server.port());
            return new QaApplication(database, tetOtvet, qaService, server);
        } catch (RuntimeException e) {
            if (tetOtvet != null) {
                tetOtvet.close();
            }
            database.close();
            throw e;
        }
    }

    public int port() {
        return server.port();
    }

    public QaService qaService() {
        return qaService;
    }

    @Override
    public void close() {
        server.stop();
        tetOtvet.close();
        database.close();
        log.info("QA service stopped");
    }
}
