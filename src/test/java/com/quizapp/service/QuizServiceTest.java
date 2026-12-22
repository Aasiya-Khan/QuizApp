package com.quizapp.service;

import com.quizapp.dao.AttemptDAO;
import com.quizapp.dao.QuestionDAO;
import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.StudentDAO;
import com.quizapp.dao.TimeDAO;
import com.quizapp.model.Attempt;
import com.quizapp.model.GivenAnswer;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.QuizStatus;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests for QuizService without MySQL.
// Each fake DAO extends the real one and overrides its methods to use in-memory data,
// like a practice storeroom: same clerk counter, but the shelves are cardboard.
class QuizServiceTest {

    private static final LocalDateTime OPENS = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime CLOSES = LocalDateTime.of(2026, 12, 1, 12, 0);
    private static final Student ALI = new Student("S101", "Ali");

    private FakeTimeDAO time;
    private FakeAttemptDAO attempts;
    private QuizService service;

    @BeforeEach
    void setUp() {
        time = new FakeTimeDAO(OPENS.plusMinutes(5));      // "now" = 10:05, quiz is open
        attempts = new FakeAttemptDAO();
        service = new QuizService(new FakeStudentDAO(), new FakeQuizDAO(), new FakeQuestionDAO(),
                attempts, time);
    }

    // ---- login ----

    @Test
    void loginWithKnownIdReturnsStudent() throws Exception {
        assertEquals("Ali", service.login(" S101 ").getName());   // spaces are trimmed
    }

    @Test
    void loginWithUnknownIdIsRefused() {
        QuizException e = assertThrows(QuizException.class, () -> service.login("S999"));
        assertTrue(e.getMessage().contains("not found"));
    }

    @Test
    void loginWithBlankIdIsRefused() {
        assertThrows(QuizException.class, () -> service.login("   "));
    }

    // ---- quiz list ----

    @Test
    void statusesFollowTheServerClock() throws Exception {
        List<Quiz> quizzes = service.listQuizzes();
        assertEquals(List.of(QuizStatus.OPEN), service.statusesOf(quizzes));
        time.now = CLOSES;
        assertEquals(List.of(QuizStatus.CLOSED), service.statusesOf(quizzes));
    }

    // ---- starting a quiz ----

