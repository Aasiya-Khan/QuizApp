package com.quizapp.service;

import com.quizapp.model.Quiz;
import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;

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
    private static final class AttemptState {
        final String studentId;
        final QuizSession session;
        volatile Map<Integer, Character> answers;

        AttemptState(String studentId, QuizSession session) {
            this.studentId = studentId;
            this.session = session;
        }
    }

    private final QuizService quizService;
    // ConcurrentHashMap: many students' requests arrive at the same time on different threads.
    private final Map<String, Student> tokens = new ConcurrentHashMap<>();
    private final Map<Integer, AttemptState> attempts = new ConcurrentHashMap<>();

    public StudentSessions(QuizService quizService) {
        this.quizService = quizService;
    }

    // The ID must be on the class list. Returns a new random token, e.g. 3f2b9c1e-...
    // UUID = 122 random bits: impossible to guess, so a token can't be made up by another student.
    public String login(String studentId) throws QuizException {
        Student student = quizService.login(studentId);
        String token = UUID.randomUUID().toString();
        tokens.put(token, student);
        return token;
    }

    // "Show me your ticket": the student who owns this token.
    public Student studentFor(String token) throws QuizException {
        Student student = token == null ? null : tokens.get(token);
        if (student == null) {
            throw new QuizException(QuizException.Kind.NOT_LOGGED_IN, "Please log in first.");
        }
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
    public QuizSession start(Student student, int quizId) throws QuizException {
        QuizSession session = quizService.startQuiz(student, quizId);
        attempts.put(session.getAttemptId(), new AttemptState(student.getStudentId(), session));
        return session;
    }

    // answers: question_id -> letter clicked ON SCREEN. Marking happens here on the server.
    public QuizResult submit(Student student, int attemptId, Map<Integer, Character> answers) throws QuizException {
        AttemptState state = ownAttempt(student, attemptId);
        Map<Integer, Character> checked = checkAnswers(state.session, answers);
        synchronized (state) {   // two clicks on Submit at the same moment: only one gets through
            if (state.answers != null) {
                throw new QuizException(QuizException.Kind.CONFLICT, "This quiz was already submitted.");
            }
            QuizResult result = quizService.submit(state.session, checked);
            state.answers = checked;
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
