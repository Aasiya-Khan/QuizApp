package com.quizapp.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.dao.TeacherPasswordDAO;
import com.quizapp.service.PasswordHasher;
import com.quizapp.service.QuizService;
import com.quizapp.service.StudentSessions;
import com.quizapp.service.TeacherAccount;
import com.quizapp.service.TeacherService;
import com.quizapp.service.TeacherSessions;
import com.quizapp.util.DBConnection;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S9: the dashboard over real HTTP (H2 in a temp folder): cookie login, 401 without it, CSRF header, a full round.
class TeacherApiTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    @TempDir
    Path folder;

    private Javalin server;
    private String base;

    @BeforeEach
    void start() throws Exception {
        Properties p = new Properties();
        p.setProperty("db.type", "h2");
        p.setProperty("db.h2.folder", folder.toString());
        DBConnection.useSettings(p);
        TeacherAccount account = new TeacherAccount(new TeacherPasswordDAO(folder.resolve("t.properties")),
                new PasswordHasher(1_000));
        account.setPassword("secret123".toCharArray(), "secret123".toCharArray());
        QuizService service = new QuizService();
        server = ApiServerMain.createApp(service, new StudentSessions(service),
                new TeacherSessions(account, System::currentTimeMillis), new TeacherService()).start("127.0.0.1", 0);
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void stop() throws Exception {
        server.stop();
        try (Connection c = DBConnection.getConnection(); Statement st = c.createStatement()) {
            st.execute("SHUTDOWN");
        }
        DBConnection.useSettings(null);
    }

    private HttpResponse<String> call(String method, String path, String cookie, boolean csrf, String json)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).method(method,
                json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        if (cookie != null) {
            b.header("Cookie", cookie);
        }
        if (csrf) {
            b.header("X-QuizApp", "1");
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String login() throws Exception {
        HttpResponse<String> r = call("POST", "/api/teacher/login", null, false, "{\"password\":\"secret123\"}");
        assertEquals(200, r.statusCode());
        String setCookie = r.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(setCookie.contains("HttpOnly"), setCookie);
        assertTrue(setCookie.toLowerCase().contains("samesite=strict"), setCookie);
        return setCookie.split(";")[0];   // "quizapp_teacher=<token>"
    }

    @Test
    void everythingNeedsTheTeacherCookie() throws Exception {
        assertEquals(401, call("GET", "/api/teacher/quizzes", null, false, null).statusCode());
        assertEquals(401, call("GET", "/api/teacher/quizzes", "quizapp_teacher=made-up", false, null).statusCode());
        assertEquals(401, call("POST", "/api/teacher/login", null, false, "{\"password\":\"nope\"}").statusCode());
        // a student token is no teacher login
        String student = JSON.readTree(call("POST", "/api/login", null, false, "{\"studentId\":\"S1\"}").body()).path("error").asText();
        assertTrue(!student.isEmpty());
    }

    @Test
    void changesNeedTheCsrfHeader() throws Exception {
        String cookie = login();
        assertEquals(403, call("POST", "/api/teacher/students", cookie, false,
                "{\"studentId\":\"S101\",\"name\":\"Ali\"}").statusCode());
        assertEquals(201, call("POST", "/api/teacher/students", cookie, true,
                "{\"studentId\":\"S101\",\"name\":\"Ali\"}").statusCode());
    }

    @Test
    void aWholeRoundCreateListResultsCsvDelete() throws Exception {
        String cookie = login();
        call("POST", "/api/teacher/students/import", cookie, true, "{\"csv\":\"student_id,name\\nS101,Ali\\n\"}");
        HttpResponse<String> created = call("POST", "/api/teacher/quizzes", cookie, true,
                "{\"title\":\"OOP\",\"topic\":\"Java\",\"opens\":\"2026-01-01 09:00\",\"closes\":\"2099-01-01 09:00\","
                        + "\"duration\":\"20\",\"csv\":\"question,option_a,option_b,option_c,option_d,correct\\nQ,a,b,c,d,A\"}");
        assertEquals(201, created.statusCode(), created.body());
        int id = JSON.readTree(created.body()).get("id").asInt();

        JsonNode tests = JSON.readTree(call("GET", "/api/teacher/quizzes", cookie, false, null).body());
        assertEquals("OOP", tests.get(0).get("title").asText());
        assertEquals("2026-01-01 09:00", tests.get(0).get("opens").asText());
        assertEquals(1, tests.get(0).get("questions").asInt());

        HttpResponse<String> csv = call("GET", "/api/teacher/quizzes/" + id + "/results.csv", cookie, false, null);
        assertEquals(200, csv.statusCode());
        assertTrue(csv.headers().firstValue("Content-Disposition").orElse("").contains("attachment"));
        assertTrue(csv.body().contains("student_id,name,score"));

        HttpResponse<String> bad = call("PUT", "/api/teacher/quizzes/" + id, cookie, true,
                "{\"title\":\"\",\"opens\":\"x\",\"closes\":\"y\",\"duration\":\"0\"}");
        assertEquals(400, bad.statusCode());
        assertTrue(JSON.readTree(bad.body()).get("error").asText().contains("Title is empty"));

        assertEquals(200, call("DELETE", "/api/teacher/quizzes/" + id, cookie, true, null).statusCode());
        assertEquals(404, call("DELETE", "/api/teacher/quizzes/" + id, cookie, true, null).statusCode());

        assertEquals(200, call("POST", "/api/teacher/logout", cookie, true, null).statusCode());
        assertEquals(401, call("GET", "/api/teacher/quizzes", cookie, false, null).statusCode());
    }
}
