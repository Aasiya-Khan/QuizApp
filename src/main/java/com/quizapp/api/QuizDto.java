package com.quizapp.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;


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
        String status,
        boolean alreadyAttempted) {   // S6: this student has already submitted it

    // Copies the fields we want to show from the model Quiz; the status was decided by the Service.
    // Times look like 2026-12-21T10:00:00 (ISO 8601, see Dtos.time).
    public static QuizDto from(Quiz quiz, QuizStatus status, boolean alreadyAttempted) {
        return new QuizDto(quiz.getQuizId(), quiz.getTitle(), quiz.getTopic(),
                Dtos.time(quiz.getOpensAt()), Dtos.time(quiz.getClosesAt()),
                quiz.getDurationMinutes(), apiStatus(status), alreadyAttempted);
    }

    // Back from JSON to the model (used by the desktop ApiClient).
    public Quiz toQuiz() {
        return new Quiz(id, title, topic, Dtos.parseTime(opensAt), Dtos.parseTime(closesAt), durationMinutes);
    }

    // The words the API uses for the Service's status: NOT_OPEN_YET is called UPCOMING.
    static String apiStatus(QuizStatus status) {
        switch (status) {
            case NOT_OPEN_YET: return "UPCOMING";
            case OPEN:         return "OPEN";
            default:           return "CLOSED";
        }
    }
}
