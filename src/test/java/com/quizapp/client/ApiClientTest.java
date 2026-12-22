package com.quizapp.client;

import com.quizapp.api.ApiServerMain;
import com.quizapp.model.AnswerReview;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import com.quizapp.service.FakeSchool;
import com.quizapp.service.LiveMonitor;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;
import com.quizapp.service.StudentSessions;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The desktop ApiClient against a REAL Javalin server on this computer (a free port chosen by the system),
// backed by the made-up FakeSchool instead of MySQL. Tests the whole path GUI -> HTTP -> API -> Service.
class ApiClientTest {

    private FakeSchool school;
    private Javalin server;
    private String address;            // e.g. 127.0.0.1:53817
    private final ApiClient client = new ApiClient();
    private final FakeSchool.FakeFocusEvents flags = new FakeSchool.FakeFocusEvents();   // S12

    @BeforeEach
    void startServer() {
        school = new FakeSchool();
        QuizService service = school.service();
        server = ApiServerMain.createApp(service, new StudentSessions(service, new LiveMonitor(), flags))
                .start("127.0.0.1", 0);   // 0 = any free port
        address = "127.0.0.1:" + server.port();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    // S12: the desktop app's "left the test window" report.
    @Test
    void focusEventFromTheDesktopApp() throws Exception {
        Student ali = client.login(address, "S101");
        QuizSession session = client.startQuiz(ali, 1);
        school.serverNow = school.serverNow.plusMinutes(5);
        long now = System.currentTimeMillis();
        assertTrue(client.sendFocusEvent(session.getAttemptId(), now - 8_000, now));
        assertFalse(client.sendFocusEvent(session.getAttemptId(), now - 1_000, now));   // a blip: ignored
        assertEquals(1, flags.rows.size());
        assertEquals(8, flags.rows.get(0).secondsAway());
        assertFalse(client.sendFocusEvent(999, now - 8_000, now), "an unknown attempt is just not recorded");
    }

    @Test
    void wholeQuizOverHttp() throws Exception {
        Student ali = client.login(address, " S101 ");
        assertEquals("Ali", ali.getName());

        List<Quiz> quizzes = client.listQuizzes();
        assertEquals(1, quizzes.size());
        assertEquals(FakeSchool.CLOSES, quizzes.get(0).getClosesAt());

        Duration off = Duration.between(school.serverNow, client.serverClock().now()).abs();
        assertTrue(off.getSeconds() < 5);   // the client counts with the server's clock

        QuizSession session = client.startQuiz(ali, 1);
        assertEquals(FakeSchool.OPENS.plusMinutes(35), session.getDeadline());
        assertEquals(3, session.getQuestions().size());
        Map<Integer, Character> answers = new HashMap<>();
        for (ShuffledQuestion q : session.getQuestions()) {
            assertEquals('?', q.getQuestion().getCorrectOption());   // the client never gets the correct answer
            answers.put(q.getQuestionId(), 'A');
        }

        QuizResult result = client.submit(session, answers);
        assertEquals(3, result.getTotal());
        assertEquals(3, result.getReviews().size());
        for (AnswerReview r : result.getReviews()) {
            assertNull(r.getCorrectLetter());                       // quiz still open
        }
    }

    @Test
    void serverMessagesReachTheStudent() throws Exception {
        QuizException wrongId = assertThrows(QuizException.class, () -> client.login(address, "S999"));
        assertEquals("Student ID not found: S999", wrongId.getMessage());
        assertEquals(QuizException.Kind.NOT_LOGGED_IN, wrongId.getKind());

        Student ali = client.login(address, "S101");
        client.submit(client.startQuiz(ali, 1), Map.of());
        QuizException again = assertThrows(QuizException.class, () -> client.startQuiz(ali, 1));
        assertEquals(QuizException.Kind.CONFLICT, again.getKind());
    }

    @Test
    void nothingRunningAtThatAddress() {
        QuizException e = assertThrows(QuizException.class, () -> client.login("127.0.0.1:1", "S101"));
        assertTrue(e.getMessage().startsWith("Cannot reach the quiz server at 127.0.0.1:1"), e.getMessage());
    }

    @Test
    void notLoggedInYet() {
        assertEquals(QuizException.Kind.NOT_LOGGED_IN,
                assertThrows(QuizException.class, client::listQuizzes).getKind());
    }

    @Test
    void serverAddressGetsTheDefaultPort() throws Exception {
        assertEquals("http://10.0.0.5:8080", ApiClient.baseUrl("10.0.0.5"));
        assertEquals("http://10.0.0.5:9090", ApiClient.baseUrl(" 10.0.0.5:9090 "));
        assertEquals("http://myhost:8080", ApiClient.baseUrl("http://myhost/"));
        assertThrows(QuizException.class, () -> ApiClient.baseUrl("  "));
        assertThrows(QuizException.class, () -> ApiClient.baseUrl("10.0 .0.5"));
    }
}
