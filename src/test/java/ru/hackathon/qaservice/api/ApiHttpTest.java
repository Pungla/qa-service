package ru.hackathon.qaservice.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import ru.hackathon.qaservice.QaApplication;
import ru.hackathon.qaservice.TestEnv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Проверки через HTTP: приложение поднимается целиком на свободном порту (БД - H2).
 */
class ApiHttpTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static QaApplication app;
    private static HttpClient http;
    private static String baseUrl;

    @BeforeAll
    static void start() {
        app = QaApplication.start(TestEnv.config(TestEnv.memoryUrl()));
        baseUrl = "http://localhost:" + app.port();
        http = HttpClient.newHttpClient();
    }

    @AfterAll
    static void stop() {
        app.close();
    }

    @Test
    void fullCycle() throws Exception {
        HttpResponse<String> created = send("POST", "/api/runs", "{\"projectId\":\"P1\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\"}");
        assertEquals(201, created.statusCode());
        JsonNode run = json(created);
        String id = run.get("qaRunId").asText();
        assertEquals("PENDING", run.get("status").asText());
        assertEquals("Ожидает проверки", run.get("statusText").asText());
        assertEquals(100, run.get("expected").get("amount").asInt());
        assertEquals("/api/runs/" + id, created.headers().firstValue("Location").orElseThrow());
        // charset нужен, иначе Windows PowerShell 5.1 ломает кириллицу
        assertTrue(created.headers().firstValue("Content-Type").orElseThrow().contains("charset=utf-8"));

        HttpResponse<String> executed = send("POST", "/api/runs/" + id + "/execute", null);
        assertEquals(200, executed.statusCode());
        assertEquals("SUCCESS", json(executed).get("status").asText());
        assertEquals("rewarded", json(executed).get("actual").get("status").asText());

        HttpResponse<String> again = send("POST", "/api/runs/" + id + "/execute", null);
        assertEquals(409, again.statusCode());
        assertEquals("RUN_ALREADY_EXECUTED", json(again).get("code").asText());

        HttpResponse<String> result = send("GET", "/api/runs/" + id, null);
        assertEquals(200, result.statusCode());
        assertEquals("SUCCESS", json(result).get("status").asText());

        HttpResponse<String> journal = send("GET", "/api/runs/" + id + "/journal", null);
        assertEquals(200, journal.statusCode());
        JsonNode entries = json(journal).get("entries");
        assertEquals("RUN_CREATED", entries.get(0).get("stage").asText());
        assertEquals("RESULT", entries.get(entries.size() - 1).get("stage").asText());
        for (int i = 0; i < entries.size(); i++) {
            assertEquals(i + 1, entries.get(i).get("seq").asInt());
        }

        HttpResponse<String> repeated = send("POST", "/api/runs/" + id + "/repeat", null);
        assertEquals(201, repeated.statusCode());
        String newId = json(repeated).get("qaRunId").asText();
        assertNotEquals(id, newId);
        assertEquals(id, json(repeated).get("repeatedFrom").asText());

        HttpResponse<String> history = send("GET", "/api/projects/P1/runs", null);
        assertEquals(200, history.statusCode());
        List<String> ids = new ArrayList<>();
        json(history).get("runs").forEach(r -> ids.add(r.get("qaRunId").asText()));
        assertTrue(ids.contains(id) && ids.contains(newId));

        HttpResponse<String> summary = send("GET", "/api/projects/P1/summary", null);
        assertEquals(200, summary.statusCode());
        assertTrue(json(summary).get("success").asInt() >= 2);
    }

    @Test
    void missingParameterScenario() throws Exception {
        String id = createRun("{\"projectId\":\"P1\",\"scenarioId\":\"S4\",\"profileId\":\"PR1\"}");

        JsonNode result = json(send("POST", "/api/runs/" + id + "/execute", null));

        assertEquals("ERROR", result.get("status").asText());
        assertEquals("Ошибка", result.get("statusText").asText());
        assertEquals("PARAMETERS", result.get("errorStage").asText());
        assertEquals("MISSING_PARAMETER", result.get("errors").get(0).get("code").asText());
    }

    @Test
    void expectedValuesCanBeOverridden() throws Exception {
        String id = createRun("{\"projectId\":\"P1\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\",\"expectedAmount\":200}");

        JsonNode result = json(send("POST", "/api/runs/" + id + "/execute", null));

        assertEquals("ERROR", result.get("status").asText());
        assertEquals("AMOUNT_MISMATCH", result.get("errors").get(0).get("code").asText());
    }

    @Test
    void badRequestsGiveClearErrors() throws Exception {
        final var fields = "{\"projectId\":\"P1\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\"";
        assertError(send("POST", "/api/runs", fields + "} {}"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", fields + ",\"scenarioId\":\"S2\"}"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", fields + ",\"expectedAmount\":\"100\"}"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", "{not json"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", ""), 400, "EMPTY_BODY");
        assertError(send("POST", "/api/runs", "{\"projectId\":\"P1\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\",\"foo\":1}"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", "{\"projectId\":\"P1\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\",\"expectedAmount\":\"abc\"}"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", "{\"projectId\":\"P1\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\",\"expectedAmount\":100.5}"), 400, "BAD_JSON");
        assertError(send("POST", "/api/runs", "{\"scenarioId\":\"S1\",\"profileId\":\"PR1\"}"), 400, "VALIDATION_ERROR");
        assertError(send("POST", "/api/runs", "{\"projectId\":\"P9\",\"scenarioId\":\"S1\",\"profileId\":\"PR1\"}"), 404, "PROJECT_NOT_FOUND");
        assertError(send("POST", "/api/runs", "{\"projectId\":\"P1\",\"scenarioId\":\"S9\",\"profileId\":\"PR1\"}"), 404, "SCENARIO_NOT_FOUND");
        assertError(send("GET", "/api/runs/unknown-id", null), 404, "RUN_NOT_FOUND");
        assertError(send("POST", "/api/runs/unknown-id/execute", null), 404, "RUN_NOT_FOUND");
        assertError(send("GET", "/api/runs/unknown-id/journal", null), 404, "RUN_NOT_FOUND");
        assertError(send("GET", "/api/projects/P9/summary", null), 404, "PROJECT_NOT_FOUND");
        assertError(send("GET", "/api/projects/P9/runs", null), 404, "PROJECT_NOT_FOUND");
        assertError(send("GET", "/api/no-such-route", null), 404, "NOT_FOUND");
    }

    @Test
    void referenceData() throws Exception {
        JsonNode projects = json(send("GET", "/api/projects", null));
        assertEquals("P1", projects.get(0).get("id").asText());

        JsonNode scenarios = json(send("GET", "/api/projects/P1/scenarios", null));
        List<String> ids = new ArrayList<>();
        scenarios.forEach(s -> ids.add(s.get("id").asText()));
        assertEquals(List.of("S1", "S2", "S3", "S4", "S5A", "S5B", "S6", "S7"), ids);

        JsonNode profiles = json(send("GET", "/api/profiles", null));
        assertEquals(2, profiles.size());
    }

    @Test
    void webInterfaceIsServed() throws Exception {
        HttpResponse<String> page = send("GET", "/", null);

        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("<html"));
    }

    // ---------- вспомогательное ----------

    private static String createRun(String body) throws Exception {
        HttpResponse<String> response = send("POST", "/api/runs", body);
        assertEquals(201, response.statusCode(), response.body());
        return json(response).get("qaRunId").asText();
    }

    private static void assertError(HttpResponse<String> response, int status, String code) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("charset=utf-8"));
        JsonNode body = json(response);
        assertEquals(code, body.get("code").asText(), response.body());
        assertTrue(body.get("message").asText().length() > 0);
    }

    private static HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
            .header("Content-Type", "application/json")
            .method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body))
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode json(HttpResponse<String> response) throws Exception {
        return MAPPER.readTree(response.body());
    }
}
