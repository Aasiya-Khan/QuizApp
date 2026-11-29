package com.quizapp.model;

import java.time.LocalDateTime;
import java.util.List;

// Everything the GUI needs while a student is taking one quiz.
public class QuizSession {
    private final int attemptId;
    private final Quiz quiz;
    private final List<Question> questions;
    private final LocalDateTime deadline;    // server time when answers must be in
    private final LocalDateTime serverNow;   // server time when this session was created (for the countdown)

    public QuizSession(int attemptId, Quiz quiz, List<Question> questions,
                       LocalDateTime deadline, LocalDateTime serverNow) {
        this.attemptId = attemptId;
        this.quiz = quiz;
        this.questions = List.copyOf(questions);   // read-only copy: nobody can add or remove questions
        this.deadline = deadline;
        this.serverNow = serverNow;
    }

    public int getAttemptId() { return attemptId; }
    public Quiz getQuiz() { return quiz; }
    public List<Question> getQuestions() { return questions; }
    public LocalDateTime getDeadline() { return deadline; }
    public LocalDateTime getServerNow() { return serverNow; }
}
