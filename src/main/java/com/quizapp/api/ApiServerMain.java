package com.quizapp.api;

import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;
import io.javalin.Javalin;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// API layer (v2): the "front door" of the restaurant. It receives HTTP requests from other devices,
// passes them to the same QuizService (chef) the desktop app uses, and sends the answer back as JSON.
// Start it with its own main method; the desktop app (com.quizapp.Main) is not changed.
public class ApiServerMain {

    static final int PORT = 8080;
    static final String ALL_INTERFACES = "0.0.0.0";   // listen on Wi-Fi/hotspot too, not only on localhost

    public static void main(String[] args) {
        Javalin app = createApp(new QuizService());
        app.start(ALL_INTERFACES, PORT);
        printAddresses();
    }

    // Builds the server and its routes (URL -> code to run) without starting it.
    static Javalin createApp(QuizService service) {
        return Javalin.create(config -> {
            config.routes.get("/api/health", ctx -> ctx.json(Map.of("status", "ok")));
            config.routes.get("/api/quizzes", ctx -> ctx.json(quizList(service)));
            ApiErrors.register(config);   // friendly {"error": "..."} answers instead of stack traces
        });
    }

    // All quizzes with their status. The Service asks MySQL for NOW() once and decides each status,
    // exactly like the desktop app's quiz list; this layer only puts the answer into DTOs.
    static List<QuizDto> quizList(QuizService service) throws QuizException {
        List<Quiz> quizzes = service.listQuizzes();
        List<QuizStatus> statuses = service.statusesOf(quizzes);
        List<QuizDto> result = new ArrayList<>();
        for (int i = 0; i < quizzes.size(); i++) {
            result.add(QuizDto.from(quizzes.get(i), statuses.get(i)));
        }
        return result;
    }

    // Prints the URLs other devices on the same network can use, e.g. http://10.82.134.103:8080/api/health
    private static void printAddresses() {
        System.out.println();
        System.out.println("QuizApp API is running. Open one of these:");
        System.out.println("  This Mac:      http://localhost:" + PORT + "/api/health");
        for (String ip : lanAddresses()) {
            System.out.println("  Other devices: http://" + ip + ":" + PORT + "/api/health   and   /api/quizzes");
        }
        System.out.println("Press Ctrl+C to stop.");
    }

    // The IPv4 addresses of this computer on its networks (Wi-Fi, hotspot), skipping 127.0.0.1.
    static List<String> lanAddresses() {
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
