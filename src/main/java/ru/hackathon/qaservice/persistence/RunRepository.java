package ru.hackathon.qaservice.persistence;

import ru.hackathon.qaservice.emulator.EmulationSettings;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.qa.model.Actual;
import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.QaRun;
import ru.hackathon.qaservice.qa.model.RunListItem;
import ru.hackathon.qaservice.qa.model.RunStatus;
import ru.hackathon.qaservice.qa.model.ScenarioStats;
import ru.hackathon.qaservice.qa.model.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RunRepository {

    private static final String COLUMNS = "id, project_id, scenario_id, profile_id, repeated_from, status, "
            + "survey_status, reward_eligible, failure_type, failure_value, "
            + "expected_survey_status, expected_status, expected_amount, "
            + "interview_uuid, iv_id, actual_survey_status, actual_status, actual_amount, error_stage, "
            + "created_at, finished_at";

    public void insert(Connection connection, QaRun run) throws SQLException {
        String sql = "INSERT INTO qa_run (id, project_id, scenario_id, profile_id, repeated_from, status, "
                + "survey_status, reward_eligible, failure_type, failure_value, "
                + "expected_survey_status, expected_status, expected_amount, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, run.id());
            ps.setString(2, run.projectId());
            ps.setString(3, run.scenarioId());
            ps.setString(4, run.profileId());
            ps.setString(5, run.repeatedFrom());
            ps.setString(6, run.status().name());
            ps.setString(7, run.settings().surveyStatus());
            ps.setBoolean(8, run.settings().rewardEligible());
            ps.setString(9, run.settings().failureType().name());
            ps.setString(10, run.settings().failureValue());
            ps.setString(11, run.expected().surveyStatus());
            ps.setString(12, run.expected().status());
            ps.setInt(13, run.expected().amount());
            Jdbc.setTime(ps, 14, run.createdAt());
            ps.executeUpdate();
        }
    }

    public Optional<QaRun> findById(Connection connection, String id) throws SQLException {
        return findOne(connection, "SELECT " + COLUMNS + " FROM qa_run WHERE id = ?", id);
    }

    /** Чтение с блокировкой строки: два одновременных execute одного запуска не пройдут оба. */
    public Optional<QaRun> findByIdForUpdate(Connection connection, String id) throws SQLException {
        return findOne(connection, "SELECT " + COLUMNS + " FROM qa_run WHERE id = ? FOR UPDATE", id);
    }

    /** История запусков проекта, новые сверху. */
    public List<RunListItem> findByProject(Connection connection, String projectId) throws SQLException {
        String sql = "SELECT r.*, s.name AS scenario_name, "
                + "(SELECT COUNT(*) FROM run_error e WHERE e.run_id = r.id) AS error_count "
                + "FROM qa_run r JOIN scenario s ON s.id = r.scenario_id "
                + "WHERE r.project_id = ? ORDER BY r.created_at DESC, r.id";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                List<RunListItem> items = new ArrayList<>();
                while (rs.next()) {
                    items.add(new RunListItem(map(rs), rs.getString("scenario_name"), rs.getInt("error_count")));
                }
                return items;
            }
        }
    }

    /**
     * Сохраняет итог выполнения. Обновляется только запуск в статусе PENDING,
     * так что завершённый запуск переписать нельзя.
     *
     * @return false, если запуск уже не в статусе PENDING
     */
    public boolean saveResult(Connection connection, String id, RunStatus status, Actual actual, Stage errorStage,
                              OffsetDateTime finishedAt) throws SQLException {
        String sql = "UPDATE qa_run SET status = ?, interview_uuid = ?, iv_id = ?, actual_survey_status = ?, "
                + "actual_status = ?, actual_amount = ?, error_stage = ?, finished_at = ? "
                + "WHERE id = ? AND status = 'PENDING'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, actual.interviewUuid());
            ps.setString(3, actual.ivId());
            ps.setString(4, actual.surveyStatus());
            ps.setString(5, actual.status());
            Jdbc.setInt(ps, 6, actual.amount());
            ps.setString(7, Jdbc.name(errorStage));
            Jdbc.setTime(ps, 8, finishedAt);
            ps.setString(9, id);
            return ps.executeUpdate() == 1;
        }
    }

    public Map<RunStatus, Integer> countByStatus(Connection connection, String projectId) throws SQLException {
        String sql = "SELECT status, COUNT(*) AS cnt FROM qa_run WHERE project_id = ? GROUP BY status";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                Map<RunStatus, Integer> counts = new EnumMap<>(RunStatus.class);
                while (rs.next()) {
                    counts.put(RunStatus.valueOf(rs.getString("status")), rs.getInt("cnt"));
                }
                return counts;
            }
        }
    }

    public List<ScenarioStats> statsByScenario(Connection connection, String projectId) throws SQLException {
        String sql = "SELECT r.scenario_id, s.name, COUNT(*) AS total, "
                + "SUM(CASE WHEN r.status = 'SUCCESS' THEN 1 ELSE 0 END) AS success, "
                + "SUM(CASE WHEN r.status = 'ERROR' THEN 1 ELSE 0 END) AS error, "
                + "SUM(CASE WHEN r.status = 'PENDING' THEN 1 ELSE 0 END) AS pending "
                + "FROM qa_run r JOIN scenario s ON s.id = r.scenario_id "
                + "WHERE r.project_id = ? GROUP BY r.scenario_id, s.name ORDER BY r.scenario_id";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                List<ScenarioStats> stats = new ArrayList<>();
                while (rs.next()) {
                    stats.add(new ScenarioStats(rs.getString("scenario_id"), rs.getString("name"), rs.getInt("total"),
                            rs.getInt("success"), rs.getInt("error"), rs.getInt("pending")));
                }
                return stats;
            }
        }
    }

    private Optional<QaRun> findOne(Connection connection, String sql, String id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private static QaRun map(ResultSet rs) throws SQLException {
        EmulationSettings settings = new EmulationSettings(
                rs.getString("survey_status"),
                rs.getBoolean("reward_eligible"),
                FailureType.valueOf(rs.getString("failure_type")),
                rs.getString("failure_value"));
        Expected expected = new Expected(
                rs.getString("expected_survey_status"),
                rs.getString("expected_status"),
                rs.getInt("expected_amount"));
        Actual actual = new Actual(
                rs.getString("interview_uuid"),
                rs.getString("iv_id"),
                rs.getString("actual_survey_status"),
                rs.getString("actual_status"),
                Jdbc.getInt(rs, "actual_amount"));
        return new QaRun(
                rs.getString("id"),
                rs.getString("project_id"),
                rs.getString("scenario_id"),
                rs.getString("profile_id"),
                rs.getString("repeated_from"),
                RunStatus.valueOf(rs.getString("status")),
                settings,
                expected,
                actual,
                Jdbc.getEnum(rs, "error_stage", Stage.class),
                Jdbc.getTime(rs, "created_at"),
                Jdbc.getTime(rs, "finished_at"));
    }
}
