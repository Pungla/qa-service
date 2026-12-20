package ru.hackathon.qaservice.qa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import ru.hackathon.qaservice.emulator.EmulationSettings;
import ru.hackathon.qaservice.emulator.EmulatorEvent;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.emulator.InterviewRequest;
import ru.hackathon.qaservice.emulator.Source;
import ru.hackathon.qaservice.emulator.TetOtvetSystem;
import ru.hackathon.qaservice.persistence.Database;
import ru.hackathon.qaservice.persistence.JournalRepository;
import ru.hackathon.qaservice.persistence.ProfileRepository;
import ru.hackathon.qaservice.persistence.ProjectRepository;
import ru.hackathon.qaservice.persistence.RunErrorRepository;
import ru.hackathon.qaservice.persistence.RunRepository;
import ru.hackathon.qaservice.persistence.ScenarioRepository;
import ru.hackathon.qaservice.qa.model.Actual;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.JournalView;
import ru.hackathon.qaservice.qa.model.Project;
import ru.hackathon.qaservice.qa.model.ProjectSummary;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunDetails;
import ru.hackathon.qaservice.qa.model.RunListItem;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.Scenario;
import ru.hackathon.qaservice.qa.model.Stage;
import ru.hackathon.qaservice.qa.model.TestProfile;

/**
 * Основная логика QA-сервиса: создание, выполнение и повтор запусков, журнал, история и сводка.
 */
public class QaService {

    private static final Logger log = LoggerFactory.getLogger(QaService.class);

    /**
     * Итоговые статусы учебной модели, других ожидать нет смысла.
     */
    private static final Set<String> KNOWN_STATUSES = Set.of("rewarded", "no_reward");
    private static final int MAX_AMOUNT = 1_000_000;

    private final Database db;
    private final TetOtvetSystem tetOtvet;
    private final ChainChecker checker;
    private final Clock clock;

    private final ProjectRepository projects = new ProjectRepository();
    private final ScenarioRepository scenarios = new ScenarioRepository();
    private final ProfileRepository profiles = new ProfileRepository();
    private final RunRepository runs = new RunRepository();
    private final JournalRepository journal = new JournalRepository();
    private final RunErrorRepository runErrors = new RunErrorRepository();

    public QaService(Database db, TetOtvetSystem tetOtvet, Clock clock) {
        this.db = db;
        this.tetOtvet = tetOtvet;
        this.clock = clock;
        this.checker = new ChainChecker(clock);
    }

    // ---------- справочники ----------

    public List<Project> listProjects() {
        return db.withConnection(projects::findAll);
    }

    public List<Scenario> listScenarios(String projectId) {
        return db.withConnection(c -> {
            requireProject(c, projectId);
            return scenarios.findByProject(c, projectId);
        });
    }

    public List<TestProfile> listProfiles() {
        return db.withConnection(profiles::findAll);
    }

    // ---------- запуски ----------

    /**
     * Создаёт запуск в статусе PENDING. Настройки сценария копируются в запуск, ожидаемые статус и сумму можно передать явно, иначе берутся из
     * сценария.
     */
    public RunDetails createRun(CreateRunCommand command) {
        validate(command);
        return db.inTransaction(c -> {
            requireProject(c, command.projectId());
            Scenario scenario = scenarios.findById(c, command.scenarioId())
                .orElseThrow(() -> new NotFoundException("SCENARIO_NOT_FOUND",
                    "Сценарий " + command.scenarioId() + " не найден"));
            if (!scenario.projectId().equals(command.projectId())) {
                throw new ValidationException("SCENARIO_NOT_IN_PROJECT",
                    "Сценарий " + scenario.id() + " не относится к проекту " + command.projectId());
            }
            profiles.findById(c, command.profileId())
                .orElseThrow(() -> new NotFoundException("PROFILE_NOT_FOUND",
                    "Тестовый профиль " + command.profileId() + " не найден"));

            Expected expected = new Expected(
                scenario.expected().surveyStatus(),
                command.expectedStatus() != null
                    ? command.expectedStatus()
                    : scenario.expected().status(),
                command.expectedAmount() != null
                    ? command.expectedAmount()
                    : scenario.expected().amount());

            QaRun run = new QaRun(UUID.randomUUID().toString(), command.projectId(), scenario.id(),
                command.profileId(), null, RunStatus.PENDING, scenario.settings(), expected, Actual.EMPTY,
                null, now(), null);
            runs.insert(c, run);
            journal.insertAll(c, run.id(), 1, List.of(createdEntry(run, scenario.name())));
            log.info("Run {} created for scenario {}", run.id(), scenario.id());
            return new RunDetails(run, scenario.name(), List.of());
        });
    }

