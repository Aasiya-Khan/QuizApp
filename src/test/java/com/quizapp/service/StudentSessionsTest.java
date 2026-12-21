package com.quizapp.service;

import com.quizapp.dao.AttemptDAO;
import com.quizapp.dao.QuestionDAO;
import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.StudentDAO;
import com.quizapp.dao.TimeDAO;
import com.quizapp.model.AnswerReview;
import com.quizapp.model.Attempt;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The online student flow (S6): login token, own attempts only, marking on the server,
// correct answers hidden until the quiz closes. Fake in-memory DAOs: no MySQL, no server.
class StudentSessionsTest {

    private static final LocalDateTime OPENS = LocalDateTime.of(2026, 12, 21, 10, 0);
    private static final LocalDateTime CLOSES = LocalDateTime.of(2026, 12, 21, 12, 0);
    private static final Quiz QUIZ = new Quiz(1, "Java Basics", "Java", OPENS, CLOSES, 30);
    private static final List<Question> QUESTIONS = List.of(
            new Question(11, 1, "Q1", "a1", "b1", "c1", "d1", 'B'),
            new Question(12, 1, "Q2", "a2", "b2", "c2", "d2", 'C'),
            new Question(13, 1, "Q3", "a3", "b3", "c3", "d3", 'D'));

    private LocalDateTime serverNow;
    private StudentSessions sessions;

    @BeforeEach
    void setUp() {
        serverNow = OPENS.plusMinutes(5);   // 10:05, quiz is open
        QuizService service = new QuizService(new FakeStudents(), new FakeQuizzes(), new FakeQuestions(),
                new FakeAttempts(), new FakeTime());
        sessions = new StudentSessions(service);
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
        serverNow = OPENS.minusMinutes(1);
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

        serverNow = CLOSES.plusMinutes(1);                           // later, the quiz has closed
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

    // ---- fake "clerks" that keep everything in memory ----

    private class FakeTime extends TimeDAO {
        @Override
        public LocalDateTime now() {
            return serverNow;
        }
    }

    private static class FakeStudents extends StudentDAO {
        @Override
        public Student findById(String id) {
            switch (id) {
                case "S101": return new Student("S101", "Ali");
                case "S102": return new Student("S102", "Sara");
                default:     return null;
            }
        }
    }

    private static class FakeQuizzes extends QuizDAO {
        @Override
        public List<Quiz> findAll() {
            return List.of(QUIZ);
        }

        @Override
        public Quiz findById(int quizId) {
            return quizId == 1 ? QUIZ : null;
        }
    }

    private static class FakeQuestions extends QuestionDAO {
        @Override
        public List<Question> findByQuizId(int quizId) {
            return quizId == 1 ? QUESTIONS : List.of();
        }
    }

    // Like the attempts table: one row per (quiz, student), auto-numbered IDs.
    private class FakeAttempts extends AttemptDAO {
        private final Map<String, Attempt> rows = new HashMap<>();
        private int nextId = 1;

        @Override
        public Attempt findByQuizAndStudent(int quizId, String studentId) {
            return rows.get(quizId + "/" + studentId);
        }

        @Override
        public int start(int quizId, String studentId) {
            int id = nextId++;
            rows.put(quizId + "/" + studentId, new Attempt(id, quizId, studentId, null, null, serverNow, null));
            return id;
        }

        @Override
        public boolean submit(int attemptId, int score, int total) {
            for (Map.Entry<String, Attempt> e : rows.entrySet()) {
                Attempt a = e.getValue();
                if (a.getAttemptId() == attemptId && !a.isSubmitted()) {
                    e.setValue(new Attempt(attemptId, a.getQuizId(), a.getStudentId(), score, total,
                            a.getStartedAt(), serverNow));
                    return true;
                }
            }
            return false;
        }

        @Override
        public Set<Integer> findSubmittedQuizIds(String studentId) {
            Set<Integer> ids = new HashSet<>();
            for (Attempt a : rows.values()) {
                if (a.getStudentId().equals(studentId) && a.isSubmitted()) {
                    ids.add(a.getQuizId());
                }
            }
            return ids;
        }
    }
}
