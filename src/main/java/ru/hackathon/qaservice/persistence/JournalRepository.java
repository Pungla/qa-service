package ru.hackathon.qaservice.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.hackathon.qaservice.Json;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.Source;
import ru.hackathon.qaservice.qa.model.CheckResult;
import ru.hackathon.qaservice.qa.model.JournalEntry;
import ru.hackathon.qaservice.qa.model.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Журнал запуска. Записи только добавляются, существующие не меняются.
 */
public class JournalRepository {

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper mapper = Json.mapper();

    /** Следующий номер записи в журнале запуска. */
    public int nextSeq(Connection connection, String runId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COALESCE(MAX(seq), 0) + 1 FROM journal_entry WHERE run_id = ?")) {
            ps.setString(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void insertAll(Connection connection, String runId, int firstSeq, List<JournalEntry> entries) throws SQLException {
        String sql = "INSERT INTO journal_entry (run_id, seq, event_time, stage, source, event_type, project_id, "
                + "interview_uuid, iv_id, expected, actual, result, error_text, data_json) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            int seq = firstSeq;
            for (JournalEntry entry : entries) {
                ps.setString(1, runId);
                ps.setInt(2, seq++);
                Jdbc.setTime(ps, 3, entry.time());
                ps.setString(4, entry.stage().name());
                ps.setString(5, entry.source().name());
                ps.setString(6, Jdbc.name(entry.eventType()));
                ps.setString(7, entry.projectId());
                ps.setString(8, entry.interviewUuid());
                ps.setString(9, entry.ivId());
                ps.setString(10, entry.expected());
                ps.setString(11, entry.actual());
                ps.setString(12, entry.result().name());
                ps.setString(13, entry.error());
                ps.setString(14, toJson(entry.data()));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<JournalEntry> findByRun(Connection connection, String runId) throws SQLException {
        String sql = "SELECT seq, event_time, stage, source, event_type, project_id, interview_uuid, iv_id, "
                + "expected, actual, result, error_text, data_json FROM journal_entry WHERE run_id = ? ORDER BY seq";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                List<JournalEntry> entries = new ArrayList<>();
                while (rs.next()) {
                    entries.add(new JournalEntry(
                            rs.getInt("seq"),
                            Jdbc.getTime(rs, "event_time"),
                            Stage.valueOf(rs.getString("stage")),
                            Source.valueOf(rs.getString("source")),
                            Jdbc.getEnum(rs, "event_type", EventType.class),
                            rs.getString("project_id"),
                            runId,
                            rs.getString("interview_uuid"),
                            rs.getString("iv_id"),
                            rs.getString("expected"),
                            rs.getString("actual"),
                            CheckResult.valueOf(rs.getString("result")),
                            rs.getString("error_text"),
                            fromJson(rs.getString("data_json"))));
                }
                return entries;
            }
        }
    }

    private String toJson(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        try {
            return mapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new DataAccessException("Не удалось сохранить данные события в JSON", e);
        }
    }

    private Map<String, Object> fromJson(String json) {
        if (json == null) {
            return null;
        }
        try {
            return mapper.readValue(json, MAP_TYPE);
        } catch (JsonProcessingException e) {
            throw new DataAccessException("Не удалось прочитать данные события из JSON", e);
        }
    }
}
