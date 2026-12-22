package com.quizapp.api;

import com.quizapp.model.AnswerReview;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// The JSON "envelopes" of the student API (S6). The server fills them; the desktop ApiClient reads
// the same classes back, so both sides always agree on the field names.
// Nothing here ever holds a correct answer before the Service decided it may be shown.
public final class Dtos {

    private Dtos() { }

    // All times in the API look like 2026-12-21T10:00:00 (ISO 8601, the server's clock).
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    public static String time(LocalDateTime t) {
        return t == null ? null : t.format(TIME);
    }

    public static LocalDateTime parseTime(String s) {
        return s == null ? null : LocalDateTime.parse(s, TIME);
    }

    // POST /api/login  {"studentId":"126M1H001"}  ->  {"token":"...","studentId":"...","name":"..."}
    public record LoginRequest(String studentId) { }
    public record LoginResponse(String token, String studentId, String name) { }

    // GET /api/time  ->  {"now":"2026-12-21T10:00:00"}  (so a client can count down with the server's clock)
    public record TimeDto(String now) { }

    // One question as the student sees it: options already in this student's shuffled order, no correct letter.
    public record QuestionDto(int id, String text, List<String> options) {
        static QuestionDto from(ShuffledQuestion q) {
            List<String> options = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                options.add(q.getOptionText(i));   // place 0 = "A" on screen, 1 = "B", ...
            }
            return new QuestionDto(q.getQuestionId(), q.getQuestionText(), options);
        }
    }

    // POST /api/quizzes/{id}/start  ->  the attempt, the server deadline and the shuffled questions.
    // savedAnswers (S10): answers already saved for this attempt, so a reloaded phone page shows them again.
    public record StartResponse(int attemptId, QuizDto quiz, String deadline, String serverNow,
                                List<QuestionDto> questions, Map<Integer, String> savedAnswers) {
        static StartResponse from(QuizSession s, QuizDto quiz, Map<Integer, Character> saved) {
            List<QuestionDto> questions = new ArrayList<>();
            for (ShuffledQuestion q : s.getQuestions()) {
                questions.add(QuestionDto.from(q));
            }
            Map<Integer, String> savedLetters = new TreeMap<>();
            saved.forEach((id, letter) -> savedLetters.put(id, String.valueOf(letter)));
            return new StartResponse(s.getAttemptId(), quiz, time(s.getDeadline()), time(s.getServerNow()), questions,
                    savedLetters);
        }
    }

    // PUT /api/attempts/{id}/answers  {"answers":{...}}  ->  {"saved":3}  (S10 autosave)
    public record SavedDto(int saved) { }

    // S12: "I left the test at leftAt and came back at backAt", times on the device's clock in milliseconds since
    // 1970 (JavaScript's Date.now(), Java's System.currentTimeMillis()). sentAt = the device's clock when sending.
    public record FocusEventRequest(Long leftAt, Long backAt, Long sentAt) { }

    // POST /api/attempts/{id}/submit  {"answers":{"12":"B","15":"D"}}  (question id -> letter ON SCREEN)
    public record SubmitRequest(Map<Integer, String> answers) { }

    // One row of the review. correctLetter/correctText are null while the quiz is still open.
    public record ReviewDto(int number, String question, String yourLetter, String yourText,
                            boolean correct, String correctLetter, String correctText) {
        static ReviewDto from(AnswerReview r) {
            return new ReviewDto(r.getNumber(), r.getQuestionText(), letter(r.getChosenLetter()), r.getChosenText(),
                    r.isCorrect(), letter(r.getCorrectLetter()), r.getCorrectText());
        }
    }

    // The result of an attempt (submit and GET /api/attempts/{id}/result).
    public record ResultDto(int score, int total, int percent, String message, String answersNote,
                            List<ReviewDto> review) {
        static ResultDto from(QuizResult r) {
            List<ReviewDto> review = new ArrayList<>();
            for (AnswerReview a : r.getReviews()) {
                review.add(ReviewDto.from(a));
            }
            return new ResultDto(r.getScore(), r.getTotal(), r.getPercent(), r.getMessage(), r.getAnswersNote(), review);
        }
    }

    private static String letter(Character c) {
        return c == null ? null : String.valueOf(c);
    }
}
