package com.quizapp.service;

import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

// The exam rules as pure functions: same inputs -> same answer, no database, no clock.
// That makes every rule easy to unit-test (see QuizRulesTest).
public final class QuizRules {

    // Extra seconds allowed after the deadline, for the auto-submit to reach the server.
    public static final int GRACE_SECONDS = 30;

    private QuizRules() { }   // only static methods; nobody needs a QuizRules object

    // Open from opens_at (inclusive) until closes_at (exclusive).
    public static QuizStatus status(Quiz quiz, LocalDateTime now) {
        if (now.isBefore(quiz.getOpensAt())) {
            return QuizStatus.NOT_OPEN_YET;
        }
        if (now.isBefore(quiz.getClosesAt())) {
            return QuizStatus.OPEN;
        }
        return QuizStatus.CLOSED;
    }

    // The text for the Status column of the quiz list, e.g.
    // "Opens in 01:59", "Open, closes in 1:45:12" or "Closed".
    public static String statusText(Quiz quiz, LocalDateTime now) {
        switch (status(quiz, now)) {
            case NOT_OPEN_YET: return "Opens in " + countdown(Duration.between(now, quiz.getOpensAt()));
            case OPEN:         return "Open, closes in " + countdown(Duration.between(now, quiz.getClosesAt()));
            default:           return "Closed";
        }
    }

    // Under an hour: mm:ss (e.g. 01:59). An hour or more: h:mm:ss (e.g. 26:30:00).
    // Seconds are rounded UP, so it never shows 00:00 while the quiz is still not open.
    static String countdown(Duration left) {
        long seconds = (left.toMillis() + 999) / 1000;
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }

    // Start time + duration, but never later than the quiz's closing time.
    public static LocalDateTime deadline(Quiz quiz, LocalDateTime startedAt) {
        LocalDateTime end = startedAt.plusMinutes(quiz.getDurationMinutes());
        return end.isBefore(quiz.getClosesAt()) ? end : quiz.getClosesAt();
    }

    // True if the answers arrived after the deadline plus the grace period.
    public static boolean isLate(LocalDateTime deadline, LocalDateTime now) {
        return now.isAfter(deadline.plusSeconds(GRACE_SECONDS));
    }

    // One mark per correct answer. answers maps question_id -> chosen letter;
    // an unanswered question is simply missing from the map and scores 0.
    public static int score(List<Question> questions, Map<Integer, Character> answers) {
        int score = 0;
        for (Question q : questions) {
            Character chosen = answers.get(q.getQuestionId());
            if (chosen != null && Character.toUpperCase(chosen) == q.getCorrectOption()) {
                score++;
            }
        }
        return score;
    }
}
