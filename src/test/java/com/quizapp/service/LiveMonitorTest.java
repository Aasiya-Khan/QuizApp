package com.quizapp.service;

import com.quizapp.model.LiveRow;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ResultRow;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S11: what the Live page is told (events) and how each student's status is decided. Fake school + fake clock.
class LiveMonitorTest {

    private long now = 1_000_000;
    private final List<LiveEvent> events = new ArrayList<>();
    private LiveMonitor monitor;
    private StudentSessions sessions;
    private FakeSchool school;

    @BeforeEach
    void setUp() {
        school = new FakeSchool();
        monitor = new LiveMonitor(() -> now);
        monitor.subscribe(events::add);
        sessions = new StudentSessions(school.service(), monitor);
    }

    private List<String> types() {
        return events.stream().map(LiveEvent::type).toList();
    }

    @Test
    void loginStartAnswerSubmitArePushedInOrder() throws QuizException {
        String token = sessions.login("S101");
        Student ali = sessions.studentFor(token);
        QuizSession s = sessions.start(ali, 1);
        ShuffledQuestion q = s.getQuestions().get(0);
        sessions.saveAnswers(ali, s.getAttemptId(), Map.of(q.getQuestionId(), 'A'));
        sessions.submit(ali, s.getAttemptId(), Map.of(q.getQuestionId(), 'A'));

        assertEquals(List.of("loggedIn", "started", "answered", "submitted"), types());
        LiveEvent started = events.get(1);
        assertEquals(1, started.quizId());
        assertEquals("Ali", started.name());
        assertEquals("2026-12-21T10:35:00", started.deadline());   // 10:05 + 30 min
        assertEquals(1, events.get(2).answered());
        assertEquals(3, events.get(3).total());
    }

    @Test
    void silentFor30SecondsWhileWritingIsDisconnectedOnceThenBack() throws QuizException {
        String token = sessions.login("S101");
        sessions.start(sessions.studentFor(token), 1);
        events.clear();

        now += LiveMonitor.SILENT_MS - 1000;   // 29 s: still fine
        monitor.sweep();
        assertTrue(events.isEmpty());

        now += 2000;                           // 31 s of silence
        monitor.sweep();
        monitor.sweep();                       // said only once
        assertEquals(List.of("disconnected"), types());
        assertFalse(monitor.presence("S101", 1).connected());

        sessions.studentFor(token);            // any request (e.g. the heartbeat) = back again
        assertEquals(List.of("disconnected", "reconnected"), types());
        assertTrue(monitor.presence("S101", 1).connected());
    }

    @Test
    void afterSubmittingNobodyIsReportedDisconnected() throws QuizException {
        String token = sessions.login("S101");
        Student ali = sessions.studentFor(token);
        QuizSession s = sessions.start(ali, 1);
        sessions.submit(ali, s.getAttemptId(), Map.of());
        events.clear();
        now += 10 * LiveMonitor.SILENT_MS;
        monitor.sweep();
        assertTrue(events.isEmpty());
    }

    @Test
    void oneBrokenListenerDoesNotStopTheOthers() throws QuizException {
        LiveMonitor m = new LiveMonitor(() -> now);
        List<LiveEvent> got = new ArrayList<>();
        m.subscribe(e -> { throw new IllegalStateException("connection gone"); });
        m.subscribe(got::add);
        new StudentSessions(school.service(), m).login("S102");
        assertEquals(1, got.size());
    }

    // ---- the status rules (TeacherService.liveRow) ----

    private static final LocalDateTime T0 = FakeSchool.OPENS.plusMinutes(5);   // started 10:05, deadline 10:35

    private LiveRow row(ResultRow attempt, LiveMonitor.Presence p, LocalDateTime at) {
        return TeacherService.liveRow(FakeSchool.QUIZ, new Student("S101", "Ali"), attempt, p, at, FocusSummary.NONE);
    }

    @Test
    void statusRules() {
        LiveMonitor.Presence away = new LiveMonitor.Presence(false, true, 0, 0);
        LiveMonitor.Presence here = new LiveMonitor.Presence(true, true, 2, 0);
        LiveMonitor.Presence silent = new LiveMonitor.Presence(true, false, 2, 0);
        ResultRow writing = new ResultRow(7, "S101", "Ali", null, null, T0, null);
        ResultRow done = new ResultRow(7, "S101", "Ali", 2, 3, T0, T0.plusMinutes(9));

        assertEquals("NOT_STARTED", row(null, away, T0).status());
        assertEquals("LOGGED_IN", row(null, here, T0).status());
        LiveRow w = row(writing, here, T0.plusMinutes(1));
        assertEquals("WRITING", w.status());
        assertEquals(T0.plusMinutes(30), w.deadline());
        assertEquals(2, w.answered());
        assertEquals("DISCONNECTED", row(writing, silent, T0.plusMinutes(1)).status());
        assertEquals("TIME_UP", row(writing, silent, T0.plusMinutes(31)).status(), "after deadline + 30 s grace");
        LiveRow d = row(done, silent, T0.plusMinutes(40));
        assertEquals("SUBMITTED", d.status());
        assertEquals(2, d.score());
        assertNull(d.answered());
    }
}
