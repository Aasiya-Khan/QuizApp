package com.quizapp.service;

import com.quizapp.dao.FocusEventDAO;
import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Service layer (v2): the server's memory of WHO is logged in and WHICH attempts are running.
// Like a cloakroom: at login a student gets a ticket (token); every later request shows the ticket.
// The exam rules themselves stay in QuizService / QuizRules; this class adds the rules of the
// online flow: "you must be logged in", "you may only touch your own attempt", "letters are A-D".
// Everything is kept in memory: if the server restarts, students simply log in and press Start again
// (the attempt in MySQL is resumed with its original deadline).
public class StudentSessions {

    // One attempt as the server remembers it. answers stays null until it is submitted.
    // saved (S10): the answers so far, saved by the phone page after every tap, only while time is left.
    private static final class AttemptState {
        final String studentId;
        final QuizSession session;
        volatile Map<Integer, Character> answers;
        volatile Map<Integer, Character> saved;

        AttemptState(String studentId, QuizSession session, Map<Integer, Character> saved) {
            this.studentId = studentId;
            this.session = session;
            this.saved = saved;
        }
    }

    private final QuizService quizService;
    private final LiveMonitor monitor;   // S11: tells the teacher's Live page what happens
    private final FocusEventDAO focusEvents;   // S12: "left the test" flags
    // ConcurrentHashMap: many students' requests arrive at the same time on different threads.
    private final Map<String, Student> tokens = new ConcurrentHashMap<>();
    private final Map<Integer, AttemptState> attempts = new ConcurrentHashMap<>();

    public StudentSessions(QuizService quizService) {
        this(quizService, new LiveMonitor());
    }

    public StudentSessions(QuizService quizService, LiveMonitor monitor) {
        this(quizService, monitor, new FocusEventDAO());
    }

    // S12: tests pass a fake FocusEventDAO that keeps the flags in memory.
    public StudentSessions(QuizService quizService, LiveMonitor monitor, FocusEventDAO focusEvents) {
        this.quizService = quizService;
        this.monitor = monitor;
        this.focusEvents = focusEvents;
    }

    public LiveMonitor monitor() {
        return monitor;
    }

    // The ID must be on the class list. Returns a new random token, e.g. 3f2b9c1e-...
    // UUID = 122 random bits: impossible to guess, so a token can't be made up by another student.
    public String login(String studentId) throws QuizException {
        Student student = quizService.login(studentId);
        String token = UUID.randomUUID().toString();
        tokens.put(token, student);
        monitor.loggedIn(student);
        return token;
    }

    // "Show me your ticket": the student who owns this token.
    public Student studentFor(String token) throws QuizException {
        Student student = token == null ? null : tokens.get(token);
        if (student == null) {
            throw new QuizException(QuizException.Kind.NOT_LOGGED_IN, "Please log in first.");
        }
        monitor.seen(student.getStudentId());   // S11: every request with a token = "still there"
        return student;
    }

    public List<Quiz> quizzes() throws QuizException {
        return quizService.listQuizzes();
    }

    public Set<Integer> submittedQuizIds(Student student) throws QuizException {
        return quizService.submittedQuizIds(student);
    }

    // All the v1 rules are checked by QuizService.startQuiz (open window, one attempt, server clock,
    // resume with the original deadline). We only remember the session, including its shuffled order.
    // S10: pressing Start again (a reload on a phone) keeps the answers already saved for this attempt.
    public QuizSession start(Student student, int quizId) throws QuizException {
        QuizSession session = quizService.startQuiz(student, quizId);
        AttemptState state = attempts.compute(session.getAttemptId(), (id, old) ->
                new AttemptState(student.getStudentId(), session, old == null ? Map.of() : old.saved));
        monitor.started(student, session);
        if (!state.saved.isEmpty()) {
            monitor.answered(student, state.saved.size());
        }
        return session;
    }

    // S10: the answers saved so far (question_id -> letter ON SCREEN), so a reloaded page can show them again.
    public Map<Integer, Character> savedAnswers(Student student, int attemptId) throws QuizException {
        return ownAttempt(student, attemptId).saved;
    }

    // S10 autosave: the phone sends ALL its answers so far after every tap. Sending the same thing twice changes
    // nothing (idempotent), so a retry after a network hiccup is safe. Refused once the time is up (no extra time).
    public int saveAnswers(Student student, int attemptId, Map<Integer, Character> answers) throws QuizException {
        AttemptState state = ownAttempt(student, attemptId);
        Map<Integer, Character> checked = checkAnswers(state.session, answers);
        synchronized (state) {
            if (state.answers != null) {
                throw new QuizException(QuizException.Kind.CONFLICT, "This quiz was already submitted.");
            }
            if (!quizService.acceptsAnswers(state.session)) {
                throw new QuizException(QuizException.Kind.CONFLICT, "Time is up: this answer was not saved.");
            }
            state.saved = Map.copyOf(checked);
            monitor.answered(student, checked.size());
            return checked.size();
        }
    }

