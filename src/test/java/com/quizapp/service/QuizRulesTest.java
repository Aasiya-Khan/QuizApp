package com.quizapp.service;

import com.quizapp.model.AnswerReview;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import com.quizapp.model.ShuffledQuestion;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void quizWithoutTimeLimitOnlyEndsAtClosingTime() {
        Quiz noLimit = new Quiz(2, "Relaxed", "GK", OPENS, OPENS.plusYears(5), Quiz.NO_TIME_LIMIT);
        assertFalse(noLimit.hasTimeLimit());
        assertTrue(QUIZ.hasTimeLimit());
        assertEquals(OPENS.plusYears(5), QuizRules.deadline(noLimit, OPENS));   // longer than 999999 minutes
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

    // ---- shuffling (S4-02) ----
    // Each test tries 50 different shuffles (seeds 0..49), so it isn't lucky with one order.

    @Test
    void shuffledQuizStillScoresCorrectly() {
        for (int seed = 0; seed < 50; seed++) {
            List<ShuffledQuestion> shown = QuizRules.shuffle(QUESTIONS, new Random(seed));
            Map<Integer, Character> allRight = new HashMap<>();
            Map<Integer, Character> allWrong = new HashMap<>();
            for (ShuffledQuestion q : shown) {
                char correct = q.getQuestion().getCorrectOption();
                char wrong = correct == 'A' ? 'B' : 'A';
                // The student clicks wherever the option APPEARS on screen.
                allRight.put(q.getQuestionId(), q.screenLetter(correct));
                allWrong.put(q.getQuestionId(), q.screenLetter(wrong));
            }
            List<Question> originals = QuizRules.originals(shown);
            assertEquals(3, QuizRules.score(originals, QuizRules.toOriginalAnswers(shown, allRight)));
            assertEquals(0, QuizRules.score(originals, QuizRules.toOriginalAnswers(shown, allWrong)));
        }
    }

    @Test
    void shuffleKeepsEveryQuestionAndEveryOption() {
        for (int seed = 0; seed < 50; seed++) {
            List<ShuffledQuestion> shown = QuizRules.shuffle(QUESTIONS, new Random(seed));
            assertEquals(QUESTIONS.size(), shown.size());
            Set<Integer> ids = new HashSet<>();
            for (ShuffledQuestion q : shown) {
                ids.add(q.getQuestionId());
                Set<String> options = new HashSet<>();
                for (int i = 0; i < 4; i++) {
                    options.add(q.getOptionText(i));
                }
                assertEquals(Set.of("a", "b", "c", "d"), options);   // same 4 options, none lost or doubled
            }
            assertEquals(Set.of(1, 2, 3), ids);                        // every question still there, once
        }
    }

    @Test
    void shuffleReallyChangesTheOrder() {
        Set<String> orders = new HashSet<>();
        for (int seed = 0; seed < 50; seed++) {
            StringBuilder order = new StringBuilder();
            for (ShuffledQuestion q : QuizRules.shuffle(QUESTIONS, new Random(seed))) {
                order.append(q.getQuestionId()).append(q.getOptionText(0));
            }
            orders.add(order.toString());
        }
        assertTrue(orders.size() > 1);   // not the same order every time
    }

    @Test
    void sameSeedGivesSameOrder() {
        // Why a resumed attempt (same attempt ID = same seed) sees the same order again.
        ShuffledQuestion first = QuizRules.shuffle(QUESTIONS, new Random(7)).get(0);
        ShuffledQuestion again = QuizRules.shuffle(QUESTIONS, new Random(7)).get(0);
        assertEquals(first.getQuestionId(), again.getQuestionId());
        assertEquals(first.getOptionText(0), again.getOptionText(0));
    }

    // ---- result screen (S4-03) ----

    @Test
    void messageFollowsThePercentage() {
        assertEquals("Excellent!", QuizRules.message(100));
        assertEquals("Excellent!", QuizRules.message(80));
        assertEquals("Good job!", QuizRules.message(79));
        assertEquals("Good job!", QuizRules.message(50));
        assertEquals("Keep practising!", QuizRules.message(49));
        assertEquals("Keep practising!", QuizRules.message(0));
    }

    @Test
    void percentRoundsDown() {
        assertEquals(77, QuizRules.percent(7, 9));    // 77.7% -> 77, never shown better than it is
        assertEquals(80, QuizRules.percent(4, 5));
        assertEquals(0, QuizRules.percent(0, 0));     // no questions: no division by zero
    }

    @Test
    void reviewShowsRightWrongAndUnansweredWithOnScreenLetters() {
        List<ShuffledQuestion> shown = List.of(
                new ShuffledQuestion(QUESTIONS.get(0), new char[]{'C', 'A', 'D', 'B'}),   // correct B -> screen D
                new ShuffledQuestion(QUESTIONS.get(1), new char[]{'A', 'B', 'C', 'D'}),   // correct C -> screen C
                new ShuffledQuestion(QUESTIONS.get(2), new char[]{'D', 'C', 'B', 'A'}));  // correct D -> screen A
        // Q1 right (clicked D on screen), Q2 wrong (clicked A), Q3 not answered.
        List<AnswerReview> r = QuizRules.review(shown, Map.of(1, 'D', 2, 'A'), true);

        assertTrue(r.get(0).isCorrect());
        assertEquals('D', (char) r.get(0).getChosenLetter());
        assertEquals("b", r.get(0).getChosenText());      // original option B's text

        assertFalse(r.get(1).isCorrect());
        assertEquals('A', (char) r.get(1).getChosenLetter());
        assertEquals('C', (char) r.get(1).getCorrectLetter());
        assertEquals("c", r.get(1).getCorrectText());

        assertFalse(r.get(2).isCorrect());
        assertFalse(r.get(2).isAnswered());
        assertNull(r.get(2).getChosenText());
        assertEquals('A', (char) r.get(2).getCorrectLetter());   // original D is shown first

        assertEquals(List.of(1, 2, 3), List.of(r.get(0).getNumber(), r.get(1).getNumber(), r.get(2).getNumber()));
    }

    // ---- correct answers hidden until the quiz closes (S4-04) ----

    @Test
    void answersVisibleOnlyOnceTheQuizHasClosed() {
        assertFalse(QuizRules.answersVisible(QUIZ, OPENS.plusMinutes(30)));
        assertFalse(QuizRules.answersVisible(QUIZ, CLOSES.minusSeconds(1)));
        assertTrue(QuizRules.answersVisible(QUIZ, CLOSES));
    }

    @Test
    void hiddenReviewKeepsRightAndWrongButLeavesOutTheCorrectAnswer() {
        List<ShuffledQuestion> shown = List.of(
                new ShuffledQuestion(QUESTIONS.get(0), new char[]{'A', 'B', 'C', 'D'}),
                new ShuffledQuestion(QUESTIONS.get(1), new char[]{'A', 'B', 'C', 'D'}));
        List<AnswerReview> r = QuizRules.review(shown, Map.of(1, 'B', 2, 'A'), false);
        assertTrue(r.get(0).isCorrect());                 // ✓ still shown
        assertFalse(r.get(1).isCorrect());                // ✗ still shown
        assertEquals("a", r.get(1).getChosenText());      // the student's own answer is still shown
        assertFalse(r.get(1).isCorrectAnswerShown());
        assertNull(r.get(1).getCorrectLetter());          // not even sent to the screen
        assertNull(r.get(1).getCorrectText());
    }
}
