package com.quizapp.service;

import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests for the pure exam rules. No database: every input is made up right here.
class QuizRulesTest {

    // A quiz open from 10:00 to 12:00 on 1 Dec, 30 minutes long.
    private static final LocalDateTime OPENS = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime CLOSES = LocalDateTime.of(2026, 12, 1, 12, 0);
    private static final Quiz QUIZ = new Quiz(1, "Java Basics", "Java", OPENS, CLOSES, 30);

    private static final List<Question> QUESTIONS = List.of(
            new Question(1, 1, "Q1", "a", "b", "c", "d", 'B'),
            new Question(2, 1, "Q2", "a", "b", "c", "d", 'C'),
            new Question(3, 1, "Q3", "a", "b", "c", "d", 'D'));

    // ---- status: not open yet / open / closed ----

    @Test
    void beforeOpeningTimeIsNotOpenYet() {
        assertEquals(QuizStatus.NOT_OPEN_YET, QuizRules.status(QUIZ, OPENS.minusMinutes(1)));
    }

    @Test
    void exactlyAtOpeningTimeIsOpen() {
        assertEquals(QuizStatus.OPEN, QuizRules.status(QUIZ, OPENS));
    }

    @Test
    void betweenOpenAndCloseIsOpen() {
        assertEquals(QuizStatus.OPEN, QuizRules.status(QUIZ, OPENS.plusHours(1)));
    }

    @Test
    void exactlyAtClosingTimeIsClosed() {
        assertEquals(QuizStatus.CLOSED, QuizRules.status(QUIZ, CLOSES));
    }

    @Test
    void afterClosingTimeIsClosed() {
        assertEquals(QuizStatus.CLOSED, QuizRules.status(QUIZ, CLOSES.plusDays(1)));
    }

    // ---- deadline: start + duration, capped at closing time ----

    @Test
    void deadlineIsStartPlusDuration() {
        LocalDateTime start = OPENS.plusMinutes(5);                       // 10:05
        assertEquals(start.plusMinutes(30), QuizRules.deadline(QUIZ, start));   // 10:35
    }

    @Test
    void lateStarterGetsCutOffAtClosingTime() {
        LocalDateTime start = CLOSES.minusMinutes(10);                    // 11:50
        assertEquals(CLOSES, QuizRules.deadline(QUIZ, start));            // 12:00, not 12:20
    }

    // ---- late submission: deadline + grace period ----

    @Test
    void submitWithinGracePeriodIsNotLate() {
        LocalDateTime deadline = OPENS.plusMinutes(30);
        assertFalse(QuizRules.isLate(deadline, deadline.plusSeconds(QuizRules.GRACE_SECONDS)));
    }

    @Test
    void submitAfterGracePeriodIsLate() {
        LocalDateTime deadline = OPENS.plusMinutes(30);
        assertTrue(QuizRules.isLate(deadline, deadline.plusSeconds(QuizRules.GRACE_SECONDS + 1)));
    }

    // ---- scoring ----

    @Test
    void allCorrectScoresFull() {
        assertEquals(3, QuizRules.score(QUESTIONS, Map.of(1, 'B', 2, 'C', 3, 'D')));
    }

    @Test
    void wrongAnswersScoreZero() {
        assertEquals(1, QuizRules.score(QUESTIONS, Map.of(1, 'B', 2, 'A', 3, 'A')));
    }

    @Test
    void unansweredQuestionsScoreZero() {
        assertEquals(1, QuizRules.score(QUESTIONS, Map.of(2, 'C')));
        assertEquals(0, QuizRules.score(QUESTIONS, Map.of()));
    }

    @Test
    void lowercaseAnswerStillCounts() {
        assertEquals(1, QuizRules.score(QUESTIONS, Map.of(1, 'b')));
    }

    // ---- live status text (S4-01) ----

    @Test
    void notOpenYetCountsDownInMinutesAndSeconds() {
        assertEquals("Opens in 01:59", QuizRules.statusText(QUIZ, OPENS.minusSeconds(119)));
    }

    @Test
    void openCountsDownToClosing() {
        assertEquals("Open, closes in 1:59:30", QuizRules.statusText(QUIZ, OPENS.plusSeconds(30)));
        assertEquals("Open, closes in 00:05", QuizRules.statusText(QUIZ, CLOSES.minusSeconds(5)));
    }

    @Test
    void statusTextSwitchesExactlyAtOpeningAndClosing() {
        assertEquals("Opens in 00:01", QuizRules.statusText(QUIZ, OPENS.minusSeconds(1)));
        assertTrue(QuizRules.statusText(QUIZ, OPENS).startsWith("Open, closes in"));
        assertEquals("Closed", QuizRules.statusText(QUIZ, CLOSES));
    }

    @Test
    void countdownRoundsUpSoItNeverShowsZeroTooEarly() {
        assertEquals("00:01", QuizRules.countdown(Duration.ofMillis(200)));
    }

    @Test
    void serverClockRemembersHowFarTheLaptopIsOff() {
        // Laptop says 10:00, server says 10:03: the laptop is 3 minutes slow.
        ServerClock clock = new ServerClock(OPENS.plusMinutes(3), OPENS);
        assertEquals(Duration.ofMinutes(3), clock.getOffset());
    }
}
