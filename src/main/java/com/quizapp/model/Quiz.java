package com.quizapp.model;

import java.time.LocalDateTime;

public class Quiz {
    // duration_minutes = 999999 in MySQL means "no time limit": only closes_at ends the quiz.
    public static final int NO_TIME_LIMIT = 999999;

    private final int quizId;
    private final String title;
    private final String topic;
    private final LocalDateTime opensAt;
    private final LocalDateTime closesAt;
    private final int durationMinutes;

    public Quiz(int quizId, String title, String topic,
                LocalDateTime opensAt, LocalDateTime closesAt, int durationMinutes) {
        this.quizId = quizId;
        this.title = title;
        this.topic = topic;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
        this.durationMinutes = durationMinutes;
    }

        public int getQuizId() { return quizId; }
        public String getTitle() { return title; }
        public String getTopic() { return topic; }
        public LocalDateTime getOpensAt() { return opensAt; }
        public LocalDateTime getClosesAt() { return closesAt; }
        public int getDurationMinutes() { return durationMinutes; }
        public boolean hasTimeLimit() { return durationMinutes < NO_TIME_LIMIT; }

}
