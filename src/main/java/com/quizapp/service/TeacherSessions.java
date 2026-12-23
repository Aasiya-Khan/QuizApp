package com.quizapp.service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

// S9: who is logged in to the teacher dashboard. Like StudentSessions, but for the teacher:
//   login(password) -> a random token that the API puts in an HttpOnly cookie;
//   every /api/teacher request -> check(token);
//   5 wrong passwords from one device within 5 minutes -> no more tries from THAT device for 5 minutes
//   (stops guessing; counted per device, so a student can't lock the teacher out).
public class TeacherSessions {

    public static final long SESSION_MS = 8 * 60 * 60 * 1000L;   // a school day; then log in again
    public static final int MAX_FAILURES = 5;
    public static final long FAILURE_WINDOW_MS = 5 * 60 * 1000L;

    private final TeacherAccount account;
    private final LongSupplier clock;                              // tests move time forward
    private final Map<String, Long> expiresAt = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> failuresByDevice = new ConcurrentHashMap<>();

    public TeacherSessions() {
        this(new TeacherAccount(), System::currentTimeMillis);
    }

    public TeacherSessions(TeacherAccount account, LongSupplier clock) {
        this.account = account;
        this.clock = clock;
    }

    // device = the IP address the request came from.
    public String login(char[] password, String device) throws QuizException {
        if (account.needsPassword()) {
            throw new QuizException(QuizException.Kind.CONFLICT,
                    "No teacher password yet: open LANtern on the host computer and click Host a class to set one.");
        }
        long now = clock.getAsLong();
        Deque<Long> failures = failuresByDevice.computeIfAbsent(device == null ? "?" : device, d -> new ArrayDeque<>());
        synchronized (failures) {
            while (!failures.isEmpty() && now - failures.peekFirst() > FAILURE_WINDOW_MS) {
                failures.removeFirst();   // forget failures older than 5 minutes
            }
            if (failures.size() >= MAX_FAILURES) {
                throw new QuizException(QuizException.Kind.TOO_MANY,
                        "Too many wrong passwords. Wait 5 minutes and try again.");
            }
        }
        try {
            account.checkPassword(password);
        } catch (QuizException wrong) {
            synchronized (failures) {
                failures.addLast(now);
            }
            throw wrong;
        }
        String token = UUID.randomUUID().toString();
        expiresAt.put(token, now + SESSION_MS);
        return token;
    }

    // Throws NOT_LOGGED_IN unless the token is a current teacher session.
    public void check(String token) throws QuizException {
        Long until = token == null ? null : expiresAt.get(token);
        if (until == null || clock.getAsLong() > until) {
            if (token != null) {
                expiresAt.remove(token);
            }
            throw new QuizException(QuizException.Kind.NOT_LOGGED_IN, "Please log in as the teacher.");
        }
    }

    public void logout(String token) {
        if (token != null) {
            expiresAt.remove(token);
        }
    }
}
