package ru.hackathon.qaservice.persistence;

import ru.hackathon.qaservice.emulator.EmulationSettings;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.qa.model.Expected;
import ru.hackathon.qaservice.qa.model.Scenario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ScenarioRepository {

    private static final String SELECT = "SELECT id, project_id, name, description, survey_status, reward_eligible, "
            + "failure_type, failure_value, expected_survey_status, expected_status, expected_amount FROM scenario ";

    public List<Scenario> findByProject(Connection connection, String projectId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + "WHERE project_id = ? ORDER BY id")) {
            ps.setString(1, projectId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Scenario> scenarios = new ArrayList<>();
                while (rs.next()) {
                    scenarios.add(map(rs));
                }
                return scenarios;
            }
        }
    }

    public Optional<Scenario> findById(Connection connection, String id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT + "WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private static Scenario map(ResultSet rs) throws SQLException {
        EmulationSettings settings = new EmulationSettings(
                rs.getString("survey_status"),
                rs.getBoolean("reward_eligible"),
                FailureType.valueOf(rs.getString("failure_type")),
                rs.getString("failure_value"));
        Expected expected = new Expected(
                rs.getString("expected_survey_status"),
                rs.getString("expected_status"),
                rs.getInt("expected_amount"));
        return new Scenario(rs.getString("id"), rs.getString("project_id"), rs.getString("name"),
                rs.getString("description"), settings, expected);
    }
}
