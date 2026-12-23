package com.quizapp.service;

import com.quizapp.dao.AnswerDAO;
import com.quizapp.dao.AttemptDAO;
import com.quizapp.dao.FocusEventDAO;
import com.quizapp.dao.QuestionDAO;
import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.StudentDAO;
import com.quizapp.dao.TimeDAO;
import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.LiveRow;
import com.quizapp.model.Question;
import com.quizapp.model.QuestionDifficulty;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizSummary;
import com.quizapp.model.ResultRow;
import com.quizapp.model.Student;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

// S9: the rules of the teacher dashboard. The API only checks the login and passes requests on; every decision
// (what may be changed, when, and what it does to students' attempts) is made here.
public class TeacherService {

    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final QuizDAO quizDAO;
    private final AttemptDAO attemptDAO;
    private final StudentDAO studentDAO;
    private final FocusEventDAO focusEventDAO;   // S12
    private final AnswerDAO answerDAO;           // S12
    private final TimeDAO timeDAO = new TimeDAO();
    private final QuestionDAO questionDAO = new QuestionDAO();   // S14
    private final ImportService imports;

    public TeacherService() {
        this(new QuizDAO(), new AttemptDAO(), new StudentDAO());
    }

    public TeacherService(QuizDAO quizDAO, AttemptDAO attemptDAO, StudentDAO studentDAO) {
        this(quizDAO, attemptDAO, studentDAO, new FocusEventDAO(), new AnswerDAO());
    }

    public TeacherService(QuizDAO quizDAO, AttemptDAO attemptDAO, StudentDAO studentDAO, FocusEventDAO focusEventDAO,
                          AnswerDAO answerDAO) {
        this.answerDAO = answerDAO;
        this.quizDAO = quizDAO;
        this.attemptDAO = attemptDAO;
        this.studentDAO = studentDAO;
        this.focusEventDAO = focusEventDAO;
        this.imports = new ImportService(studentDAO, quizDAO);
    }

    // ---- tests ----

