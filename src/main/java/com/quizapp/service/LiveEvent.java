package com.quizapp.service;

// S11: one thing that happened, pushed to the teacher's Live page. Unused fields stay null.
//   loggedIn      {type, studentId, name}
//   started       {type, quizId, studentId, name, attemptId, deadline}
//   answered      {type, quizId, studentId, attemptId, answered}           (phone autosave: how many answered)
//   submitted     {type, quizId, studentId, name, attemptId, score, total}
//   disconnected  {type, quizId, studentId, attemptId}                     (writing, but silent for 30 s)
//   reconnected   {type, quizId, studentId, attemptId}
//   focus         {type, quizId, studentId, attemptId, flags, awaySeconds}   (S12: left the test; totals so far)
// Times look like the rest of the API: 2026-12-21T10:00:00 (server clock).
public record LiveEvent(String type, Integer quizId, String studentId, String name, Integer attemptId,
                        String deadline, Integer answered, Integer score, Integer total,
                        Integer flags, Integer awaySeconds) {

    static LiveEvent loggedIn(String studentId, String name) {
        return new LiveEvent("loggedIn", null, studentId, name, null, null, null, null, null, null, null);
    }

    static LiveEvent started(int quizId, String studentId, String name, int attemptId, String deadline) {
        return new LiveEvent("started", quizId, studentId, name, attemptId, deadline, null, null, null, null, null);
    }

    static LiveEvent answered(int quizId, String studentId, int attemptId, int answered) {
        return new LiveEvent("answered", quizId, studentId, null, attemptId, null, answered, null, null, null, null);
    }

    static LiveEvent submitted(int quizId, String studentId, String name, int attemptId, int score, int total) {
        return new LiveEvent("submitted", quizId, studentId, name, attemptId, null, null, score, total, null, null);
    }

    static LiveEvent connection(boolean connected, int quizId, String studentId, int attemptId) {
        return new LiveEvent(connected ? "reconnected" : "disconnected", quizId, studentId, null, attemptId,
                null, null, null, null, null, null);
    }

    static LiveEvent focus(int quizId, String studentId, int attemptId, int flags, int awaySeconds) {
        return new LiveEvent("focus", quizId, studentId, null, attemptId, null, null, null, null, flags, awaySeconds);
    }
}