    // answers: question_id -> letter clicked ON SCREEN. Marking happens here on the server.
    public QuizResult submit(Student student, int attemptId, Map<Integer, Character> answers) throws QuizException {
        AttemptState state = ownAttempt(student, attemptId);
        Map<Integer, Character> checked = checkAnswers(state.session, answers);
        synchronized (state) {   // two clicks on Submit at the same moment: only one gets through
            if (state.answers != null) {
                throw new QuizException(QuizException.Kind.CONFLICT, "This quiz was already submitted.");
            }
            // S10: too late (e.g. the phone was locked when time ran out)? Then mark the answers that were saved
            // in time instead of refusing everything. With nothing saved (desktop app) the v1 rule stays: refused.
            if (!state.saved.isEmpty() && !quizService.acceptsAnswers(state.session)) {
                QuizResult result = quizService.submitSaved(state.session, state.saved);
                state.answers = state.saved;
                monitor.submitted(student, state.session, result.getScore(), result.getTotal());
                return result;
            }
            QuizResult result = quizService.submit(state.session, checked);
            state.answers = checked;
            monitor.submitted(student, state.session, result.getScore(), result.getTotal());
            return result;
        }
    }

    // The same result again (e.g. the student reopens it). Correct answers appear once the quiz has closed.
    public QuizResult result(Student student, int attemptId) throws QuizException {
        AttemptState state = ownAttempt(student, attemptId);
        if (state.answers == null) {
            throw new QuizException(QuizException.Kind.CONFLICT, "This quiz has not been submitted yet.");
        }
        return quizService.result(state.session, state.answers);
    }

    // S12: the student left the test and came back (or the attempt ended while they were away).
    // Returns true if it was stored as a flag; false if it was ignored: 2 seconds or less, or the attempt was
    // already submitted. Another student's attempt is refused (ownAttempt). The server's clock decides the times.
    public boolean recordFocusEvent(Student student, int attemptId, Long leftAt, Long backAt, Long sentAt)
            throws QuizException {
        AttemptState state = ownAttempt(student, attemptId);
        synchronized (state) {   // not at the same moment as a Submit of this attempt
            if (state.answers != null) {
                return false;    // submitted: the attempt is over, nothing more is recorded
            }
            QuizSession session = state.session;
            FocusEvent event = FocusRules.toEvent(attemptId, session.getQuiz(), session.getDeadline(),
                    leftAt, backAt, sentAt, quizService.serverNow());
            if (event == null) {
                return false;    // a blip of 2 s or less
            }
            try {
                focusEvents.insert(event);
                FocusSummary summary = focusEvents.summary(attemptId);
                monitor.focus(student, session, summary);
            } catch (SQLException e) {
                throw new QuizException("The database could not be reached or failed.", e);
            }
            return true;
        }
    }

    // The attempt must exist and belong to this student.
    private AttemptState ownAttempt(Student student, int attemptId) throws QuizException {
        AttemptState state = attempts.get(attemptId);
        if (state == null) {
            throw new QuizException(QuizException.Kind.NOT_FOUND,
                    "Attempt not found. If the server was restarted, start the quiz again to continue.");
        }
        if (!state.studentId.equals(student.getStudentId())) {
            throw new QuizException(QuizException.Kind.NOT_ALLOWED, "This is not your attempt.");
        }
        return state;
    }

    // Only questions of this quiz, and only the letters A-D. Anything else is a broken request.
    static Map<Integer, Character> checkAnswers(QuizSession session, Map<Integer, Character> answers)
            throws QuizException {
        Set<Integer> questionIds = new HashSet<>();
        for (ShuffledQuestion q : session.getQuestions()) {
            questionIds.add(q.getQuestionId());
        }
        Map<Integer, Character> checked = new HashMap<>();
        if (answers == null) {
            return checked;   // nothing answered: allowed, scores 0
        }
        for (Map.Entry<Integer, Character> e : answers.entrySet()) {
            Character letter = e.getValue() == null ? null : Character.toUpperCase(e.getValue());
            if (!questionIds.contains(e.getKey()) || letter == null || letter < 'A' || letter > 'D') {
                throw new QuizException(QuizException.Kind.INVALID,
                        "Invalid answer for question " + e.getKey() + ": use A, B, C or D.");
            }
            checked.put(e.getKey(), letter);
        }
        return checked;
    }
}
