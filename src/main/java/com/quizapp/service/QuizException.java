package com.quizapp.service;

// A problem the student should be told about, with a message ready to show on screen.
// The GUI only has to catch this one exception type.
public class QuizException extends Exception {

    public QuizException(String message) {
        super(message);
    }

    public QuizException(String message, Throwable cause) {
        super(message, cause);
    }
}