    public List<QuizSummary> tests() throws QuizException {
        try {
            return quizDAO.findSummaries();
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // A new test with its questions (same checks as the host screen's import). Returns the new quiz id.
    public int createTest(String title, String topic, String opens, String closes, String duration, String csv)
            throws QuizException {
        return imports.importTest(title, topic, opens, closes, duration, csv);
    }

    // Title, topic, window and duration may always be changed (e.g. give the class 10 more minutes).
    public void updateTest(int quizId, String title, String topic, String opens, String closes, String duration)
            throws QuizException {
        Quiz checked = ImportService.checkTestDetails(title, topic, opens, closes, duration);
        Quiz quiz = new Quiz(quizId, checked.getTitle(), checked.getTopic(), checked.getOpensAt(),
                checked.getClosesAt(), checked.getDurationMinutes());
        try {
            if (!quizDAO.update(quiz)) {
                throw notFound();
            }
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // S14: the questions with their correct option, in id order, for the dashboard's question editor.
    // Only the teacher may see these: students get their questions from QuizService, without the correct option.
    public List<Question> questions(int quizId) throws QuizException {
        try {
            if (quizDAO.findById(quizId) == null) {
                throw notFound();
            }
            return questionDAO.findByQuizId(quizId);
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // New questions replace the old ones, but only before anyone has started: otherwise scores and reviews
    // of students who already wrote it would no longer match their questions.
    public int replaceQuestions(int quizId, String csv) throws QuizException {
        List<Question> questions = ImportService.checkQuestions(csv);
        try {
            if (quizDAO.findById(quizId) == null) {
                throw notFound();
            }
            if (quizDAO.countAttempts(quizId) > 0) {
                throw new QuizException(QuizException.Kind.CONFLICT, "Students have already started this test, so "
                        + "its questions can't be changed. Create a new test instead (or delete this one).");
            }
            quizDAO.replaceQuestions(quizId, questions);
            return questions.size();
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // Deletes the test with all its questions and results (the page asks for confirmation first).
    public void deleteTest(int quizId) throws QuizException {
        try {
            if (!quizDAO.delete(quizId)) {
                throw notFound();
            }
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // ---- results ----

    public List<ResultRow> results(int quizId) throws QuizException {
        try {
            if (quizDAO.findById(quizId) == null) {
                throw notFound();
            }
            return attemptDAO.findResults(quizId);
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // S12: every "left the test" flag of this test, grouped by attempt (attempt_id -> its flags, oldest first).
    // An attempt without flags is simply not in the map.
    public Map<Integer, List<FocusEvent>> focusEvents(int quizId) throws QuizException {
        try {
            Map<Integer, List<FocusEvent>> byAttempt = new HashMap<>();
            for (FocusEvent e : focusEventDAO.findByQuiz(quizId)) {
                byAttempt.computeIfAbsent(e.attemptId(), id -> new ArrayList<>()).add(e);
            }
            return byAttempt;
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // The results as CSV for Excel / Google Sheets.
    // S12: plus the "suspected cheating" flags: how many, total seconds away, and each time (left-back, seconds).
    public String resultsCsv(int quizId) throws QuizException {
        StringBuilder csv = new StringBuilder("student_id,name,score,total,percent,started_at,submitted_at,"
                + "suspected_cheating_flags,seconds_away,times_away\r\n");
        List<ResultRow> rows = results(quizId);
        Map<Integer, List<FocusEvent>> flags = focusEvents(quizId);
        for (ResultRow r : rows) {
            List<FocusEvent> own = flags.getOrDefault(r.attemptId(), List.of());
            FocusSummary summary = FocusSummary.of(own);
            csv.append(cell(r.studentId())).append(',')
               .append(cell(r.name())).append(',')
               .append(r.score() == null ? "" : r.score()).append(',')
               .append(r.total() == null ? "" : r.total()).append(',')
               .append(r.score() == null || r.total() == null || r.total() == 0 ? ""
                       : String.valueOf(Math.round(100.0 * r.score() / r.total()))).append(',')
               .append(r.startedAt() == null ? "" : r.startedAt().format(CSV_TIME)).append(',')
               .append(r.submittedAt() == null ? "" : r.submittedAt().format(CSV_TIME)).append(',')
               .append(summary.count()).append(',')
               .append(summary.totalSeconds()).append(',')
               .append(cell(timesAway(own))).append("\r\n");
        }
        return csv.toString();
    }

    // "10:12:05-10:12:40 (35 s); 10:20:00-10:20:09 (9 s)"
    static String timesAway(List<FocusEvent> events) {
        StringBuilder text = new StringBuilder();
        for (FocusEvent e : events) {
            if (text.length() > 0) {
                text.append("; ");
            }
            text.append(e.leftAt().format(CLOCK)).append('-').append(e.backAt().format(CLOCK))
                .append(" (").append(e.secondsAway()).append(" s)");
        }
        return text.toString();
    }

    // ---- S12: question difficulty ----

    // Each question of the test with answered / correct / % correct and Easy, Medium or Hard; hardest first.
    // The database counts (AnswerDAO, GROUP BY); the rules (labels, order) are in DifficultyRules.
    public List<QuestionDifficulty> difficulty(int quizId) throws QuizException {
        try {
            if (quizDAO.findById(quizId) == null) {
                throw notFound();
            }
            return DifficultyRules.rank(answerDAO.statsByQuestion(quizId));
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // The difficulty table as a second CSV file (same order as on the page: hardest first).
    public String difficultyCsv(int quizId) throws QuizException {
        StringBuilder csv = new StringBuilder("question_number,question,answered,correct,percent_correct,difficulty\r\n");
        for (QuestionDifficulty d : difficulty(quizId)) {
            csv.append(d.number()).append(',')
               .append(cell(d.text())).append(',')
               .append(d.answered()).append(',')
               .append(d.correct()).append(',')
               .append(d.percent() == null ? "" : d.percent()).append(',')
               .append(d.label()).append("\r\n");
        }
        return csv.toString();
    }

    // Lets a student take the test again (e.g. the laptop died and the time ran out): the attempt is deleted.
    public void resetAttempt(int attemptId) throws QuizException {
        try {
            if (!attemptDAO.delete(attemptId)) {
                throw new QuizException(QuizException.Kind.NOT_FOUND, "Attempt not found.");
            }
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // ---- S11: live view ----

    // The Live page's full picture of one test: every student on the class list with a status. The database knows
    // who started and submitted; the LiveMonitor (memory) knows who is logged in, connected and how many answered.
    // Sent when the page opens and after every reconnect; events keep it up to date in between.
    public LiveSnapshot live(int quizId, LiveMonitor monitor) throws QuizException {
        try {
            Quiz quiz = quizDAO.findById(quizId);
            if (quiz == null) {
                throw notFound();
            }
            LocalDateTime now = timeDAO.now();
            Map<String, ResultRow> attempts = new HashMap<>();
            for (ResultRow r : attemptDAO.findResults(quizId)) {
                attempts.put(r.studentId(), r);
            }
            Map<Integer, List<FocusEvent>> flags = focusEvents(quizId);
            List<LiveRow> rows = new ArrayList<>();
            for (Student s : studentDAO.findAll()) {
                ResultRow attempt = attempts.get(s.getStudentId());
                FocusSummary summary = attempt == null ? FocusSummary.NONE
                        : FocusSummary.of(flags.getOrDefault(attempt.attemptId(), List.of()));
                rows.add(liveRow(quiz, s, attempt, monitor.presence(s.getStudentId(), quizId), now, summary));
            }
            return new LiveSnapshot(quiz, now, rows);
        } catch (SQLException e) {
            throw db(e);
        }
    }

    public record LiveSnapshot(Quiz quiz, LocalDateTime serverNow, List<LiveRow> rows) { }

    // The status rules, in order: submitted -> time up -> disconnected -> writing -> logged in -> not started.
    static LiveRow liveRow(Quiz quiz, Student s, ResultRow attempt, LiveMonitor.Presence presence, LocalDateTime now,
                           FocusSummary flags) {
        if (attempt == null) {
            return new LiveRow(s.getStudentId(), s.getName(), presence.loggedIn() ? "LOGGED_IN" : "NOT_STARTED",
                    null, null, null, null, null, 0, 0);
        }
        LocalDateTime deadline = QuizRules.deadline(quiz, attempt.startedAt());
        String status;
        if (attempt.isSubmitted()) {
            status = "SUBMITTED";
        } else if (QuizRules.isLate(deadline, now)) {
            status = "TIME_UP";
        } else if (!presence.connected()) {
            status = "DISCONNECTED";
        } else {
            status = "WRITING";
        }
        return new LiveRow(s.getStudentId(), s.getName(), status, attempt.attemptId(), deadline,
                attempt.isSubmitted() ? null : presence.answered(), attempt.score(), attempt.total(),
                flags.count(), flags.totalSeconds());
    }

    // ---- class list ----

    public List<Student> students() throws QuizException {
        try {
            return studentDAO.findAll();
        } catch (SQLException e) {
            throw db(e);
        }
    }

    public String importClassList(String csv) throws QuizException {
        return imports.importClassList(csv);
    }

    public Student addStudent(String studentId, String name) throws QuizException {
        Student s = ImportService.checkStudent(studentId, name);
        try {
            studentDAO.insert(s);
            return s;
        } catch (SQLIntegrityConstraintViolationException duplicate) {
            throw new QuizException(QuizException.Kind.CONFLICT, "Student ID " + s.getStudentId() + " is already on the list.");
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // Removes the student and their results (the page asks for confirmation first).
    public void removeStudent(String studentId) throws QuizException {
        try {
            if (!studentDAO.delete(studentId)) {
                throw new QuizException(QuizException.Kind.NOT_FOUND, "Student not found: " + studentId);
            }
        } catch (SQLException e) {
            throw db(e);
        }
    }

    // ---- helpers ----

    // A CSV cell: quoted if it contains , " or a line break. A cell that starts with = + - @ is made safe with a
    // leading ' so Excel shows it as text instead of running it as a formula (CSV injection).
    static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static QuizException notFound() {
        return new QuizException(QuizException.Kind.NOT_FOUND, "Test not found.");
    }

    private static QuizException db(SQLException e) {
        return new QuizException("The database could not be reached or failed.", e);
    }
}
