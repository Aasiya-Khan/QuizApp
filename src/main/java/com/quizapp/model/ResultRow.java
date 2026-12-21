package com.quizapp.model;

import java.time.LocalDateTime;

// S9: one student's attempt at one test, for the teacher's results table. score/total/submittedAt are null
// while the student is still writing.
public record ResultRow(int attemptId, String studentId, String name, Integer score, Integer total,
                        LocalDateTime startedAt, LocalDateTime submittedAt) {

    public boolean isSubmitted() {
        return submittedAt != null;
    }
}
