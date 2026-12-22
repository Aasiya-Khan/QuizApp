package com.quizapp.client;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.api.Dtos;
import com.quizapp.api.QuizDto;
import com.quizapp.model.AnswerReview;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.service.ServerClock;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Desktop app (v2): the waiter's phone to the kitchen. Instead of the DAOs talking to MySQL,
// every GUI action becomes one HTTP request to the teacher's server (ApiServerMain).
// It has the same methods the GUI used on QuizService (login, listQuizzes, serverClock, startQuiz,
// submit), so the screens hardly change. It never sees a database password or a correct answer
// before the quiz closes: the server marks the answers.
public class ApiClient {

    static final int DEFAULT_PORT = 8080;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);    // nobody answers at that IP
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);   // the server stops replying

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    // Ignore JSON fields this version doesn't know yet, so a newer server doesn't break an older app.
    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    // volatile: set on one background thread, read on others (see QuizFrame.runInBackground).
    private volatile String baseUrl;   // e.g. http://10.82.134.103:8080
    private volatile String token;     // the login "ticket", sent with every request

    // What the login screen's "Server IP" box starts with.
    public String defaultServer() {
        return "localhost";
    }

    // Login: remember the server address, ask the server to check the ID, keep the token.
    public Student login(String server, String studentId) throws QuizException {
        baseUrl = baseUrl(server);
        token = null;
        String id = studentId == null ? null : studentId.trim();
        Dtos.LoginResponse r = send("POST", "/api/login", new Dtos.LoginRequest(id), Dtos.LoginResponse.class);
        token = r.token();
        return new Student(r.studentId(), r.name());
    }

    public List<Quiz> listQuizzes() throws QuizException {
        QuizDto[] dtos = send("GET", "/api/quizzes", null, QuizDto[].class);
        List<Quiz> quizzes = new ArrayList<>();
        for (QuizDto dto : dtos) {
            quizzes.add(dto.toQuiz());
        }
        return quizzes;
    }

    // The server's clock, so countdowns use the server's time and not this laptop's.
    public ServerClock serverClock() throws QuizException {
        return new ServerClock(Dtos.parseTime(send("GET", "/api/time", null, Dtos.TimeDto.class).now()));
    }

    // The server checks all the rules and sends the questions in this student's shuffled order.
    public QuizSession startQuiz(Student student, int quizId) throws QuizException {
        Dtos.StartResponse r = send("POST", "/api/quizzes/" + quizId + "/start", null, Dtos.StartResponse.class);
        Quiz quiz = r.quiz().toQuiz();
        List<ShuffledQuestion> questions = new ArrayList<>();
        for (Dtos.QuestionDto q : r.questions()) {
            List<String> o = q.options();
            // The options already come in the order this student sees them, so the "shuffle key" is
            // simply A,B,C,D. '?' = the correct answer is not known here: only the server knows it.
            Question question = new Question(q.id(), quizId, q.text(), o.get(0), o.get(1), o.get(2), o.get(3), '?');
            questions.add(new ShuffledQuestion(question, new char[]{'A', 'B', 'C', 'D'}));
        }
        return new QuizSession(r.attemptId(), quiz, questions,
                Dtos.parseTime(r.deadline()), Dtos.parseTime(r.serverNow()));
    }

    // Sends the letters clicked ON SCREEN; the server translates and marks them.
    // S11: "still here" for the teacher's Live page. A failure is ignored: the next one comes 10 s later.
    public void heartbeat() {
        try {
            send("POST", "/api/heartbeat", null, Map.class);
        } catch (QuizException e) {
            // no connection right now: submitting will report it if it lasts
        }
    }

    // S12: "I left the test window from leftAt to backAt" (this laptop's clock, ms). True if the server stored it as
    // a flag. A failure is ignored (best effort): the test itself must never stop because of this.
    public boolean sendFocusEvent(int attemptId, long leftAt, long backAt) {
        try {
            Map<?, ?> r = send("POST", "/api/attempts/" + attemptId + "/focus-events",
                    new Dtos.FocusEventRequest(leftAt, backAt, System.currentTimeMillis()), Map.class);
            return Boolean.TRUE.equals(r.get("recorded"));
        } catch (QuizException e) {
            return false;
        }
    }

    public QuizResult submit(QuizSession session, Map<Integer, Character> answers) throws QuizException {
        Map<Integer, String> letters = new HashMap<>();
        answers.forEach((questionId, letter) -> letters.put(questionId, String.valueOf(letter)));
        Dtos.ResultDto r = send("POST", "/api/attempts/" + session.getAttemptId() + "/submit",
                new Dtos.SubmitRequest(letters), Dtos.ResultDto.class);
        List<AnswerReview> reviews = new ArrayList<>();
        for (Dtos.ReviewDto v : r.review()) {
            reviews.add(new AnswerReview(v.number(), v.question(), letter(v.yourLetter()), v.yourText(),
                    letter(v.correctLetter()), v.correctText(), v.correct()));
        }
        return new QuizResult(r.score(), r.total(), r.percent(), r.message(), reviews, r.answersNote());
    }

    // "10.82.134.103" -> "http://10.82.134.103:8080". A port can be typed too: "10.82.134.103:9090".
    static String baseUrl(String server) throws QuizException {
        String s = server == null ? "" : server.trim();
        if (s.startsWith("http://")) {
            s = s.substring("http://".length());
        }
        while (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.isEmpty() || s.contains(" ") || s.contains("/")) {
            throw new QuizException(QuizException.Kind.INVALID,
                    "Please enter the server IP your teacher gave you, e.g. 192.168.1.20.");
        }
        return "http://" + (s.contains(":") ? s : s + ":" + DEFAULT_PORT);
    }

    // One HTTP request: JSON out, JSON back. Any problem becomes a QuizException with a friendly message,
    // so the GUI can keep catching just that one exception type, exactly as in v1.
    private <T> T send(String method, String path, Object body, Class<T> answerType) throws QuizException {
        if (baseUrl == null) {
            throw new QuizException(QuizException.Kind.NOT_LOGGED_IN, "Please log in first.");
        }
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .method(method, body == null
                            ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
            if (token != null) {
                request.header("Authorization", "Bearer " + token);
            }
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new QuizException(kindFor(response.statusCode()), errorMessage(response));
            }
            return json.readValue(response.body(), answerType);
        } catch (HttpConnectTimeoutException e) {
            throw new QuizException("No answer from " + host() + ". Check the Server IP and that you are on "
                    + "the same Wi-Fi or hotspot as the teacher.", e);
        } catch (HttpTimeoutException e) {
            throw new QuizException("The server at " + host() + " did not answer in time. Please try again.", e);
        } catch (IllegalArgumentException e) {
            throw new QuizException(QuizException.Kind.INVALID, "That is not a valid server address: " + host());
        } catch (IOException e) {
            throw new QuizException("Cannot reach the quiz server at " + host() + ". Check the Server IP and ask "
                    + "the teacher whether the server is running.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();   // keep the "please stop" signal for the thread
            throw new QuizException("The request was interrupted. Please try again.", e);
        }
    }

    // The server's {"error":"..."} text, or a general message if the answer isn't our JSON.
    private String errorMessage(HttpResponse<String> response) {
        try {
            JsonNode error = json.readTree(response.body()).get("error");
            if (error != null && !error.asText().isBlank()) {
                return error.asText();
            }
        } catch (IOException e) {
            // not JSON: fall through
        }
        return "The server answered with error " + response.statusCode() + ".";
    }

    // HTTP status code -> the same kinds the Service uses, so the GUI could react to them.
    static QuizException.Kind kindFor(int status) {
        switch (status) {
            case 401: return QuizException.Kind.NOT_LOGGED_IN;
            case 403: return QuizException.Kind.NOT_ALLOWED;
            case 404: return QuizException.Kind.NOT_FOUND;
            case 409: return QuizException.Kind.CONFLICT;
            case 503: return QuizException.Kind.DATABASE;
            default:  return QuizException.Kind.INVALID;
        }
    }

    private String host() {
        return baseUrl == null ? "?" : baseUrl.substring("http://".length());
    }

    private static Character letter(String s) {
        return s == null || s.isEmpty() ? null : s.charAt(0);
    }
}
