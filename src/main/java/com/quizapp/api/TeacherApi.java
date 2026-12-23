package com.quizapp.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.LiveRow;
import com.quizapp.model.Question;
import com.quizapp.model.QuizSummary;
import com.quizapp.model.ResultRow;
import com.quizapp.model.Student;
import com.quizapp.service.ImportService;
import com.quizapp.service.LiveMonitor;
import com.quizapp.service.QuizException;
import com.quizapp.service.TeacherService;
import com.quizapp.service.TeacherSessions;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.SameSite;
import io.javalin.websocket.WsContext;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

// S9: the teacher dashboard's API, /api/teacher/*. Like the student API, it holds no rules: it checks the
// teacher's login cookie, reads the request, asks TeacherService and answers with JSON.
//
// Login = an HttpOnly cookie "quizapp_teacher" (JavaScript can't read it, so a script injected into the page
// couldn't steal it). SameSite=Strict + a required "X-QuizApp: 1" header on every change: another website can't
// make the teacher's browser delete a test (CSRF), because a cross-site page can't add that header.
final class TeacherApi {

    static final String COOKIE = "quizapp_teacher";
    static final String CSRF_HEADER = "X-QuizApp";

    private TeacherApi() { }

    // JSON shapes (records -> JSON by Jackson). Times as typed in the forms: "2026-12-22 09:00".
    record LoginRequest(String password) { }
    record TestRequest(String title, String topic, String opens, String closes, String duration, String csv) { }
    record CsvRequest(String csv) { }
    record StudentRequest(String studentId, String name) { }
    record TestDto(int id, String title, String topic, String opens, String closes, int durationMinutes,
                   int questions, int started, int submitted) {
        static TestDto from(QuizSummary s) {
            return new TestDto(s.quiz().getQuizId(), s.quiz().getTitle(), s.quiz().getTopic(),
                    s.quiz().getOpensAt().format(ImportService.WHEN), s.quiz().getClosesAt().format(ImportService.WHEN),
                    s.quiz().getDurationMinutes(), s.questions(), s.started(), s.submitted());
        }
    }
    // S14: one question WITH its correct option: only ever sent under /api/teacher (cookie checked first).
    record QuestionDto(String questionText, String optionA, String optionB, String optionC, String optionD,
                       String correctOption) {
        static QuestionDto from(Question q) {
            return new QuestionDto(q.getQuestionText(), q.getOptionA(), q.getOptionB(), q.getOptionC(),
                    q.getOptionD(), String.valueOf(q.getCorrectOption()));
        }
    }
    // S12: flags = how many times the student left the test ("suspected cheating"), awaySeconds = in total,
    // timesAway = each one (shown when the teacher clicks the badge).
    record ResultDto(int attemptId, String studentId, String name, Integer score, Integer total,
                     String startedAt, String submittedAt, int flags, int awaySeconds, List<FocusDto> timesAway) {
        static ResultDto from(ResultRow r, List<FocusEvent> flags) {
            FocusSummary summary = FocusSummary.of(flags);
            return new ResultDto(r.attemptId(), r.studentId(), r.name(), r.score(), r.total(),
                    Dtos.time(r.startedAt()), Dtos.time(r.submittedAt()), summary.count(), summary.totalSeconds(),
                    flags.stream().map(FocusDto::from).toList());
        }
    }
    record FocusDto(String leftAt, String backAt, int secondsAway) {
        static FocusDto from(FocusEvent e) {
            return new FocusDto(Dtos.time(e.leftAt()), Dtos.time(e.backAt()), e.secondsAway());
        }
    }
    record StudentDto(String studentId, String name) {
        static StudentDto from(Student s) {
            return new StudentDto(s.getStudentId(), s.getName());
        }
    }

    // S11 Live page: the snapshot and one row of it.
    record LiveRowDto(String studentId, String name, String status, Integer attemptId, String deadline,
                      Integer answered, Integer score, Integer total, int flags, int awaySeconds) {
        static LiveRowDto from(LiveRow r) {
            return new LiveRowDto(r.studentId(), r.name(), r.status(), r.attemptId(), Dtos.time(r.deadline()),
                    r.answered(), r.score(), r.total(), r.flags(), r.awaySeconds());
        }
    }
    record LiveDto(int quizId, String title, String serverNow, List<LiveRowDto> rows) { }

