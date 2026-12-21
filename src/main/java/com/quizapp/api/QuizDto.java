package com.quizapp.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// DTO = Data Transfer Object: exactly the fields one quiz shows in the JSON of GET /api/quizzes.
// It is a separate "envelope" on purpose: questions and correct answers are simply not in it,
// so they can never be sent by mistake.
// A record is a short way to write a class with final fields, a constructor and getters.
public record QuizDto(
        int id,
        String title,
        String topic,
        @JsonProperty("opens_at") String opensAt,
        @JsonProperty("closes_at") String closesAt,
        @JsonProperty("duration_minutes") int durationMinutes,
        String status) {

    // e.g. 2026-12-21T10:00:00 (ISO 8601, the usual date format in JSON)
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    // Copies the fields we want to show from the model Quiz; the status was decided by the Service.
    public static QuizDto from(Quiz quiz, QuizStatus status) {
        return new QuizDto(quiz.getQuizId(), quiz.getTitle(), quiz.getTopic(),
                format(quiz.getOpensAt()), format(quiz.getClosesAt()),
                quiz.getDurationMinutes(), apiStatus(status));
    }

    // The words the API uses for the Service's status: NOT_OPEN_YET is called UPCOMING.
    static String apiStatus(QuizStatus status) {
        switch (status) {
            case NOT_OPEN_YET: return "UPCOMING";
            case OPEN:         return "OPEN";
            default:           return "CLOSED";
        }
    }

    private static String format(LocalDateTime time) {
        return time.format(TIME);
    }
}