    /**
     * Выполняет запуск синхронно: эмуляторы проходят цепочку, QA-сервис сравнивает события с ожидаемыми значениями и сохраняет журнал, ошибки и итог
     * в одной транзакции. Запуск выполняется один раз, повторный вызов для завершённого запуска отклоняется.
     */
    public RunDetails executeRun(String runId) {
        return db.inTransaction(c -> {
            QaRun run = runs.findByIdForUpdate(c, runId).orElseThrow(() -> runNotFound(runId));
            if (run.status() != RunStatus.PENDING) {
                throw new ConflictException("RUN_ALREADY_EXECUTED", "Запуск " + runId + " уже выполнен (статус "
                    + run.status() + "), повторно выполнить его нельзя. Для новой проверки используйте "
                    + "POST /api/runs/" + runId + "/repeat");
            }
            log.info("Executing run {} (scenario {})", runId, run.scenarioId());

            List<EmulatorEvent> events;
            String emulatorFailure = null;
            try {
                events = tetOtvet.runInterview(
                    new InterviewRequest(run.projectId(), run.id(), run.profileId(), run.settings()));
            } catch (RuntimeException e) {
                // упавший эмулятор - тоже результат проверки, а не повод терять запуск
                log.warn("Emulator call failed for run {}", runId, e);
                events = List.of();
                emulatorFailure = e.getMessage() != null
                    ? e.getMessage()
                    : e.getClass().getSimpleName();
            }

            CheckReport report = checker.check(run, events, emulatorFailure);
            OffsetDateTime finishedAt = now();
            if (!runs.saveResult(c, runId, report.status(), report.actual(), report.errorStage(), finishedAt)) {
                // кто-то успел выполнить запуск параллельно - откатываем свою попытку целиком
                throw new ConflictException("RUN_ALREADY_EXECUTED", "Запуск " + runId + " уже выполнен параллельным запросом");
            }
            journal.insertAll(c, runId, journal.nextSeq(c, runId), report.entries());
            runErrors.insertAll(c, runId, report.errors());
            log.info("Run {} finished with status {}", runId, report.status());

            QaRun finished = run.finished(report.status(), report.actual(), report.errorStage(), finishedAt);
            return new RunDetails(finished, scenarioName(c, run.scenarioId()), report.errors());
        });
    }

    /**
     * Повтор проверки: новый запуск с новым QA_Run_ID и настройками исходного запуска. Исходный запуск, его журнал и итог не меняются.
     */
    public RunDetails repeatRun(String sourceRunId) {
        QaRun copy = db.inTransaction(c -> {
            QaRun source = runs.findById(c, sourceRunId).orElseThrow(() -> runNotFound(sourceRunId));
            if (source.status() == RunStatus.PENDING) {
                throw new ConflictException("RUN_NOT_FINISHED", "Запуск " + sourceRunId
                    + " ещё не выполнен, повторять нечего. Выполните его: POST /api/runs/" + sourceRunId + "/execute");
            }
            QaRun run = new QaRun(UUID.randomUUID().toString(), source.projectId(), source.scenarioId(),
                source.profileId(), source.id(), RunStatus.PENDING, source.settings(), source.expected(),
                Actual.EMPTY, null, now(), null);
            runs.insert(c, run);
            journal.insertAll(c, run.id(), 1, List.of(createdEntry(run, scenarioName(c, run.scenarioId()))));
            log.info("Run {} created as repeat of {}", run.id(), source.id());
            return run;
        });
        return executeRun(copy.id());
    }

