package com.quizapp.api;

import com.quizapp.service.QuizException;
import io.javalin.config.JavalinConfig;

import java.sql.SQLException;

// Turns every problem into a short JSON answer like {"error":"..."} with a fitting HTTP status code,
// instead of a stack trace. The details stay in the server window, where the teacher can read them.
final class ApiErrors {

    // The JSON body of every error answer.
    record ErrorDto(String error) { }

    static final int BAD_REQUEST = 400;           // the request can't be done (a rule says no)
    static final int NOT_FOUND = 404;             // no such URL
    static final int SERVER_ERROR = 500;          // a bug or something unexpected on the server
    static final int SERVICE_UNAVAILABLE = 503;   // the server is running, but the database isn't reachable

    private ApiErrors() { }

    // Registers the error handlers on the Javalin configuration.
    static void register(JavalinConfig config) {
        // A rule from the Service said no, or the database failed: the Service's message is already friendly.
        config.routes.exception(QuizException.class, (e, ctx) ->
                ctx.status(statusFor(e)).json(new ErrorDto(e.getMessage())));

        // Anything else is unexpected: log it on the server, but don't send the details to the client.
        config.routes.exception(Exception.class, (e, ctx) -> {
            e.printStackTrace();
            ctx.status(SERVER_ERROR).json(new ErrorDto("Unexpected server error. The teacher can see the details."));
        });

        // Unknown URL, e.g. /api/quizes (typo).
        config.routes.error(NOT_FOUND, ctx ->
                ctx.json(new ErrorDto("Not found: " + ctx.method() + " " + ctx.path())));
    }

    // Database problems (the Service wraps an SQLException) -> 503; a broken rule -> 400.
    static int statusFor(QuizException e) {
        return e.getCause() instanceof SQLException ? SERVICE_UNAVAILABLE : BAD_REQUEST;
    }
}
