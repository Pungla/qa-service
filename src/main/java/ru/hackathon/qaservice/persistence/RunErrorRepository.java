package ru.hackathon.qaservice.persistence;

import ru.hackathon.qaservice.qa.model.ErrorCode;
import ru.hackathon.qaservice.qa.model.ProjectError;
import ru.hackathon.qaservice.qa.model.RunError;
import ru.hackathon.qaservice.qa.model.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class RunErrorRepository {

    public void insertAll(Connection connection, String runId, List<RunError> errors) throws SQLException {
        if (errors.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO run_error (run_id, seq, stage, code, message, expected, actual, detected_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (RunError error : errors) {
                ps.setString(1, runId);
                ps.setInt(2, error.seq());
                ps.setString(3, error.stage().name());
                ps.setString(4, error.code().name());
                ps.setString(5, error.message());
                ps.setString(6, error.expected());
                ps.setString(7, error.actual());
                Jdbc.setTime(ps, 8, error.detectedAt());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<RunError> findByRun(Connection connection, String runId) throws SQLException {
        String sql = "SELECT seq, stage, code, message, expected, actual, detected_at FROM run_error "
                + "WHERE run_id = ? ORDER BY seq";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                List<RunError> errors = new ArrayList<>();
                while (rs.next()) {
                    errors.add(new RunError(rs.getInt("seq"), Stage.valueOf(rs.getString("stage")),
                            ErrorCode.valueOf(rs.getString("code")), rs.getString("message"),
                            rs.getString("expected"), rs.getString("actual"), Jdbc.getTime(rs, "detected_at")));
                }
                return errors;
            }
        }
    }

    /** Все ошибки по проекту с указанием запуска и этапа - для сводки. */
    public List<ProjectError> findByProject(Connection connection, String projectId) throws SQLException {
        String sql = "SELECT e.run_id, r.scenario_id, e.stage, e.code, e.message, e.expected, e.actual, e.detected_at "
                + "FROM run_error e JOIN qa_run r ON r.id = e.run_id "
                + "WHERE r.project_id = ? ORDER BY r.created_at, e.run_id, e.seq";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                List<ProjectError> errors = new ArrayList<>();
                while (rs.next()) {
                    errors.add(new ProjectError(rs.getString("run_id"), rs.getString("scenario_id"),
                            Stage.valueOf(rs.getString("stage")), ErrorCode.valueOf(rs.getString("code")),
                            rs.getString("message"), rs.getString("expected"), rs.getString("actual"),
                            Jdbc.getTime(rs, "detected_at")));
                }
                return errors;
            }
        }
    }
}
