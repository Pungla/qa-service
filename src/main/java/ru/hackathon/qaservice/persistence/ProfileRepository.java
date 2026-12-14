package ru.hackathon.qaservice.persistence;

import ru.hackathon.qaservice.qa.model.TestProfile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProfileRepository {

    public List<TestProfile> findAll(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id, name, description FROM test_profile ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            List<TestProfile> profiles = new ArrayList<>();
            while (rs.next()) {
                profiles.add(map(rs));
            }
            return profiles;
        }
    }

    public Optional<TestProfile> findById(Connection connection, String id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id, name, description FROM test_profile WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    private static TestProfile map(ResultSet rs) throws SQLException {
        return new TestProfile(rs.getString("id"), rs.getString("name"), rs.getString("description"));
    }
}