    // One open WebSocket of a teacher's Live page, with the login token it was opened with.
    private record LiveConnection(WsContext ctx, String token) { }

    private static final ObjectMapper EVENTS = new ObjectMapper().setSerializationInclusion(JsonInclude.Include.NON_NULL);

    static void register(JavalinConfig config, TeacherSessions sessions, TeacherService service, LiveMonitor monitor) {
        // Runs before every /api/teacher request: logged in? and for changes: the CSRF header?
        config.routes.before("/api/teacher/*", ctx -> {
            if (ctx.path().equals("/api/teacher/login")) {
                return;
            }
            sessions.check(ctx.cookie(COOKIE));
            String method = ctx.method().name();
            if (!method.equals("GET") && !method.equals("HEAD") && !"1".equals(ctx.header(CSRF_HEADER))) {
                throw new QuizException(QuizException.Kind.NOT_ALLOWED, "Missing " + CSRF_HEADER + " header.");
            }
        });

        config.routes.post("/api/teacher/login", ctx -> {
            LoginRequest body = body(ctx, LoginRequest.class);
            String token = sessions.login(body.password() == null ? new char[0] : body.password().toCharArray(), ctx.ip());
            // path "/", 8 hours, not "secure" (plain http on the classroom network), HttpOnly, SameSite=Strict
            ctx.cookie(new Cookie(COOKIE, token, "/", (int) (TeacherSessions.SESSION_MS / 1000), false, true, null,
                    SameSite.STRICT));
            ctx.json(Map.of("loggedIn", true));
        });
        config.routes.post("/api/teacher/logout", ctx -> {
            sessions.logout(ctx.cookie(COOKIE));
            ctx.removeCookie(COOKIE, "/");
            ctx.json(Map.of("loggedIn", false));
        });
        config.routes.get("/api/teacher/me", ctx -> ctx.json(Map.of("loggedIn", true)));

        // tests
        config.routes.get("/api/teacher/quizzes", ctx -> ctx.json(service.tests().stream().map(TestDto::from).toList()));
        config.routes.post("/api/teacher/quizzes", ctx -> {
            TestRequest t = body(ctx, TestRequest.class);
            ctx.status(201).json(Map.of("id", service.createTest(t.title(), t.topic(), t.opens(), t.closes(),
                    t.duration(), t.csv())));
        });
        config.routes.put("/api/teacher/quizzes/{id}", ctx -> {
            TestRequest t = body(ctx, TestRequest.class);
            service.updateTest(id(ctx), t.title(), t.topic(), t.opens(), t.closes(), t.duration());
            ctx.json(Map.of("updated", true));
        });
        config.routes.get("/api/teacher/quizzes/{id}/questions", ctx ->
                ctx.json(service.questions(id(ctx)).stream().map(QuestionDto::from).toList()));
        config.routes.put("/api/teacher/quizzes/{id}/questions", ctx ->
                ctx.json(Map.of("questions", service.replaceQuestions(id(ctx), body(ctx, CsvRequest.class).csv()))));
        config.routes.delete("/api/teacher/quizzes/{id}", ctx -> {
            service.deleteTest(id(ctx));
            ctx.json(Map.of("deleted", true));
        });

        // results
        config.routes.get("/api/teacher/quizzes/{id}/results", ctx -> {
            List<ResultRow> rows = service.results(id(ctx));
            Map<Integer, List<FocusEvent>> flags = service.focusEvents(id(ctx));
            ctx.json(rows.stream().map(r -> ResultDto.from(r, flags.getOrDefault(r.attemptId(), List.of()))).toList());
        });
        config.routes.get("/api/teacher/quizzes/{id}/results.csv", ctx -> {
            String csv = service.resultsCsv(id(ctx));
            ctx.header("Content-Disposition", "attachment; filename=\"results-test-" + id(ctx) + ".csv\"");
            ctx.contentType("text/csv; charset=utf-8").result("\uFEFF" + csv);   // BOM: Excel then reads UTF-8
        });
        // S12: question difficulty (hardest first) and the same as a second CSV file
        config.routes.get("/api/teacher/quizzes/{id}/difficulty", ctx -> ctx.json(service.difficulty(id(ctx))));
        config.routes.get("/api/teacher/quizzes/{id}/difficulty.csv", ctx -> {
            String csv = service.difficultyCsv(id(ctx));
            ctx.header("Content-Disposition", "attachment; filename=\"difficulty-test-" + id(ctx) + ".csv\"");
            ctx.contentType("text/csv; charset=utf-8").result("\uFEFF" + csv);
        });
        config.routes.delete("/api/teacher/attempts/{id}", ctx -> {
            service.resetAttempt(id(ctx));
            ctx.json(Map.of("reset", true));
        });

        // S11: live view. The snapshot is the full picture; the WebSocket then pushes every change.
        config.routes.get("/api/teacher/quizzes/{id}/live", ctx -> {
            TeacherService.LiveSnapshot s = service.live(id(ctx), monitor);
            ctx.json(new LiveDto(s.quiz().getQuizId(), s.quiz().getTitle(), Dtos.time(s.serverNow()),
                    s.rows().stream().map(LiveRowDto::from).toList()));
        });
        registerLiveSocket(config, sessions, monitor);

        // class list
        config.routes.get("/api/teacher/students", ctx ->
                ctx.json(service.students().stream().map(StudentDto::from).toList()));
        config.routes.post("/api/teacher/students", ctx -> {
            StudentRequest s = body(ctx, StudentRequest.class);
            ctx.status(201).json(StudentDto.from(service.addStudent(s.studentId(), s.name())));
        });
        config.routes.post("/api/teacher/students/import", ctx ->
                ctx.json(Map.of("message", service.importClassList(body(ctx, CsvRequest.class).csv()))));
        config.routes.delete("/api/teacher/students/{id}", ctx -> {
            service.removeStudent(ctx.pathParam("id"));
            ctx.json(Map.of("deleted", true));
        });
    }

