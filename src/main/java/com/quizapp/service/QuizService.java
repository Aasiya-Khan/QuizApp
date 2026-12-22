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
import com.quizapp.util.DBConnection;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

// The chef: takes the GUI's order, asks the DAOs (clerks) for ingredients,
// applies the exam rules (QuizRules) and returns a ready plate or a clear QuizException.
public class QuizService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("d MMM, HH:mm");

    private final StudentDAO studentDAO;
    private final QuizDAO quizDAO;
    private final QuestionDAO questionDAO;
    private final AttemptDAO attemptDAO;
    private final TimeDAO timeDAO;

    // Used by the real app: real DAOs that talk to MySQL.
    public QuizService() {
        this(new StudentDAO(), new QuizDAO(), new QuestionDAO(), new AttemptDAO(), new TimeDAO());
    }

    // Used by tests: pass in fake DAOs that keep data in memory instead of MySQL.
    public QuizService(StudentDAO studentDAO, QuizDAO quizDAO, QuestionDAO questionDAO,
                       AttemptDAO attemptDAO, TimeDAO timeDAO) {
        this.studentDAO = studentDAO;
        this.quizDAO = quizDAO;
        this.questionDAO = questionDAO;
        this.attemptDAO = attemptDAO;
        this.timeDAO = timeDAO;
    }

    // Login from the GUI: first point the app at the teacher's server, then check the ID.
    public Student login(String serverIp, String studentId) throws QuizException {
        DBConnection.setHost(serverIp);
        return login(studentId);
    }

    // The server address the login screen should suggest.
    public String defaultServer() {
        return DBConnection.getHost();
    }

    // Login: the ID must be on the class list.
    public Student login(String studentId) throws QuizException {
        if (studentId == null || studentId.isBlank()) {
            throw new QuizException("Please enter your student ID.");
        }
        String id = studentId.trim();
        try {
            Student student = studentDAO.findById(id);
            if (student == null) {
                throw new QuizException(QuizException.Kind.NOT_LOGGED_IN, "Student ID not found: " + id);
            }
            return student;
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    public List<Quiz> listQuizzes() throws QuizException {
        try {
            return quizDAO.findAll();
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // Open / not open yet / closed for each quiz, judged by the server's clock.
    // One "SELECT NOW()" for the whole list, not one per quiz.
    public List<QuizStatus> statusesOf(List<Quiz> quizzes) throws QuizException {
        try {
            LocalDateTime now = timeDAO.now();
            List<QuizStatus> statuses = new ArrayList<>();
            for (Quiz quiz : quizzes) {
                statuses.add(QuizRules.status(quiz, now));
            }
            return statuses;
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // Asks MySQL for the time once and returns a clock that keeps counting on this laptop.
    // The live quiz list calls this when it opens and again every 60 seconds.
    public ServerClock serverClock() throws QuizException {
        try {
            return new ServerClock(timeDAO.now());
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // S12: the server's time right now (the official exam clock), e.g. to put a "left the test" flag on it.
    public LocalDateTime serverNow() throws QuizException {
        try {
            return timeDAO.now();
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // Start (or resume) a quiz. Rules checked, in order:
    // quiz exists -> quiz is open -> has questions -> not already submitted -> time not up.
    public QuizSession startQuiz(Student student, int quizId) throws QuizException {
        try {
            Quiz quiz = quizDAO.findById(quizId);
            if (quiz == null) {
                throw new QuizException(QuizException.Kind.NOT_FOUND, "Quiz not found.");
            }

            LocalDateTime now = timeDAO.now();
            QuizStatus status = QuizRules.status(quiz, now);
            if (status == QuizStatus.NOT_OPEN_YET) {
                throw new QuizException(QuizException.Kind.NOT_ALLOWED, "This quiz opens at " + quiz.getOpensAt().format(TIME_FORMAT) + ".");
            }
            if (status == QuizStatus.CLOSED) {
                throw new QuizException(QuizException.Kind.CONFLICT, "This quiz has closed.");
            }

            List<Question> questions = questionDAO.findByQuizId(quizId);
            if (questions.isEmpty()) {
                throw new QuizException(QuizException.Kind.CONFLICT, "This quiz has no questions yet.");
            }

            Attempt existing = attemptDAO.findByQuizAndStudent(quizId, student.getStudentId());
            int attemptId;
            LocalDateTime startedAt;
            if (existing == null) {
                // First time: record the attempt. The UNIQUE key in MySQL is the final safety net.
                try {
                    attemptId = attemptDAO.start(quizId, student.getStudentId());
                } catch (SQLIntegrityConstraintViolationException duplicate) {
                    throw new QuizException(QuizException.Kind.CONFLICT, "You have already attempted this quiz.");
                }
                // S11: use the start time AS STORED (the database rounds to whole seconds, e.g. 10:05:43.6 -> 10:05:44),
                // so this deadline is exactly the one a resume or the teacher's Live page will calculate later.
                Attempt stored = attemptDAO.findByQuizAndStudent(quizId, student.getStudentId());
                startedAt = stored != null && stored.getStartedAt() != null ? stored.getStartedAt() : now;
            } else if (existing.isSubmitted()) {
                throw new QuizException(QuizException.Kind.CONFLICT, "You have already submitted this quiz.");
            } else {
                // Started but not submitted (e.g. the laptop crashed): resume the same attempt.
                // The clock keeps running from the original start time, so no extra time is gained.
                attemptId = existing.getAttemptId();
                startedAt = existing.getStartedAt();
            }

            LocalDateTime deadline = QuizRules.deadline(quiz, startedAt);
            if (!now.isBefore(deadline)) {
                throw new QuizException(QuizException.Kind.CONFLICT, "Your time for this quiz is up.");
            }
            // Each attempt gets its own random order. The attempt ID is the "seed" (starting point)
            // of the random numbers: a different attempt gives a different order, and the SAME
            // attempt (resumed after a crash) gives the same order again.
            List<ShuffledQuestion> shuffled = QuizRules.shuffle(questions, new Random(attemptId));
            return new QuizSession(attemptId, quiz, shuffled, deadline, now);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // Score the answers and save them.
    // answers maps question_id -> the letter the student clicked ON SCREEN (A-D after shuffling).
    // They are turned back into original letters first, so scoring is never fooled by the shuffle.
    public QuizResult submit(QuizSession session, Map<Integer, Character> answers) throws QuizException {
        return mark(session, answers, true);
    }

    // v2 (S10): marks answers that were SAVED ON THE SERVER before the deadline (phone autosave), even if the final
    // Submit arrives late, e.g. because the phone was locked when the time ran out. No extra time is gained:
    // nothing typed after the deadline was ever accepted (see acceptsAnswers).
    public QuizResult submitSaved(QuizSession session, Map<Integer, Character> savedAnswers) throws QuizException {
        return mark(session, savedAnswers, false);
    }

    // v2 (S10): true while the server still takes answers for this attempt (deadline + the 30-second grace period).
    public boolean acceptsAnswers(QuizSession session) throws QuizException {
        try {
            return !QuizRules.isLate(session.getDeadline(), timeDAO.now());
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    private QuizResult mark(QuizSession session, Map<Integer, Character> answers, boolean refuseIfLate)
            throws QuizException {
        try {
            LocalDateTime now = timeDAO.now();   // server time: decides "late" and "answers visible"
            if (refuseIfLate && QuizRules.isLate(session.getDeadline(), now)) {
                throw new QuizException(QuizException.Kind.CONFLICT, "Time was up at " + session.getDeadline().format(TIME_FORMAT)
                        + ". Your answers were not accepted.");
            }
            QuizResult result = buildResult(session, answers, now);
            // S12: each answer is stored with the score (original letters), for the teacher's question difficulty
            List<Question> questions = QuizRules.originals(session.getQuestions());
            List<GivenAnswer> given = QuizRules.givenAnswers(questions,
                    QuizRules.toOriginalAnswers(session.getQuestions(), answers));
            if (!attemptDAO.submit(session.getAttemptId(), result.getScore(), result.getTotal(), given)) {
                throw new QuizException(QuizException.Kind.CONFLICT, "This quiz was already submitted.");
            }
            return result;
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // v2: the result of an already submitted attempt, worked out again for "show my result" later.
    // Uses the server's time NOW, so once the quiz has closed the correct answers appear.
    public QuizResult result(QuizSession session, Map<Integer, Character> answers) throws QuizException {
        try {
            return buildResult(session, answers, timeDAO.now());
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // v2: the quizzes this student has already submitted.
    public Set<Integer> submittedQuizIds(Student student) throws QuizException {
        try {
            return attemptDAO.findSubmittedQuizIds(student.getStudentId());
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    // Score, percent, message and the review. Correct answers only if the quiz has closed at 'now'.
    private QuizResult buildResult(QuizSession session, Map<Integer, Character> answers, LocalDateTime now) {
        Map<Integer, Character> original = QuizRules.toOriginalAnswers(session.getQuestions(), answers);
        int score = QuizRules.score(QuizRules.originals(session.getQuestions()), original);
        int total = session.getQuestions().size();
        int percent = QuizRules.percent(score, total);
        Quiz quiz = session.getQuiz();
        boolean showCorrect = QuizRules.answersVisible(quiz, now);
        String answersNote = showCorrect ? null
                : "Correct answers will be shown after " + quiz.getClosesAt().format(TIME_FORMAT) + ".";
        return new QuizResult(score, total, percent, QuizRules.message(percent),
                QuizRules.review(session.getQuestions(), answers, showCorrect), answersNote);
    }

    // MySQL error numbers we explain to the student.
    private static final int HOST_NOT_ALLOWED = 1130;   // a MySQL server at that IP, but not the teacher's
    private static final int ACCESS_DENIED = 1045;      // wrong user/password in db.properties

    // Turns a technical SQLException into a message a student can act on.
    // SQLState "08..." means the connection itself failed (wrong IP, MySQL off, firewall).
    private QuizException databaseError(SQLException e) {
        String state = e.getSQLState();
        if (state != null && state.startsWith("08")) {
            return new QuizException("Cannot reach the quiz server. Check the server IP and ask the teacher "
                    + "whether MySQL is running.", e);
        }
        if (e.getErrorCode() == HOST_NOT_ALLOWED) {
            return new QuizException("The computer at this IP refused the connection. "
                    + "Check that you typed the teacher's server IP.", e);
        }
        if (e.getErrorCode() == ACCESS_DENIED) {
            return new QuizException("The server rejected this laptop's login details. "
                    + "Ask the teacher to check db.properties.", e);
        }
        return new QuizException("Database error: " + e.getMessage(), e);
    }
}
