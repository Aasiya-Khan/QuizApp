package com.quizapp.model;

import java.time.LocalDateTime;

// One row of the attempts table: one student's try at one quiz.
public class Attempt {
    private final int attemptId;
    private final int quizId;
    private final String studentId;
    private final Integer score;              // null until the test is submitted
    private final Integer total;              // null until the test is submitted
    private final LocalDateTime startedAt;
    private final LocalDateTime submittedAt;  // null until the test is submitted

    public Attempt(int attemptId, int quizId, String studentId, Integer score, Integer total,
                   LocalDateTime startedAt, LocalDateTime submittedAt) {
        this.attemptId = attemptId;
        this.quizId = quizId;
        this.studentId = studentId;
        this.score = score;
        this.total = total;
        this.startedAt = startedAt;
        this.submittedAt = submittedAt;
    }

    public int getAttemptId() { return attemptId; }
    public int getQuizId() { return quizId; }
    public String getStudentId() { return studentId; }
    public Integer getScore() { return score; }
    public Integer getTotal() { return total; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }

    // True once the student has pressed Submit
    public boolean isSubmitted() { return submittedAt != null; }
}
