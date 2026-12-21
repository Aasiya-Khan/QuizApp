package com.quizapp.api;

import com.quizapp.service.QuizException;
import io.javalin.config.JavalinConfig;
import io.javalin.http.HttpStatus;

// Turns every problem into a short JSON answer like {"error":"..."} with a fitting HTTP status code,
// instead of a stack trace. The details stay in the server window, where the teacher can read them.
final class ApiErrors {

    // The JSON body of every error answer.
    record ErrorDto(String error) { }

    static final int NOT_FOUND = 404;             // no such URL
    static final int SERVER_ERROR = 500;          // a bug or something unexpected on the server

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

        // Unknown URL, e.g. /api/quizes (typo). This runs for EVERY 404, so it keeps a JSON message the
        // Service already sent (e.g. "Attempt not found...") and only replaces Javalin's plain-text one.
        config.routes.error(NOT_FOUND, ctx -> {
            String type = ctx.res().getContentType();
            if (type == null || !type.startsWith("application/json")) {
                ctx.json(new ErrorDto("Not found: " + ctx.method() + " " + ctx.path()));
            }
        });
    }

    // The Service says what kind of problem it is; here we translate that into an HTTP status code.
    static int statusFor(QuizException e) {
        switch (e.getKind()) {
            case NOT_LOGGED_IN: return HttpStatus.UNAUTHORIZED.getCode();         // 401
            case NOT_ALLOWED:   return HttpStatus.FORBIDDEN.getCode();            // 403
            case NOT_FOUND:     return HttpStatus.NOT_FOUND.getCode();            // 404
            case CONFLICT:      return HttpStatus.CONFLICT.getCode();             // 409
            case TOO_MANY:      return HttpStatus.TOO_MANY_REQUESTS.getCode();    // 429
            case DATABASE:      return HttpStatus.SERVICE_UNAVAILABLE.getCode();  // 503
            default:            return HttpStatus.BAD_REQUEST.getCode();          // 400
        }
    }
}
