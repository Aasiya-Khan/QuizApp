package com.quizapp.api;

import com.quizapp.dao.HostSettingsDAO;
import com.quizapp.net.ClassAnnouncer;
import com.quizapp.net.DiscoveryMessage;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;
import com.quizapp.service.StudentSessions;
import io.javalin.Javalin;

import java.io.IOException;
import java.net.SocketException;
import java.util.List;

// S7 "Host a class": runs the same API server as ApiServerMain, but inside the desktop app,
// so the teacher doesn't need a terminal. The database (H2 or MySQL) is opened by the same app.
public class HostServer {

    public static final int PORT = ApiServerMain.PORT;   // 8080

    private Javalin app;
    private ClassAnnouncer announcer;                       // S8: tells the network "a class is here"
    private final HostSettingsDAO settings = new HostSettingsDAO();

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
        announcer = new ClassAnnouncer(className(), PORT);
        try {
            announcer.start();
        } catch (SocketException e) {
            announcer = null;   // no broadcast possible: students can still type the IP or scan the QR code
        }
    }

    // S8: the class name students see in their list: the saved one, or "Class of <user name>".
    public String className() {
        try {
            String saved = settings.className();
            if (saved != null && !saved.isBlank()) {
                return saved;
            }
        } catch (IOException e) {
            // use the default
        }
        return "Class of " + System.getProperty("user.name", "the teacher");
    }

    // S8: rename the class; saved for next time and announced from the next broadcast (within 2 seconds).
    public String rename(String name) throws QuizException {
        String clean = DiscoveryMessage.of(name, "0.0.0.0", PORT).className();
        try {
            settings.saveClassName(clean);
        } catch (IOException e) {
            throw new QuizException("Cannot save the class name: " + e.getMessage());
        }
        if (announcer != null) {
            announcer.setClassName(clean);
        }
        return clean;
    }

    public boolean isAnnouncing() {
        return announcer != null;
    }

    public void stop() {
        if (announcer != null) {
            announcer.stop();
            announcer = null;
        }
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