    public RunDetails getRun(String runId) {
        return db.readSnapshot(c -> {
            QaRun run = runs.findById(c, runId).orElseThrow(() -> runNotFound(runId));
            return new RunDetails(run, scenarioName(c, run.scenarioId()), runErrors.findByRun(c, runId));
        });
    }

    public JournalView getJournal(String runId) {
        return db.readSnapshot(c -> {
            QaRun run = runs.findById(c, runId).orElseThrow(() -> runNotFound(runId));
            return new JournalView(run, scenarioName(c, run.scenarioId()), journal.findByRun(c, runId));
        });
    }

    // ---------- история и сводка ----------

    public List<RunListItem> getHistory(String projectId) {
        return db.withConnection(c -> {
            requireProject(c, projectId);
            return runs.findByProject(c, projectId);
        });
    }

    public ProjectSummary getSummary(String projectId) {
        return db.readSnapshot(c -> {
            Project project = requireProject(c, projectId);
            Map<RunStatus, Integer> counts = runs.countByStatus(c, projectId);
            int success = counts.getOrDefault(RunStatus.SUCCESS, 0);
            int error = counts.getOrDefault(RunStatus.ERROR, 0);
            int pending = counts.getOrDefault(RunStatus.PENDING, 0);
            return new ProjectSummary(project, success + error + pending, success, error, pending,
                runs.statsByScenario(c, projectId), runErrors.findByProject(c, projectId));
        });
    }

    // ---------- вспомогательное ----------

    private static void validate(CreateRunCommand command) {
        if (command == null) {
            throw new ValidationException("VALIDATION_ERROR", "Пустой запрос");
        }
        requireText(command.projectId(), "projectId");
        requireText(command.scenarioId(), "scenarioId");
        requireText(command.profileId(), "profileId");
        if (command.expectedStatus() != null && !KNOWN_STATUSES.contains(command.expectedStatus())) {
            throw new ValidationException("VALIDATION_ERROR",
                "expectedStatus должен быть rewarded или no_reward, получено: " + command.expectedStatus());
        }
        if (command.expectedAmount() != null && (command.expectedAmount() < 0 || command.expectedAmount() > MAX_AMOUNT)) {
            throw new ValidationException("VALIDATION_ERROR",
                "expectedAmount должен быть от 0 до " + MAX_AMOUNT + ", получено: " + command.expectedAmount());
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("VALIDATION_ERROR", "Не заполнено обязательное поле " + field);
        }
    }

    private Project requireProject(Connection c, String projectId) throws SQLException {
        return projects.findById(c, projectId)
            .orElseThrow(() -> new NotFoundException("PROJECT_NOT_FOUND", "Проект " + projectId + " не найден"));
    }

    private String scenarioName(Connection c, String scenarioId) throws SQLException {
        return scenarios.findById(c, scenarioId).map(Scenario::name).orElse(scenarioId);
    }

    private static NotFoundException runNotFound(String runId) {
        return new NotFoundException("RUN_NOT_FOUND", "Запуск с QA_Run_ID=" + runId + " не найден");
    }

    /**
     * Первая запись журнала: запуск создан, настройки и ожидаемые значения сохранены.
     */
    private static JournalEntry createdEntry(QaRun run, String scenarioName) {
        EmulationSettings settings = run.settings();
        String failure = settings.failureType() == FailureType.NONE
            ? "нет"
            : settings.failureType().name() + (settings.failureValue() != null
                ? " (" + settings.failureValue() + ")"
                : "");
        String actual = "Запуск создан: сценарий " + run.scenarioId() + " \"" + scenarioName + "\", профиль "
            + run.profileId() + ", сбой: " + failure
            + (run.repeatedFrom() != null
            ? ", повтор запуска " + run.repeatedFrom()
            : "");
        String expected = "Ожидается: survey_status=" + run.expected().surveyStatus() + ", status="
            + run.expected().status() + ", amount=" + run.expected().amount();
        return new JournalEntry(0, run.createdAt(), Stage.RUN_CREATED, Source.QA_SERVICE, null, run.projectId(),
            run.id(), null, null, expected, actual, CheckResult.INFO, null, null);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }
}
