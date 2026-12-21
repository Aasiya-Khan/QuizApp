package com.quizapp.service;

import com.quizapp.model.AnswerReview;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The online student flow (S6): login token, own attempts only, marking on the server,
// correct answers hidden until the quiz closes. Fake in-memory DAOs: no MySQL, no server.
class StudentSessionsTest {

    private static final LocalDateTime OPENS = FakeSchool.OPENS;
    private static final LocalDateTime CLOSES = FakeSchool.CLOSES;

    private FakeSchool school;
    private StudentSessions sessions;

    @BeforeEach
    void setUp() {
        school = new FakeSchool();                 // server time 10:05, quiz 1 open 10:00-12:00
        sessions = new StudentSessions(school.service());
    }

    // ---- login and token ----

    @Test
    void loginGivesATokenThatIdentifiesTheStudent() throws Exception {
        String token = sessions.login("S101");
        assertEquals("Ali", sessions.studentFor(token).getName());
        assertNotEquals(token, sessions.login("S101"));   // every login gets a new random token
    }

    @Test
    void unknownStudentCannotLogIn() {
        QuizException e = assertThrows(QuizException.class, () -> sessions.login("S999"));
        assertEquals(QuizException.Kind.NOT_LOGGED_IN, e.getKind());
    }

    @Test
    void madeUpOrMissingTokenIsNotLoggedIn() {
        assertEquals(QuizException.Kind.NOT_LOGGED_IN,
                assertThrows(QuizException.class, () -> sessions.studentFor("not-a-token")).getKind());
        assertEquals(QuizException.Kind.NOT_LOGGED_IN,
                assertThrows(QuizException.class, () -> sessions.studentFor(null)).getKind());
    }

    // ---- start rules (checked by the existing QuizService) ----

    @Test
    void cannotStartBeforeTheQuizOpens() throws Exception {
        school.serverNow = OPENS.minusMinutes(1);
        Student ali = sessions.studentFor(sessions.login("S101"));
        assertEquals(QuizException.Kind.NOT_ALLOWED,
                assertThrows(QuizException.class, () -> sessions.start(ali, 1)).getKind());
    }

    @Test
    void unknownQuizIsNotFound() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        assertEquals(QuizException.Kind.NOT_FOUND,
                assertThrows(QuizException.class, () -> sessions.start(ali, 99)).getKind());
    }

    @Test
    void startGivesTheServerDeadline() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        QuizSession session = sessions.start(ali, 1);
        assertEquals(OPENS.plusMinutes(35), session.getDeadline());   // 10:05 + 30 min
        assertEquals(3, session.getQuestions().size());
    }

    // ---- submit: marking on the server ----

    @Test
    void submitScoresOnTheServerEvenWithShuffledOptions() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        QuizSession session = sessions.start(ali, 1);
        Map<Integer, Character> answers = correctOnScreen(session);
        answers.remove(13);                                          // Q3 not answered

        QuizResult result = sessions.submit(ali, session.getAttemptId(), answers);

        assertEquals(2, result.getScore());
        assertEquals(3, result.getTotal());
        assertTrue(sessions.submittedQuizIds(ali).contains(1));
    }

    @Test
    void correctAnswersHiddenWhileOpenAndShownAfterClosing() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        QuizSession session = sessions.start(ali, 1);
        QuizResult atSubmit = sessions.submit(ali, session.getAttemptId(), Map.of(11, 'A'));
        for (AnswerReview r : atSubmit.getReviews()) {
            assertNull(r.getCorrectLetter());   // quiz still open: never sent
        }
        assertNotNull(atSubmit.getAnswersNote());

        school.serverNow = CLOSES.plusMinutes(1);                           // later, the quiz has closed
        QuizResult later = sessions.result(ali, session.getAttemptId());
        assertEquals(atSubmit.getScore(), later.getScore());
        assertNull(later.getAnswersNote());
        for (AnswerReview r : later.getReviews()) {
            assertNotNull(r.getCorrectLetter());
        }
    }

    @Test
    void cannotSubmitTwiceOrStartAgain() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        QuizSession session = sessions.start(ali, 1);
        sessions.submit(ali, session.getAttemptId(), Map.of());
        assertEquals(QuizException.Kind.CONFLICT, assertThrows(QuizException.class,
                () -> sessions.submit(ali, session.getAttemptId(), Map.of())).getKind());
        assertEquals(QuizException.Kind.CONFLICT,
                assertThrows(QuizException.class, () -> sessions.start(ali, 1)).getKind());
    }

    @Test
    void anotherStudentCannotTouchMyAttempt() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        Student sara = sessions.studentFor(sessions.login("S102"));
        QuizSession session = sessions.start(ali, 1);
        assertEquals(QuizException.Kind.NOT_ALLOWED, assertThrows(QuizException.class,
                () -> sessions.submit(sara, session.getAttemptId(), Map.of())).getKind());
        assertEquals(QuizException.Kind.NOT_FOUND, assertThrows(QuizException.class,
                () -> sessions.submit(ali, 12345, Map.of())).getKind());
    }

    @Test
    void onlyLettersAToDForQuestionsOfThisQuiz() throws Exception {
        Student ali = sessions.studentFor(sessions.login("S101"));
        QuizSession session = sessions.start(ali, 1);
        assertEquals(QuizException.Kind.INVALID, assertThrows(QuizException.class,
                () -> sessions.submit(ali, session.getAttemptId(), Map.of(11, 'E'))).getKind());
        assertEquals(QuizException.Kind.INVALID, assertThrows(QuizException.class,
                () -> sessions.submit(ali, session.getAttemptId(), Map.of(999, 'A'))).getKind());
        // A valid submit still works afterwards, and a lower-case letter is accepted too.
        char lowerCaseCorrect = Character.toLowerCase(correctOnScreen(session).get(11));
        assertEquals(1, sessions.submit(ali, session.getAttemptId(), Map.of(11, lowerCaseCorrect)).getScore());
    }

    // The letter ON SCREEN where this student sees the correct option of each question.
    private static Map<Integer, Character> correctOnScreen(QuizSession session) {
        Map<Integer, Character> answers = new HashMap<>();
        for (ShuffledQuestion q : session.getQuestions()) {
            answers.put(q.getQuestionId(), q.screenLetter(q.getQuestion().getCorrectOption()));
        }
        return answers;
    }
}