    // ws://<host>:8080/ws/teacher: the server PUSHES every LiveEvent as JSON to every open Live page.
    // Checked on connect: same origin (another website can't open it in the teacher's browser) and a valid teacher
    // cookie; checked again before each message (the 8-hour login may run out while the page stays open).
    private static void registerLiveSocket(JavalinConfig config, TeacherSessions sessions, LiveMonitor monitor) {
        Map<String, LiveConnection> open = new ConcurrentHashMap<>();
        monitor.subscribe(event -> {
            String json;
            try {
                json = EVENTS.writeValueAsString(event);
            } catch (Exception e) {
                return;
            }
            open.forEach((id, c) -> {
                synchronized (c) {   // one message at a time per connection
                    try {
                        sessions.check(c.token());
                        c.ctx().send(json);
                    } catch (QuizException expired) {
                        open.remove(id);
                        c.ctx().closeSession(4401, "Please log in as the teacher.");
                    } catch (Exception gone) {
                        open.remove(id);   // the connection broke; the page reconnects by itself
                    }
                }
            });
        });
        config.routes.ws("/ws/teacher", ws -> {
            ws.onConnect(ctx -> {
                String origin = ctx.header("Origin");
                if (origin != null && !origin.equals("http://" + ctx.header("Host"))) {
                    ctx.closeSession(4403, "Wrong origin.");
                    return;
                }
                String token = ctx.cookie(COOKIE);
                try {
                    sessions.check(token);
                } catch (QuizException e) {
                    ctx.closeSession(4401, "Please log in as the teacher.");
                    return;
                }
                ctx.enableAutomaticPings(15, TimeUnit.SECONDS);   // keeps the connection open through quiet minutes
                open.put(ctx.sessionId(), new LiveConnection(ctx, token));
            });
            ws.onClose(ctx -> open.remove(ctx.sessionId()));
            ws.onError(ctx -> open.remove(ctx.sessionId()));
        });
    }

    private static <T> T body(Context ctx, Class<T> type) throws QuizException {
        try {
            T value = ctx.bodyAsClass(type);
            if (value == null) {
                throw new IllegalArgumentException("empty");
            }
            return value;
        } catch (Exception e) {
            throw new QuizException(QuizException.Kind.INVALID, "The request body is not valid JSON.");
        }
    }

    private static int id(Context ctx) throws QuizException {
        try {
            return Integer.parseInt(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new QuizException(QuizException.Kind.INVALID, "Not a number: " + ctx.pathParam("id"));
        }
    }
}
