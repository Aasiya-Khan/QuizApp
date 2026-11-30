package com.quizapp.model;

// The score shown to the student after submitting.
public class QuizResult {
    private final int score;
    private final int total;

    public QuizResult(int score, int total) {
        this.score = score;
        this.total = total;
    }

    public int getScore() { return score; }
    public int getTotal() { return total; }
}
