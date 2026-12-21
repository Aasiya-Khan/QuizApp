package com.quizapp.service;

// A problem the student should be told about, with a message ready to show on screen.
// The GUI only has to catch this one exception type.
// v2: each problem also has a Kind, so the API can pick the right HTTP status code (401, 404, 409, ...).
// The Service says WHAT went wrong; only the API layer knows about HTTP numbers.
public class QuizException extends Exception {

    public enum Kind {
        INVALID,         // the request itself is wrong (e.g. empty student ID)
        NOT_LOGGED_IN,   // unknown student ID, or no/expired login token
        NOT_ALLOWED,     // logged in, but not allowed (quiz not open yet, someone else's attempt)
        NOT_FOUND,       // no such quiz or attempt
        CONFLICT,        // clashes with what already happened (already attempted, closed, time up)
        TOO_MANY,        // S9: too many wrong teacher passwords in a short time
        DATABASE         // the database could not be reached or failed
    }

    private final Kind kind;

    public QuizException(String message) {
        this(Kind.INVALID, message);
    }

    public QuizException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public QuizException(String message, Throwable cause) {
        super(message, cause);
        this.kind = Kind.DATABASE;   // used by QuizService.databaseError()
    }

    public Kind getKind() {
        return kind;
    }
}
