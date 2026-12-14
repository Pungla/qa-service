package ru.hackathon.qaservice.persistence;

import ru.hackathon.qaservice.qa.model.Project;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProjectRepository {

    public List<Project> findAll(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id, name, description FROM project ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            List<Project> projects = new ArrayList<>();
            while (rs.next()) {
                projects.add(map(rs));
            }
            return projects;
        }
    }

    public Optional<Project> findById(Connection connection, String id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id, name, description FROM project WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private static Project map(ResultSet rs) throws SQLException {
        return new Project(rs.getString("id"), rs.getString("name"), rs.getString("description"));
    }
}
