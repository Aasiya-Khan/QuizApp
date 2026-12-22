package com.quizapp.service;

import com.quizapp.model.FocusSummary;
import com.quizapp.model.QuizSession;
import com.quizapp.model.Student;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

// S11: the server's live view of the class. StudentSessions tells it what students do (log in, start, answer,
// submit, and "seen" on every request); it remembers who is writing and when each one was last seen, and pushes a
// LiveEvent to every listener (the teacher's WebSocket connections).
// "Disconnected" = writing, but no request for 30 s (phone pages and the desktop app send a heartbeat every 10 s).
public class LiveMonitor {

    public static final long SILENT_MS = 30_000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    // What we know about an attempt that is being written right now.
    private static final class Writing {
        final int quizId;
        final int attemptId;
        volatile long lastSeen;
        volatile boolean connected = true;
        volatile int answered;

        Writing(int quizId, int attemptId, long now) {
            this.quizId = quizId;
            this.attemptId = attemptId;
            this.lastSeen = now;
        }
    }

    // What the Live page needs per student, from memory (the database has the rest).
    public record Presence(boolean loggedIn, boolean connected, int answered, long lastSeenMs) { }

    private final LongSupplier clock;
    private final Set<String> loggedIn = ConcurrentHashMap.newKeySet();
    private final Map<String, Writing> writing = new ConcurrentHashMap<>();   // key: studentId
    private final Map<String, Long> lastSeen = new ConcurrentHashMap<>();
    private final List<Consumer<LiveEvent>> listeners = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService sweeper;

    public LiveMonitor() {
        this(System::currentTimeMillis);
    }

    public LiveMonitor(LongSupplier clock) {
        this.clock = clock;
    }

    public void subscribe(Consumer<LiveEvent> listener) {
        listeners.add(listener);
    }

    public void unsubscribe(Consumer<LiveEvent> listener) {
        listeners.remove(listener);
    }

    // Checks for silent students every 5 seconds (the real server; tests call sweep() themselves).
    public synchronized void startSweeping() {
        if (sweeper == null) {
            sweeper = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "live-monitor");
                t.setDaemon(true);
                return t;
            });
            sweeper.scheduleAtFixedRate(this::sweep, 5, 5, TimeUnit.SECONDS);
        }
    }

    // ---- told by StudentSessions ----

    void loggedIn(Student s) {
        loggedIn.add(s.getStudentId());
        lastSeen.put(s.getStudentId(), clock.getAsLong());
        emit(LiveEvent.loggedIn(s.getStudentId(), s.getName()));
    }

    void started(Student s, QuizSession session) {
        writing.put(s.getStudentId(), new Writing(session.getQuiz().getQuizId(), session.getAttemptId(), clock.getAsLong()));
        emit(LiveEvent.started(session.getQuiz().getQuizId(), s.getStudentId(), s.getName(), session.getAttemptId(),
                session.getDeadline().format(TIME)));
    }

    void answered(Student s, int count) {
        Writing w = writing.get(s.getStudentId());
        if (w != null) {
            w.answered = count;
            emit(LiveEvent.answered(w.quizId, s.getStudentId(), w.attemptId, count));
        }
    }

    void submitted(Student s, QuizSession session, int score, int total) {
        writing.remove(s.getStudentId());
        emit(LiveEvent.submitted(session.getQuiz().getQuizId(), s.getStudentId(), s.getName(), session.getAttemptId(),
                score, total));
    }

    // S12: a new "left the test" flag; the event carries the attempt's totals so far.
    void focus(Student s, QuizSession session, FocusSummary summary) {
        emit(LiveEvent.focus(session.getQuiz().getQuizId(), s.getStudentId(), session.getAttemptId(),
                summary.count(), summary.totalSeconds()));
    }

    // Any request with the student's token: still there. A student who was "disconnected" is back.
    void seen(String studentId) {
        long now = clock.getAsLong();
        lastSeen.put(studentId, now);
        Writing w = writing.get(studentId);
        if (w != null) {
            w.lastSeen = now;
            if (!w.connected) {
                w.connected = true;
                emit(LiveEvent.connection(true, w.quizId, studentId, w.attemptId));
            }
        }
    }

    // ---- checks and answers ----

    // Marks writing students who have been silent for 30 s as disconnected (once each).
    public void sweep() {
        long now = clock.getAsLong();
        writing.forEach((studentId, w) -> {
            if (w.connected && now - w.lastSeen > SILENT_MS) {
                w.connected = false;
                emit(LiveEvent.connection(false, w.quizId, studentId, w.attemptId));
            }
        });
    }

    // For the Live snapshot: what memory knows about this student (for this quiz).
    public Presence presence(String studentId, int quizId) {
        Writing w = writing.get(studentId);
        boolean writingThis = w != null && w.quizId == quizId;
        Long seen = lastSeen.get(studentId);
        return new Presence(loggedIn.contains(studentId), !writingThis || w.connected, writingThis ? w.answered : 0,
                seen == null ? 0 : seen);
    }

    public long now() {
        return clock.getAsLong();
    }

    private void emit(LiveEvent event) {
        for (Consumer<LiveEvent> l : listeners) {
            try {
                l.accept(event);
            } catch (RuntimeException e) {
                // one broken connection must not stop the others
            }
        }
    }
}
