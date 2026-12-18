package com.quizapp.model;

import java.util.List;

// Everything the result screen shows after submitting: the score, the percentage,
// the message ("Excellent!" ...) and one review line per question.
// All of it is worked out by the Service; the screen only displays it.
public class QuizResult {
    private final int score;
    private final int total;
    private final int percent;
    private final String message;
    private final List<AnswerReview> reviews;

    public QuizResult(int score, int total, int percent, String message, List<AnswerReview> reviews) {
        this.score = score;
        this.total = total;
        this.percent = percent;
        this.message = message;
        this.reviews = List.copyOf(reviews);   // read-only copy
    }

    public int getScore() { return score; }
    public int getTotal() { return total; }
    public int getPercent() { return percent; }
    public String getMessage() { return message; }
    public List<AnswerReview> getReviews() { return reviews; }
}
