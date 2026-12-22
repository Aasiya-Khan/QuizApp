package com.quizapp.service;

import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.QuizSession;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S12: "left the test" flags. Fake school (Ali started at 10:05, deadline 10:35; the server clock is then 10:10) + flags in memory.
class FocusEventTest {

    // The phone's clock is one hour WRONG on purpose: only the differences between its times may be used.
    private static final long PHONE_NOW = 5_000_000_000L;

    private FakeSchool school;
    private FakeSchool.FakeFocusEvents flags;
    private final List<LiveEvent> live = new ArrayList<>();
    private StudentSessions sessions;
    private Student ali;
    private QuizSession attempt;

    @BeforeEach
    void setUp() throws QuizException {
        school = new FakeSchool();
        flags = new FakeSchool.FakeFocusEvents();
        LiveMonitor monitor = new LiveMonitor();
        monitor.subscribe(live::add);
        sessions = new StudentSessions(school.service(), monitor, flags);
        ali = sessions.studentFor(sessions.login("S101"));
        attempt = sessions.start(ali, 1);   // started 10:05, deadline 10:35
        school.serverNow = LocalDateTime.of(2026, 12, 21, 10, 10);   // 5 minutes into the attempt
    }

    // Away for 'ms' milliseconds, came back just now, sent at once.
    private boolean away(Student who, long ms) throws QuizException {
        return sessions.recordFocusEvent(who, attempt.getAttemptId(), PHONE_NOW - ms, PHONE_NOW, PHONE_NOW);
    }

    @Test
    void twoSecondsOrLessIsIgnored() throws QuizException {
        assertFalse(away(ali, 500));
        assertFalse(away(ali, FocusRules.MAX_IGNORED_MS));   // exactly 2 s: still a blip
        assertTrue(flags.rows.isEmpty());
    }

    @Test
    void longerIsStoredInServerTime() throws QuizException {
        assertTrue(away(ali, 20_000));
        FocusEvent e = flags.rows.get(0);
        assertEquals(20, e.secondsAway());
        assertEquals(school.serverNow, e.backAt());                 // the server's 10:05, not the phone's clock
        assertEquals(school.serverNow.minusSeconds(20), e.leftAt());
    }

    @Test
    void sentLaterStillUsesWhenTheyCameBack() throws QuizException {
        // came back at PHONE_NOW, but the request only arrived 4 s later (bad Wi-Fi)
        sessions.recordFocusEvent(ali, attempt.getAttemptId(), PHONE_NOW - 10_000, PHONE_NOW, PHONE_NOW + 4_000);
        assertEquals(school.serverNow.minusSeconds(4), flags.rows.get(0).backAt());
        assertEquals(10, flags.rows.get(0).secondsAway());
    }

    @Test
    void anotherStudentsTokenIsRefused() throws QuizException {
        Student sara = sessions.studentFor(sessions.login("S102"));
        QuizException e = assertThrows(QuizException.class, () -> away(sara, 20_000));
        assertEquals(QuizException.Kind.NOT_ALLOWED, e.getKind());
        assertTrue(flags.rows.isEmpty());
    }

    @Test
    void eventsAfterSubmitAreIgnored() throws QuizException {
        sessions.submit(ali, attempt.getAttemptId(), Map.of());
        assertFalse(away(ali, 20_000));
        assertTrue(flags.rows.isEmpty());
    }

    @Test
    void countAndTotalAreCorrectAndPushedLive() throws QuizException {
        away(ali, 5_000);
        away(ali, 1_000);    // ignored
        away(ali, 10_400);   // 10.4 s -> 10
        assertEquals(new FocusSummary(2, 15), flags.summary(attempt.getAttemptId()));
        LiveEvent last = live.get(live.size() - 1);
        assertEquals("focus", last.type());
        assertEquals(2, last.flags());
        assertEquals(15, last.awaySeconds());
        assertEquals(1, live.stream().filter(ev -> ev.type().equals("focus") && ev.flags() == 1).count());
    }

    @Test
    void timeAfterTheDeadlineDoesNotCount() throws QuizException {
        // left at 10:34:00, the phone was locked until 10:50 (deadline 10:35): counted until 10:35 only
        school.serverNow = LocalDateTime.of(2026, 12, 21, 10, 50);
        long sixteenMinutes = 16 * 60_000L;
        assertTrue(away(ali, sixteenMinutes));
        FocusEvent e = flags.rows.get(0);
        assertEquals(attempt.getDeadline(), e.backAt());
        assertEquals(60, e.secondsAway());
    }

    @Test
    void brokenTimesAreRefusedOrLimited() throws QuizException {
        assertThrows(QuizException.class, () ->
                sessions.recordFocusEvent(ali, attempt.getAttemptId(), PHONE_NOW, PHONE_NOW - 1, PHONE_NOW));
        assertThrows(QuizException.class, () ->
                sessions.recordFocusEvent(ali, attempt.getAttemptId(), null, PHONE_NOW, PHONE_NOW));
        // leftAt = 0 (1970): never earlier than the attempt could have started (10:05 = deadline - 30 min)
        sessions.recordFocusEvent(ali, attempt.getAttemptId(), 0L, PHONE_NOW, PHONE_NOW);
        assertEquals(LocalDateTime.of(2026, 12, 21, 10, 5), flags.rows.get(0).leftAt());
        assertEquals(300, flags.rows.get(0).secondsAway());
        assertNull(FocusRules.toEvent(1, FakeSchool.QUIZ, attempt.getDeadline(), 0L, 0L, 0L, school.serverNow));
    }
}
