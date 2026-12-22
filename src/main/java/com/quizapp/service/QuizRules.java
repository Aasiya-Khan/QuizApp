package com.quizapp.service;

import com.quizapp.model.AnswerReview;
import com.quizapp.model.GivenAnswer;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import com.quizapp.model.ShuffledQuestion;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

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
    // No time limit: the closing time is the only deadline.
    public static LocalDateTime deadline(Quiz quiz, LocalDateTime startedAt) {
        if (!quiz.hasTimeLimit()) {
            return quiz.getClosesAt();
        }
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

    // S12: the answers to store, one per ANSWERED question: original letter + right or wrong.
    public static List<GivenAnswer> givenAnswers(List<Question> questions, Map<Integer, Character> originalAnswers) {
        List<GivenAnswer> given = new ArrayList<>();
        for (Question q : questions) {
            Character chosen = originalAnswers.get(q.getQuestionId());
            if (chosen != null) {
                char letter = Character.toUpperCase(chosen);
                given.add(new GivenAnswer(q.getQuestionId(), letter, letter == q.getCorrectOption()));
            }
        }
        return given;
    }

    // ---- shuffling (S4-02) ----

    // Mixes up the order of the questions, and the order of each question's four options.
    // Like shuffling a deck of cards: Collections.shuffle puts the list in a random order.
    // 'random' is passed in so a test can use a fixed one and get the same result every time.
    public static List<ShuffledQuestion> shuffle(List<Question> questions, Random random) {
        List<Question> mixed = new ArrayList<>(questions);   // copy; never change the original list
        Collections.shuffle(mixed, random);
        List<ShuffledQuestion> result = new ArrayList<>();
        for (Question q : mixed) {
            List<Character> letters = new ArrayList<>(List.of('A', 'B', 'C', 'D'));
            Collections.shuffle(letters, random);
            char[] order = new char[4];
            for (int i = 0; i < 4; i++) {
                order[i] = letters.get(i);
            }
            result.add(new ShuffledQuestion(q, order));
        }
        return result;
    }

    // Turns the letters the student clicked ON SCREEN into the ORIGINAL letters,
    // so they can be compared with correct_option from the database.
    // Example: on screen the student picked B, but B was showing original option D -> 'D'.
    public static Map<Integer, Character> toOriginalAnswers(List<ShuffledQuestion> questions,
                                                            Map<Integer, Character> screenAnswers) {
        Map<Integer, Character> original = new HashMap<>();
        for (ShuffledQuestion q : questions) {
            Character chosen = screenAnswers.get(q.getQuestionId());
            if (chosen == null) {
                continue;                                   // not answered
            }
            char letter = Character.toUpperCase(chosen);
            if (letter >= 'A' && letter <= 'D') {           // ignore anything that isn't an option
                original.put(q.getQuestionId(), q.originalLetter(letter));
            }
        }
        return original;
    }

    // The original questions, without the shuffle information (what score() needs).
    public static List<Question> originals(List<ShuffledQuestion> questions) {
        List<Question> list = new ArrayList<>();
        for (ShuffledQuestion q : questions) {
            list.add(q.getQuestion());
        }
        return list;
    }

    // ---- result screen (S4-03) ----

    // Score as a whole percentage, rounded DOWN (7 of 9 = 77.7% -> 77), so it never looks better than it is.
    public static int percent(int score, int total) {
        return total == 0 ? 0 : score * 100 / total;
    }

    public static final String EXCELLENT = "Excellent!";
    public static final String GOOD_JOB = "Good job!";
    public static final String KEEP_PRACTISING = "Keep practising!";

    // 80% and above: "Excellent!", 50-79%: "Good job!", below 50%: "Keep practising!"
    public static String message(int percent) {
        if (percent >= 80) {
            return EXCELLENT;
        }
        if (percent >= 50) {
            return GOOD_JOB;
        }
        return KEEP_PRACTISING;
    }

    // Correct answers may only be shown once the quiz has closed for everyone (S4-04),
    // otherwise a student who finished early could pass them on to students still taking it.
    public static boolean answersVisible(Quiz quiz, LocalDateTime now) {
        return status(quiz, now) == QuizStatus.CLOSED;
    }

    // One review line per question, in the order the student saw them, using the ON-SCREEN letters.
    // Right or wrong is decided with the ORIGINAL letters, the same way score() does it.
    // showCorrect = false leaves the correct answer out completely (null), so the screen cannot show it.
    public static List<AnswerReview> review(List<ShuffledQuestion> questions, Map<Integer, Character> screenAnswers,
                                            boolean showCorrect) {
        Map<Integer, Character> original = toOriginalAnswers(questions, screenAnswers);
        List<AnswerReview> reviews = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            ShuffledQuestion q = questions.get(i);
            char correctOriginal = q.getQuestion().getCorrectOption();
            char correctScreen = q.screenLetter(correctOriginal);
            Character chosenOriginal = original.get(q.getQuestionId());   // null if not answered
            Character chosenScreen = chosenOriginal == null ? null : q.screenLetter(chosenOriginal);
            reviews.add(new AnswerReview(
                    i + 1,
                    q.getQuestionText(),
                    chosenScreen,
                    chosenScreen == null ? null : q.getOptionText(chosenScreen - 'A'),
                    showCorrect ? correctScreen : null,
                    showCorrect ? q.getOptionText(correctScreen - 'A') : null,
                    chosenOriginal != null && chosenOriginal == correctOriginal));
        }
        return reviews;
    }
}
