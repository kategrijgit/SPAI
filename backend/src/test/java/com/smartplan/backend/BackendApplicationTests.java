package com.smartplan.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "spring.datasource.url=jdbc:h2:mem:backend-test;DB_CLOSE_DELAY=-1"
        }
)
@ActiveProfiles("local")
class BackendApplicationTests {

    @Value("${local.server.port}")
    int port;

    private HttpResponse<String> get(String path) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(
            String method,
            String path,
            String body,
            String token
    ) throws Exception {
        var request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + path))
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

	@Test
	void healthIsPublicAndReportsRunningService() throws Exception {
        var response = get("/api/health");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"UP\""));
        assertTrue(response.body().contains("SmartPlan AI backend"));
	}

    @Test
    void businessEndpointsRequireAuthentication() throws Exception {
        assertEquals(401, get("/api/tasks").statusCode());
    }

    @Test
    void invalidTaskBatchesReturnBadRequestWithoutChangingTasks() throws Exception {
        String email = "test-" + UUID.randomUUID() + "@example.com";
        var registration = send(
                "POST",
                "/api/auth/register",
                "{\"lastName\":\"Test\",\"email\":\"" + email
                        + "\",\"password\":\"Test123!\"}",
                null);
        assertEquals(200, registration.statusCode());
        String responseBody = registration.body();
        String tokenKey = "\"token\":\"";
        int tokenStart = responseBody.indexOf(tokenKey) + tokenKey.length();
        int tokenEnd = responseBody.indexOf('\"', tokenStart);
        String token = responseBody.substring(tokenStart, tokenEnd);
        assertTrue(!token.isBlank());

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

        assertEquals(400, send("PUT", "/api/tasks/batch", invalidTime, token)
                .statusCode());
        assertEquals(400, send("PUT", "/api/tasks/batch", duplicateIds, token)
                .statusCode());

        var tasks = send("GET", "/api/tasks", "", token);
        assertEquals(200, tasks.statusCode());
        assertEquals("[]", tasks.body());
    }

}