    @Test
    void startingAnOpenQuizCreatesAnAttempt() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        assertEquals(2, session.getQuestions().size());
        assertEquals(OPENS.plusMinutes(35), session.getDeadline());   // 10:05 + 30 min
        assertTrue(attempts.saved != null);
    }

    @Test
    void cannotStartBeforeOpeningTime() {
        time.now = OPENS.minusMinutes(1);
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("opens at"));
    }

    @Test
    void cannotStartAfterClosingTime() {
        time.now = CLOSES;
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("closed"));
    }

    @Test
    void unknownQuizIsRefused() {
        assertThrows(QuizException.class, () -> service.startQuiz(ALI, 99));
    }

    @Test
    void cannotStartAfterSubmitting() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        service.submit(session, Map.of());
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("already submitted"));
    }

    @Test
    void unfinishedAttemptIsResumedWithOriginalDeadline() throws Exception {
        QuizSession first = service.startQuiz(ALI, 1);       // started 10:05
        time.now = OPENS.plusMinutes(20);                    // laptop restarted at 10:20
        QuizSession resumed = service.startQuiz(ALI, 1);
        assertEquals(first.getAttemptId(), resumed.getAttemptId());
        assertEquals(first.getDeadline(), resumed.getDeadline());   // still 10:35, no extra time
    }

    @Test
    void unfinishedAttemptCannotBeResumedAfterTimeIsUp() throws Exception {
        service.startQuiz(ALI, 1);                           // deadline 10:35
        time.now = OPENS.plusMinutes(40);
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("time"));
    }

    // ---- submitting ----

    @Test
    void submitScoresAndSaves() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        QuizResult result = service.submit(session, onScreen(session, Map.of(1, 'B', 2, 'A')));   // 1 right, 1 wrong
        assertEquals(1, result.getScore());
        assertEquals(2, result.getTotal());
        assertEquals(1, attempts.saved.getScore());
    }

    @Test
    void lateSubmitIsRefused() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        time.now = session.getDeadline().plusMinutes(5);
        assertThrows(QuizException.class, () -> service.submit(session, Map.of(1, 'B')));
    }

    @Test
    void secondSubmitIsRefused() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        service.submit(session, onScreen(session, Map.of(1, 'B')));
        assertThrows(QuizException.class, () -> service.submit(session, onScreen(session, Map.of(1, 'B', 2, 'C'))));
        assertEquals(1, attempts.saved.getScore());   // first score kept
    }

    @Test
    void startedQuizIsShuffledButComplete() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        assertEquals(2, session.getQuestions().size());
        QuizResult result = service.submit(session, onScreen(session, Map.of(1, 'B', 2, 'C')));
        assertEquals(2, result.getScore());   // both right, whatever order they were shown in
    }

    @Test
    void resultHasPercentMessageAndOneReviewPerQuestion() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);
        QuizResult result = service.submit(session, onScreen(session, Map.of(1, 'B', 2, 'A')));   // 1 of 2
        assertEquals(50, result.getPercent());
        assertEquals("Good job!", result.getMessage());
        assertEquals(2, result.getReviews().size());
        assertEquals(1, result.getReviews().stream().filter(r -> r.isCorrect()).count());
    }

    @Test
    void correctAnswersHiddenWhileTheQuizIsStillOpen() throws Exception {
        QuizSession session = service.startQuiz(ALI, 1);            // 10:05, quiz open until 12:00
        QuizResult result = service.submit(session, onScreen(session, Map.of(1, 'A', 2, 'A')));
        assertEquals("Correct answers will be shown after 1 Dec, 12:00.", result.getAnswersNote());
        assertTrue(result.getReviews().stream().noneMatch(r -> r.isCorrectAnswerShown()));
        assertEquals(0, result.getScore());                         // score still given
    }

    @Test
    void correctAnswersShownWhenSubmittedAfterTheQuizClosed() throws Exception {
        time.now = CLOSES.minusMinutes(10);                         // 11:50, deadline is capped at 12:00
        QuizSession session = service.startQuiz(ALI, 1);
        time.now = CLOSES.plusSeconds(10);                          // 12:00:10: closed, but within the grace period
        QuizResult result = service.submit(session, onScreen(session, Map.of(1, 'A')));
        assertEquals(null, result.getAnswersNote());
        assertTrue(result.getReviews().stream().allMatch(r -> r.isCorrectAnswerShown()));
    }

    // The tests think in ORIGINAL letters (question 1's answer is B). This finds where those
    // options appeared on screen for this session, i.e. what the student would have clicked.
    private static Map<Integer, Character> onScreen(QuizSession session, Map<Integer, Character> original) {
        Map<Integer, Character> clicked = new HashMap<>();
        for (ShuffledQuestion q : session.getQuestions()) {
            Character letter = original.get(q.getQuestionId());
            if (letter != null) {
                clicked.put(q.getQuestionId(), q.screenLetter(letter));
            }
        }
        return clicked;
    }

    // ---- database problems ----

    @Test
    void lostConnectionGivesFriendlyMessage() {
        time.failWith = new SQLException("Communications link failure", "08S01");
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("Cannot reach the quiz server"));
    }

    @Test
    void wrongComputerGivesFriendlyMessage() {
        time.failWith = new SQLException("Host 'X' is not allowed to connect", "HY000", 1130);
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("teacher's server IP"));
    }

    @Test
    void wrongPasswordGivesFriendlyMessage() {
        time.failWith = new SQLException("Access denied for user 'student'", "28000", 1045);
        QuizException e = assertThrows(QuizException.class, () -> service.startQuiz(ALI, 1));
        assertTrue(e.getMessage().contains("db.properties"));
    }

    // ======== fake DAOs ========

    static class FakeTimeDAO extends TimeDAO {
        LocalDateTime now;
        SQLException failWith;   // set this to simulate MySQL being unreachable

        FakeTimeDAO(LocalDateTime now) { this.now = now; }

        @Override
        public LocalDateTime now() throws SQLException {
            if (failWith != null) throw failWith;
            return now;
        }
    }

    static class FakeStudentDAO extends StudentDAO {
        @Override
        public Student findById(String studentId) {
            return "S101".equals(studentId) ? ALI : null;
        }
    }

    static class FakeQuizDAO extends QuizDAO {
        private final Quiz quiz = new Quiz(1, "Java Basics", "Java", OPENS, CLOSES, 30);

        @Override
        public List<Quiz> findAll() { return List.of(quiz); }

        @Override
        public Quiz findById(int quizId) { return quizId == 1 ? quiz : null; }
    }

    static class FakeQuestionDAO extends QuestionDAO {
        @Override
        public List<Question> findByQuizId(int quizId) {
            return List.of(
                    new Question(1, 1, "Q1", "a", "b", "c", "d", 'B'),
                    new Question(2, 1, "Q2", "a", "b", "c", "d", 'C'));
        }
    }

    // Holds at most one attempt (enough for one student and one quiz).
    class FakeAttemptDAO extends AttemptDAO {
        Attempt saved;

        @Override
        public Attempt findByQuizAndStudent(int quizId, String studentId) { return saved; }

        @Override
        public int start(int quizId, String studentId) throws SQLException {
            if (saved != null) {
                throw new SQLIntegrityConstraintViolationException("Duplicate entry");   // like the UNIQUE key
            }
            saved = new Attempt(7, quizId, studentId, null, null, time.now, null);
            return 7;
        }

        @Override
        public boolean submit(int attemptId, int score, int total, List<GivenAnswer> given) {
            if (saved == null || saved.isSubmitted()) {
                return false;                        // like "WHERE submitted_at IS NULL" matching 0 rows
            }
            saved = new Attempt(attemptId, saved.getQuizId(), saved.getStudentId(), score, total,
                    saved.getStartedAt(), time.now);
            return true;
        }
    }
}
