package com.quizapp.api;

import com.quizapp.model.Quiz;
import com.quizapp.model.QuizSession;
import com.quizapp.model.QuizStatus;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;
import com.quizapp.service.StudentSessions;
import com.quizapp.service.TeacherService;
import com.quizapp.service.TeacherSessions;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// API layer (v2): the "front door" of the restaurant. It receives HTTP requests from other devices,
// passes them to the Service (chef), and sends the answer back as JSON.
// It holds no exam rules: it reads the request, asks the Service, and copies the answer into a DTO.
// Only this server needs the database password; students' devices only talk HTTP to it.
public class ApiServerMain {

    static final int PORT = 8080;
    static final String ALL_INTERFACES = "0.0.0.0";   // listen on Wi-Fi/hotspot too, not only on localhost

    public static void main(String[] args) {
        QuizService service = new QuizService();
        Javalin app = createApp(service, new StudentSessions(service));
        app.start(ALL_INTERFACES, PORT);
        printAddresses();
    }

    // Builds the server and its routes (URL -> code to run) without starting it.
    public static Javalin createApp(QuizService service, StudentSessions sessions) {
        return createApp(service, sessions, new TeacherSessions(), new TeacherService());
    }

    // S9: the same, plus the teacher dashboard's API (/api/teacher/*) with its own login.
    public static Javalin createApp(QuizService service, StudentSessions sessions,
                                    TeacherSessions teacherSessions, TeacherService teacherService) {
        sessions.monitor().startSweeping();   // S11: notice students who went silent
        return Javalin.create(config -> {
            config.startup.showJavalinBanner = false;   // keep the server window (and test output) short

            // S10: the phone page. http://<ip>:8080/ serves src/main/resources/web/index.html (+ style.css, app.js)
            // from inside the jar. no-cache: a phone always checks for a newer version instead of using an old copy.
            config.staticFiles.add(files -> {
                files.hostedPath = "/";
                files.directory = "/web";
                files.location = Location.CLASSPATH;
                files.headers = Map.of("Cache-Control", "no-cache", "X-Content-Type-Options", "nosniff");
            });
            config.routes.get("/api/health", ctx -> ctx.json(Map.of("status", "ok")));
            config.routes.get("/api/time", ctx -> ctx.json(new Dtos.TimeDto(Dtos.time(service.serverClock().now()))));

            // S6: the student flow. Everything except login needs "Authorization: Bearer <token>".
            config.routes.post("/api/login", ctx -> {
                Dtos.LoginRequest body = body(ctx, Dtos.LoginRequest.class);
                String token = sessions.login(body.studentId());
                Student s = sessions.studentFor(token);
                ctx.json(new Dtos.LoginResponse(token, s.getStudentId(), s.getName()));
            });
            // S11: "I'm still here" from a student's page or app every 10 s while writing (see LiveMonitor).
            config.routes.post("/api/heartbeat", ctx -> {
                student(ctx, sessions);   // checking the token already tells the LiveMonitor "seen"
                ctx.json(Map.of("ok", true));
            });
            config.routes.get("/api/quizzes", ctx -> {
                Student s = student(ctx, sessions);
                ctx.json(quizList(service, sessions.submittedQuizIds(s)));
            });
            config.routes.post("/api/quizzes/{id}/start", ctx -> {
                Student s = student(ctx, sessions);
                QuizSession session = sessions.start(s, intParam(ctx, "id"));
                QuizDto quiz = QuizDto.from(session.getQuiz(), QuizStatus.OPEN, false);   // it just started, so it's open
                ctx.json(Dtos.StartResponse.from(session, quiz, sessions.savedAnswers(s, session.getAttemptId())));
            });
            config.routes.put("/api/attempts/{id}/answers", ctx -> {
                Student s = student(ctx, sessions);
                Dtos.SubmitRequest body = body(ctx, Dtos.SubmitRequest.class);
                ctx.json(new Dtos.SavedDto(sessions.saveAnswers(s, intParam(ctx, "id"), letters(body.answers()))));
            });
            config.routes.post("/api/attempts/{id}/submit", ctx -> {
                Student s = student(ctx, sessions);
                Dtos.SubmitRequest body = body(ctx, Dtos.SubmitRequest.class);
                ctx.json(Dtos.ResultDto.from(sessions.submit(s, intParam(ctx, "id"), letters(body.answers()))));
            });
            // S12: the student left the test and is back. {"recorded": false} = ignored (2 s or less, or submitted).
            config.routes.post("/api/attempts/{id}/focus-events", ctx -> {
                Student s = student(ctx, sessions);
                Dtos.FocusEventRequest body = body(ctx, Dtos.FocusEventRequest.class);
                ctx.json(Map.of("recorded", sessions.recordFocusEvent(s, intParam(ctx, "id"),
                        body.leftAt(), body.backAt(), body.sentAt())));
            });
            config.routes.get("/api/attempts/{id}/result", ctx -> {
                Student s = student(ctx, sessions);
                ctx.json(Dtos.ResultDto.from(sessions.result(s, intParam(ctx, "id"))));
            });

            TeacherApi.register(config, teacherSessions, teacherService, sessions.monitor());   // S9 + S11 Live

            ApiErrors.register(config);   // friendly {"error": "..."} answers instead of stack traces
        });
    }

