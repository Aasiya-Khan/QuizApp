package com.quizapp.api;

import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;
import com.quizapp.service.StudentSessions;
import io.javalin.Javalin;

import java.util.List;

// S7 "Host a class": runs the same API server as ApiServerMain, but inside the desktop app,
// so the teacher doesn't need a terminal. The database (H2 or MySQL) is opened by the same app.
public class HostServer {

    public static final int PORT = ApiServerMain.PORT;   // 8080

    private Javalin app;

    // Opens the database first (a clear message if that fails), then starts listening on every network.
    public void start() throws QuizException {
        QuizService service = new QuizService();
        service.serverClock();   // first query: H2 creates its tables now; fails clearly if the database can't open
        Javalin server = ApiServerMain.createApp(service, new StudentSessions(service));
        try {
            server.start(ApiServerMain.ALL_INTERFACES, PORT);
        } catch (RuntimeException e) {
            throw new QuizException(QuizException.Kind.CONFLICT, "Cannot start the server on port " + PORT
                    + ". Is another QuizApp (or ApiServerMain) already hosting on this computer?");
        }
        app = server;
    }

    public void stop() {
        if (app != null) {
            app.stop();
            app = null;
        }
    }

    public boolean isRunning() {
        return app != null;
    }

    // S10: what a phone types in its browser, e.g. http://10.69.126.103:8080 (the student page is at "/").
    public static String phoneUrl(String ip) {
        return "http://" + ip + ":" + PORT;
    }

    // The addresses students can type, best first. 169.254.x.x ("no network found" addresses) are left out.
    public static List<String> addresses() {
        return ApiServerMain.lanAddresses().stream().filter(ip -> !ip.startsWith("169.254.")).toList();
    }
}
