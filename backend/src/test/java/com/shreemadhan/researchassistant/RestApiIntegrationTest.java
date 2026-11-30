package com.shreemadhan.researchassistant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

/** Starts the real web server on a random port and calls the REST API over HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RestApiIntegrationTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> "jdbc:h2:mem:apitest;DB_CLOSE_DELAY=-1");
        r.add("app.arxiv.base-url", () -> FakeExternalApis.baseUrl() + "/api/query");
        r.add("app.gemini.base-url", () -> FakeExternalApis.baseUrl() + "/v1beta");
        r.add("app.gemini.api-key", () -> "test-key-1234567890");
        r.add("app.arxiv.min-interval-ms", () -> "0");
        r.add("app.agent.traces-dir", () -> "target/test-traces");
        r.add("app.scheduler.initial-delay-ms", () -> "3600000");
    }

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void notesCrudAndDeleteNeedsConfirmation() throws Exception {
        HttpResponse<String> created = send("POST", "/api/notes",
                "{\"title\":\"My note\",\"content\":\"Read the RAG survey\",\"category\":\"Reading\"}", null);
        assertEquals(201, created.statusCode());
        String id = created.body().replaceAll(".*\"id\":(\\d+).*", "$1");

        assertTrue(send("GET", "/api/notes?search=survey", null, null).body().contains("My note"));

        HttpResponse<String> update = send("PUT", "/api/notes/" + id,
                "{\"title\":\"My note v2\",\"content\":\"updated\",\"category\":\"Reading\"}", null);
        assertEquals(200, update.statusCode());
        assertTrue(update.body().contains("My note v2"));

        assertEquals(403, send("DELETE", "/api/notes/" + id, null, null).statusCode(), "delete without confirmation");
        assertEquals(204, send("DELETE", "/api/notes/" + id, null, "DELETE").statusCode());
        assertEquals(404, send("GET", "/api/notes/" + id, null, null).statusCode());
    }

    @Test
    void validationErrorsAreReturnedAsJson() throws Exception {
        HttpResponse<String> r = send("POST", "/api/notes", "{\"title\":\"\",\"content\":\"\"}", null);
        assertEquals(400, r.statusCode());
        assertTrue(r.body().contains("fieldErrors"));
    }

    @Test
    void searchSaveAndDuplicateDetection() throws Exception {
        HttpResponse<String> search = send("GET", "/api/papers/search?query=sparse+retrieval&max=3", null, null);
        assertEquals(200, search.statusCode());
        assertTrue(search.body().contains("\"alreadySaved\":false"));

        String paper = "{\"externalId\":\"9999.00001\",\"title\":\"Duplicate test paper\",\"abstractText\":\"abc\"}";
        assertEquals(201, send("POST", "/api/papers", paper, null).statusCode());
        assertEquals(409, send("POST", "/api/papers", paper, null).statusCode(), "duplicate must be rejected");
    }

    @Test
    void studyTasksAndReminders() throws Exception {
        String due = java.time.LocalDateTime.now().plusHours(3).withNano(0).toString();
        HttpResponse<String> r = send("POST", "/api/tasks",
                "{\"title\":\"ML exam\",\"taskType\":\"EXAM\",\"dueDate\":\"" + due + "\",\"priority\":\"HIGH\"}", null);
        assertEquals(201, r.statusCode());
        assertTrue(send("GET", "/api/tasks/upcoming?days=1", null, null).body().contains("ML exam"));
        assertTrue(send("GET", "/api/tasks/reminders", null, null).body().contains("ML exam"));
    }

    @Test
    void settingsNeverExposeTheApiKey() throws Exception {
        String body = send("GET", "/api/settings", null, null).body();
        assertFalse(body.contains("test-key-1234567890"));
        assertTrue(body.contains("\"geminiConfigured\":true"));
    }

    @Test
    void weeklyReportAndPdf() throws Exception {
        HttpResponse<String> r = send("POST", "/api/reports/generate?days=7", null, null);
        assertEquals(201, r.statusCode());
        String id = r.body().replaceAll(".*?\"id\":(\\d+).*", "$1");
        HttpResponse<byte[]> pdf = http.send(HttpRequest.newBuilder(URI.create(url("/api/reports/" + id + "/pdf"))).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, pdf.statusCode());
        assertEquals("%PDF", new String(pdf.body(), 0, 4));
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private HttpResponse<String> send(String method, String path, String json, String confirm) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Content-Type", "application/json");
        if (confirm != null) b.header("X-Confirm-Action", confirm);
        b.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
