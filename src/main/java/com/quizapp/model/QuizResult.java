package com.quizapp.model;

import java.util.List;

// What the student sees after submitting.
public class QuizResult {
    private final int score;
    private final int total;
    private final List<Question> wrongQuestions;   // answered wrongly or not answered
    private final boolean answersVisible;          // true only once the quiz has closed

    public QuizResult(int score, int total, List<Question> wrongQuestions, boolean answersVisible) {
        this.score = score;
        this.total = total;
        this.wrongQuestions = List.copyOf(wrongQuestions);
        this.answersVisible = answersVisible;
    }

    public int getScore() { return score; }
    public int getTotal() { return total; }
    public List<Question> getWrongQuestions() { return wrongQuestions; }
    public boolean isAnswersVisible() { return answersVisible; }
}
