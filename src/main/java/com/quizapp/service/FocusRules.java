package com.quizapp.service;

import com.quizapp.model.FocusEvent;
import com.quizapp.model.Quiz;

import java.time.Duration;
import java.time.LocalDateTime;

// S12: the rules for "the student left the test". Pure Java, no database, so they are easy to test.
// Students MAY leave; nothing is blocked or submitted. Every time away of more than 2 seconds becomes a flag
// ("suspected cheating") that the teacher looks at. A flag is evidence, not proof.
public final class FocusRules {

    // THE threshold, in one place: 2 seconds or less is ignored (a system popup can steal focus for a moment).
    public static final long MAX_IGNORED_MS = 2000;

    private FocusRules() { }

    // Turns what the student's device reports into a flag in SERVER time, or null if it is ignored (2 s or less).
    // leftAt, backAt and sentAt are times on the DEVICE's clock (milliseconds since 1970), which may be wrong.
    // Only DIFFERENCES between them are trusted: "came back 3 s before sending, was away 20 s". The server then
    // puts those differences onto its own clock: back = server now - 3 s, left = back - 20 s.
    // The time away counts only until the attempt's deadline, and never from before the attempt could start.
    public static FocusEvent toEvent(int attemptId, Quiz quiz, LocalDateTime deadline,
                                     Long leftAt, Long backAt, Long sentAt, LocalDateTime serverNow)
            throws QuizException {
        if (leftAt == null || backAt == null) {
            throw new QuizException(QuizException.Kind.INVALID, "leftAt and backAt are required.");
        }
        if (backAt < leftAt) {
            throw new QuizException(QuizException.Kind.INVALID, "backAt is before leftAt.");
        }
        long sent = sentAt == null ? backAt : Math.max(sentAt, backAt);   // missing: sent the moment they came back
        LocalDateTime back = serverNow.minus(Duration.ofMillis(sent - backAt));
        LocalDateTime left = back.minus(Duration.ofMillis(backAt - leftAt));

        if (back.isAfter(deadline)) {
            back = deadline;                    // after the deadline the attempt is over: that time doesn't count
        }
        LocalDateTime earliest = earliestStart(quiz, deadline);
        if (left.isBefore(earliest)) {
            left = earliest;                    // guards against a broken leftAt such as 0 (= 1970)
        }
        long awayMs = Duration.between(left, back).toMillis();
        if (awayMs <= MAX_IGNORED_MS) {
            return null;
        }
        return new FocusEvent(attemptId, left, back, (int) Math.round(awayMs / 1000.0));
    }

    // No attempt can have started before this: deadline minus the duration (timed quiz), and never before it opens.
    static LocalDateTime earliestStart(Quiz quiz, LocalDateTime deadline) {
        if (!quiz.hasTimeLimit()) {
            return quiz.getOpensAt();
        }
        LocalDateTime start = deadline.minusMinutes(quiz.getDurationMinutes());
        return start.isBefore(quiz.getOpensAt()) ? quiz.getOpensAt() : start;
    }
}
