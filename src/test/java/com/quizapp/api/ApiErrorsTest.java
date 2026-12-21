package com.quizapp.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.service.QuizException;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Which HTTP status code each kind of problem gets, and what the error JSON looks like.
class ApiErrorsTest {

    @Test
    void databaseProblemIsServiceUnavailable() {
        QuizException e = new QuizException("Cannot reach the quiz server.", new SQLException("down", "08S01"));
        assertEquals(503, ApiErrors.statusFor(e));
    }

    @Test
    void brokenRuleIsBadRequest() {
        assertEquals(400, ApiErrors.statusFor(new QuizException("This quiz has closed.")));
    }

    @Test
    void eachKindGetsItsStatusCode() {
        assertEquals(401, ApiErrors.statusFor(new QuizException(QuizException.Kind.NOT_LOGGED_IN, "x")));
        assertEquals(403, ApiErrors.statusFor(new QuizException(QuizException.Kind.NOT_ALLOWED, "x")));
        assertEquals(404, ApiErrors.statusFor(new QuizException(QuizException.Kind.NOT_FOUND, "x")));
        assertEquals(409, ApiErrors.statusFor(new QuizException(QuizException.Kind.CONFLICT, "x")));
    }

    @Test
    void errorJsonHasOnlyTheMessage() throws Exception {
        String json = new ObjectMapper().writeValueAsString(new ApiErrors.ErrorDto("This quiz has closed."));
        assertEquals("{\"error\":\"This quiz has closed.\"}", json);
    }
}
