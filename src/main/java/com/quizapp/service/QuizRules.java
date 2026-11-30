package com.quizapp.service;

import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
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
        return questions.size() - wrongQuestions(questions, answers).size();
    }

    // The questions answered wrongly or not answered at all, in quiz order.
    public static List<Question> wrongQuestions(List<Question> questions, Map<Integer, Character> answers) {
        List<Question> wrong = new ArrayList<>();
        for (Question q : questions) {
            Character chosen = answers.get(q.getQuestionId());
            boolean correct = chosen != null && Character.toUpperCase(chosen) == q.getCorrectOption();
            if (!correct) {
                wrong.add(q);
            }
        }
        return wrong;
    }
}
