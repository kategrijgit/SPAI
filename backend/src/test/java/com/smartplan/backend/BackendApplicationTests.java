package com.smartplan.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "spring.datasource.url=jdbc:h2:mem:backend-test;DB_CLOSE_DELAY=-1",
                "spai.home=${java.io.tmpdir}/smartplan-test-${random.uuid}"
        }
)
@ActiveProfiles("local")
class BackendApplicationTests {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Value("${local.server.port}")
    int port;

    private HttpResponse<String> send(String method, String path, String body, String token)
            throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(
                request.method(method, body.isEmpty()
                        ? BodyPublishers.noBody()
                        : BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return send("GET", path, "", token);
    }

    private String register() throws Exception {
        String email = "test-" + UUID.randomUUID() + "@example.com";
        var registration = send("POST", "/api/auth/register",
                "{\"lastName\":\"Test\",\"email\":\"" + email + "\",\"password\":\"Test123!\"}",
                null);
        assertEquals(200, registration.statusCode(), registration.body());
        String token = JSON.readTree(registration.body()).path("token").asText();
        assertFalse(token.isBlank());
        return token;
    }

    @Test
    void healthIsPublicAndReportsRunningService() throws Exception {
        var response = get("/api/health", null);
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"UP\""));
        assertTrue(response.body().contains("SmartPlan AI backend"));
    }

    @Test
    void businessEndpointsRequireAuthentication() throws Exception {
        assertEquals(401, get("/api/tasks", null).statusCode());
        assertEquals(401, get("/api/plans/history", null).statusCode());
    }

    @Test
    void duplicateEmailAndWrongPasswordAreRejected() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        String body = "{\"lastName\":\"Test\",\"email\":\"" + email + "\",\"password\":\"Test123!\"}";
        assertEquals(200, send("POST", "/api/auth/register", body, null).statusCode());
        var duplicate = send("POST", "/api/auth/register", body.replace(email, email.toUpperCase()), null);
        assertEquals(409, duplicate.statusCode());
        assertTrue(duplicate.body().contains("\"message\""));

        var wrong = send("POST", "/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"wrong-pass\"}", null);
        assertEquals(401, wrong.statusCode());

        var ok = send("POST", "/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"Test123!\"}", null);
        assertEquals(200, ok.statusCode());
        String token = JSON.readTree(ok.body()).path("token").asText();
        JsonNode me = JSON.readTree(get("/api/auth/me", token).body());
        assertEquals(email, me.path("email").asText());
        assertEquals("Test", me.path("lastName").asText());
    }

    @Test
    void invalidTaskBatchesReturnBadRequestWithoutChangingTasks() throws Exception {
        String token = register();
        String invalidTime = """
                [{"id":"bad-time","title":"Bad time","date":"2026-12-10",
                  "start":"19:00","end":"18:00","note":"","done":false}]
                """;
        String duplicateIds = """
                [{"id":"duplicate","title":"First","date":"2026-12-10",
                  "start":"18:00","end":"19:00","note":"","done":false},
                 {"id":"duplicate","title":"Second","date":"2026-12-10",
                  "start":"20:00","end":"21:00","note":"","done":false}]
                """;
        String badFormat = """
                [{"title":"Bad format","date":"2026-12-10",
                  "start":"9:00","end":"10:00","note":"","done":false}]
                """;
        assertEquals(400, send("PUT", "/api/tasks/batch", invalidTime, token).statusCode());
        assertEquals(400, send("PUT", "/api/tasks/batch", duplicateIds, token).statusCode());
        var formatResponse = send("PUT", "/api/tasks/batch", badFormat, token);
        assertEquals(400, formatResponse.statusCode());
        assertTrue(formatResponse.body().contains("\"message\""));

        var tasks = get("/api/tasks", token);
        assertEquals(200, tasks.statusCode());
        assertEquals("[]", tasks.body());
    }

    @Test
    void taskBatchCreatesUpdatesAndDeletesWithStableIds() throws Exception {
        String token = register();
        var created = send("PUT", "/api/tasks/batch", """
                [{"id":null,"title":"Analiza","date":"2026-12-10","start":"10:00","end":"11:30","note":"rozdz. 3","done":false},
                 {"title":"Siłownia","date":"2026-12-10","start":"08:00","end":"09:00","done":false}]
                """, token);
        assertEquals(200, created.statusCode(), created.body());
        JsonNode list = JSON.readTree(created.body());
        assertEquals(2, list.size());
        // posortowane po godzinie
        assertEquals("Siłownia", list.get(0).path("title").asText());
        String gymId = list.get(0).path("id").asText();
        String studyId = list.get(1).path("id").asText();
        assertFalse(gymId.isBlank());

        var updated = send("PUT", "/api/tasks/batch", """
                [{"id":"%s","title":"Analiza matematyczna","date":"2026-12-10","start":"10:00","end":"12:00","note":"","done":true},
                 {"id":null,"title":"Zakupy","date":"2026-12-11","start":"17:00","end":"18:00","note":"","done":false}]
                """.formatted(studyId), token);
        assertEquals(200, updated.statusCode(), updated.body());
        JsonNode after = JSON.readTree(updated.body());
        assertEquals(2, after.size());
        assertEquals(studyId, after.get(0).path("id").asText());
        assertEquals("Analiza matematyczna", after.get(0).path("title").asText());
        assertTrue(after.get(0).path("done").asBoolean());
        assertEquals("12:00", after.get(0).path("end").asText());
        assertEquals("Zakupy", after.get(1).path("title").asText());

        // inny użytkownik nie widzi tych zadań i nie może ich nadpisać
        String other = register();
        assertEquals("[]", get("/api/tasks", other).body());
        send("PUT", "/api/tasks/batch", """
                [{"id":"%s","title":"Cudze","date":"2026-12-10","start":"10:00","end":"11:00","done":false}]
                """.formatted(studyId), other);
        JsonNode mine = JSON.readTree(get("/api/tasks", token).body());
        assertEquals("Analiza matematyczna", mine.get(0).path("title").asText());
    }

    @Test
    void archiveSnapshotsCurrentTasksAndCanBeDeleted() throws Exception {
        String token = register();
        assertEquals(400, send("POST", "/api/plans/archive", "{\"title\":\"Pusty\"}", token).statusCode());

        send("PUT", "/api/tasks/batch", """
                [{"title":"A","date":"2026-12-10","start":"10:00","end":"11:00","done":true},
                 {"title":"B","date":"2026-12-11","start":"10:00","end":"11:00","done":false}]
                """, token);
        var archived = send("POST", "/api/plans/archive", "{\"title\":\"Tydzień 50\"}", token);
        assertEquals(200, archived.statusCode(), archived.body());
        JsonNode plan = JSON.readTree(archived.body());
        assertEquals("Tydzień 50", plan.path("title").asText());
        assertEquals(2, plan.path("tasksCount").asInt());
        assertEquals(1, plan.path("completedCount").asInt());
        assertEquals(2, plan.path("tasks").size());
        assertEquals("A", plan.path("sampleTasks").get(0).asText());

        JsonNode history = JSON.readTree(get("/api/plans/history", token).body());
        assertEquals(1, history.size());
        String planId = history.get(0).path("id").asText();

        String other = register();
        assertEquals("[]", get("/api/plans/history", other).body());
        assertEquals(404, send("DELETE", "/api/plans/history/" + planId, "", other).statusCode());

        assertEquals(204, send("DELETE", "/api/plans/history/" + planId, "", token).statusCode());
        assertEquals("[]", get("/api/plans/history", token).body());
    }

    @Test
    void frontendIsServedByBackend() throws Exception {
        var index = get("/", null);
        assertEquals(200, index.statusCode());
        assertTrue(index.body().contains("SmartPlan AI"));
        assertEquals(200, get("/js/app.js", null).statusCode());
        assertEquals(200, get("/css/styles.css", null).statusCode());
        var config = get("/js/config.js", null);
        assertEquals(200, config.statusCode());
        assertTrue(config.body().contains("/api"));
    }

    @Test
    void settingsShowKeyStatusButKeyChangesNeedDesktopApp() throws Exception {
        assertEquals(401, get("/api/settings", null).statusCode());

        String token = register();
        JsonNode settings = JSON.readTree(get("/api/settings", token).body());
        assertFalse(settings.path("desktop").asBoolean());

        var change = send("PUT", "/api/settings/ai-key",
                "{\"key\":\"sk-or-v1-0123456789abcdef0123\"}", token);
        assertEquals(403, change.statusCode());
        assertEquals(403, send("POST", "/api/app/shutdown", "", token).statusCode());
    }

    @Test
    void corsAllowsLocalFrontend() throws Exception {
        var preflight = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/tasks/batch"))
                        .method("OPTIONS", BodyPublishers.noBody())
                        .header("Origin", "http://localhost:5500")
                        .header("Access-Control-Request-Method", "PUT")
                        .header("Access-Control-Request-Headers", "authorization,content-type")
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, preflight.statusCode());
        assertEquals("http://localhost:5500",
                preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
    }
}
