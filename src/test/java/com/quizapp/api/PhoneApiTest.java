package com.quizapp.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.service.FakeSchool;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

// The requests the phone page sends, as raw HTTP + JSON (exactly what the browser's fetch() does).
class PhoneApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();
    private Javalin server;
    private String base;

    @BeforeEach
    void startServer() {
        QuizService service = new FakeSchool().service();
        server = ApiServerMain.createApp(service, new StudentSessions(service)).start("127.0.0.1", 0);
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
