package com.quizapp.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.service.FakeSchool;
import com.quizapp.service.LiveMonitor;
import com.quizapp.service.QuizService;
import com.quizapp.service.StudentSessions;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The requests the phone page sends, as raw HTTP + JSON (exactly what the browser's fetch() does).
class PhoneApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();
    private Javalin server;
    private String base;
    private final FakeSchool school = new FakeSchool();
    private final FakeSchool.FakeFocusEvents flags = new FakeSchool.FakeFocusEvents();   // S12

    @BeforeEach
    void startServer() {
        QuizService service = school.service();
        server = ApiServerMain.createApp(service, new StudentSessions(service, new LiveMonitor(), flags))
                .start("127.0.0.1", 0);
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    void autosaveOverHttpAndTheAnswersComeBackAfterAReload() throws Exception {
        String token = send("POST", "/api/login", null, "{\"studentId\":\"S101\"}").body().get("token").asText();
        JsonNode start = send("POST", "/api/quizzes/1/start", token, "").body();
        int attempt = start.get("attemptId").asInt();
        int firstQuestion = start.get("questions").get(0).get("id").asInt();
        assertEquals(0, start.get("savedAnswers").size());

        Reply saved = send("PUT", "/api/attempts/" + attempt + "/answers", token,
                "{\"answers\":{\"" + firstQuestion + "\":\"C\"}}");
        assertEquals(200, saved.status());
        assertEquals(1, saved.body().get("saved").asInt());

        JsonNode reloaded = send("POST", "/api/quizzes/1/start", token, "").body();   // the page was reloaded
        assertEquals(attempt, reloaded.get("attemptId").asInt());
        assertEquals("C", reloaded.get("savedAnswers").get(String.valueOf(firstQuestion)).asText());
        assertEquals(start.get("deadline").asText(), reloaded.get("deadline").asText());
    }

    @Test
    void autosaveNeedsATokenAndValidLetters() throws Exception {
        assertEquals(401, send("PUT", "/api/attempts/1/answers", null, "{\"answers\":{}}").status());
        String token = send("POST", "/api/login", null, "{\"studentId\":\"S101\"}").body().get("token").asText();
        int attempt = send("POST", "/api/quizzes/1/start", token, "").body().get("attemptId").asInt();
        assertEquals(400, send("PUT", "/api/attempts/" + attempt + "/answers", token,
                "{\"answers\":{\"11\":\"E\"}}").status());
    }

    // S12: the phone reports "I left the test" when it comes back.
    @Test
    void focusEventsOverHttp() throws Exception {
        String ali = send("POST", "/api/login", null, "{\"studentId\":\"S101\"}").body().get("token").asText();
        String sara = send("POST", "/api/login", null, "{\"studentId\":\"S102\"}").body().get("token").asText();
        int attempt = send("POST", "/api/quizzes/1/start", ali, "").body().get("attemptId").asInt();
        school.serverNow = school.serverNow.plusMinutes(5);   // 5 minutes into the attempt
        String path = "/api/attempts/" + attempt + "/focus-events";
        String twentySeconds = "{\"leftAt\":1000000,\"backAt\":1020000,\"sentAt\":1020000}";

        assertTrue(send("POST", path, ali, twentySeconds).body().get("recorded").asBoolean());
        assertFalse(send("POST", path, ali, "{\"leftAt\":1000000,\"backAt\":1001500}").body().get("recorded").asBoolean());
        assertEquals(403, send("POST", path, sara, twentySeconds).status());   // not her attempt
        assertEquals(401, send("POST", path, null, twentySeconds).status());
        assertEquals(400, send("POST", path, ali, "{\"leftAt\":5,\"backAt\":1}").status());

        send("POST", "/api/attempts/" + attempt + "/submit", ali, "{\"answers\":{}}");
        assertFalse(send("POST", path, ali, twentySeconds).body().get("recorded").asBoolean());   // after submit
        assertEquals(1, flags.rows.size());
        assertEquals(20, flags.rows.get(0).secondsAway());
    }

    @Test
    void thePhonePageIsServedAtTheRoot() throws Exception {
        HttpResponse<String> page = get("/");
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
        assertTrue(page.body().contains("name=\"viewport\""), "made for phone screens");
        assertTrue(page.body().contains("Student login"));

        HttpResponse<String> script = get("/app.js");
        assertEquals(200, script.statusCode());
        assertTrue(script.headers().firstValue("Content-Type").orElse("").contains("javascript"));
        assertTrue(script.body().contains("/api/attempts/"));
        assertEquals(200, get("/style.css").statusCode());

        for (String picture : new String[] {"/logo.svg", "/name.svg", "/favicon.svg"}) {   // S15
            assertEquals(200, get(picture).statusCode(), picture);
            assertTrue(get(picture).headers().firstValue("Content-Type").orElse("").startsWith("image/svg"), picture);
        }
        assertEquals(404, get("/nothing-here").statusCode());
        assertTrue(get("/teacher/").body().contains("Teacher login"), "S9: the dashboard page");
        assertTrue(get("/teacher/teacher.js").body().contains("X-QuizApp"));
        assertTrue(get("/teacher").body().contains("src=\"/teacher/teacher.js\""), "works without the / too");
        assertEquals(200, get("/api/health").statusCode(), "the API still works next to the page");
    }

    @Test
    void thePageNeverPutsServerTextIntoHtml() throws Exception {
        // Questions and names are shown with textContent, so "<script>" in a question stays plain text.
        String js = get("/app.js").body() + get("/teacher/teacher.js").body();
        assertTrue(!java.util.regex.Pattern.compile("\\.innerHTML\\s*\\+?=|insertAdjacentHTML|document\\.write")
                .matcher(js).find(), "app.js must not turn text into HTML");
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    record Reply(int status, JsonNode body) { }

    Reply send(String method, String path, String token, String json) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json");
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").contains("json"), path);
        return new Reply(r.statusCode(), JSON.readTree(r.body()));
    }
}