    // All quizzes with their status. The Service asks MySQL for NOW() once and decides each status,
    // exactly like the desktop app's quiz list; this layer only puts the answer into DTOs.
    static List<QuizDto> quizList(QuizService service, Set<Integer> submittedQuizIds) throws QuizException {
        List<Quiz> quizzes = service.listQuizzes();
        List<QuizStatus> statuses = service.statusesOf(quizzes);
        List<QuizDto> result = new ArrayList<>();
        for (int i = 0; i < quizzes.size(); i++) {
            Quiz q = quizzes.get(i);
            result.add(QuizDto.from(q, statuses.get(i), submittedQuizIds.contains(q.getQuizId())));
        }
        return result;
    }

    // "Authorization: Bearer 3f2b..." -> the logged-in student, or 401.
    static Student student(Context ctx, StudentSessions sessions) throws QuizException {
        String header = ctx.header("Authorization");
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : null;
        return sessions.studentFor(token);
    }

    // The request's JSON body as a DTO, or 400 if it isn't valid JSON.
    private static <T> T body(Context ctx, Class<T> type) throws QuizException {
        try {
            T value = ctx.bodyAsClass(type);
            if (value == null) {
                throw new IllegalArgumentException("empty body");
            }
            return value;
        } catch (Exception e) {
            throw new QuizException(QuizException.Kind.INVALID, "The request body is not valid JSON.");
        }
    }

    // A number in the URL, e.g. 7 in /api/quizzes/7/start, or 400.
    private static int intParam(Context ctx, String name) throws QuizException {
        try {
            return Integer.parseInt(ctx.pathParam(name));
        } catch (NumberFormatException e) {
            throw new QuizException(QuizException.Kind.INVALID, "Not a number: " + ctx.pathParam(name));
        }
    }

    // {"12":"B"} -> {12='B'}. Each answer must be one letter; StudentSessions checks it is A-D.
    static Map<Integer, Character> letters(Map<Integer, String> answers) throws QuizException {
        Map<Integer, Character> result = new HashMap<>();
        if (answers == null) {
            return result;
        }
        for (Map.Entry<Integer, String> e : answers.entrySet()) {
            String v = e.getValue();
            if (v == null || v.trim().length() != 1) {
                throw new QuizException(QuizException.Kind.INVALID,
                        "Invalid answer for question " + e.getKey() + ": use A, B, C or D.");
            }
            result.put(e.getKey(), v.trim().charAt(0));
        }
        return result;
    }

    // Prints the URLs other devices on the same network can use, e.g. http://10.82.134.103:8080/api/health
    private static void printAddresses() {
        System.out.println();
        System.out.println("QuizApp API is running. Open one of these:");
        System.out.println("  This Mac:      http://localhost:" + PORT + "/api/health");
        for (String ip : lanAddresses()) {
            System.out.println("  Other devices: http://" + ip + ":" + PORT + "/api/health"
                    + "   (students type " + ip + " as Server IP)");
        }
        System.out.println("Press Ctrl+C to stop.");
    }

    // The IPv4 addresses of this computer on its networks (Wi-Fi, hotspot), skipping 127.0.0.1.
    public static List<String> lanAddresses() {
        List<String> ips = new ArrayList<>();
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback()) {
                    continue;
                }
                for (InetAddress address : Collections.list(nic.getInetAddresses())) {
                    if (address instanceof Inet4Address) {
                        ips.add(address.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            // no network information: we simply print no LAN address
        }
        return ips;
    }
}
