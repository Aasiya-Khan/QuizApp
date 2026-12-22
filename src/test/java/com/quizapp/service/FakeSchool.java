package com.quizapp.service;

import com.quizapp.dao.AttemptDAO;
import com.quizapp.dao.FocusEventDAO;
import com.quizapp.dao.QuestionDAO;
import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.StudentDAO;
import com.quizapp.dao.TimeDAO;
import com.quizapp.model.Attempt;
import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.GivenAnswer;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.Student;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// A tiny made-up school for tests: students S101 Ali and S102 Sara, quiz 1 "Java Basics" (open 10:00-12:00,
// 30 minutes, 3 questions with correct B, C, D) and an attempts "table" in memory. No MySQL needed.
// Change serverNow to move the server's clock.
public class FakeSchool {

    public static final LocalDateTime OPENS = LocalDateTime.of(2026, 12, 21, 10, 0);
    public static final LocalDateTime CLOSES = LocalDateTime.of(2026, 12, 21, 12, 0);
    public static final Quiz QUIZ = new Quiz(1, "Java Basics", "Java", OPENS, CLOSES, 30);
    public static final List<Question> QUESTIONS = List.of(
            new Question(11, 1, "Q1", "a1", "b1", "c1", "d1", 'B'),
            new Question(12, 1, "Q2", "a2", "b2", "c2", "d2", 'C'),
            new Question(13, 1, "Q3", "a3", "b3", "c3", "d3", 'D'));

    public volatile LocalDateTime serverNow = OPENS.plusMinutes(5);   // 10:05: the quiz is open

    // A real QuizService that uses these fake clerks.
    public QuizService service() {
        return new QuizService(new FakeStudents(), new FakeQuizzes(), new FakeQuestions(),
                new FakeAttempts(), new FakeTime());
    }

    public class FakeTime extends TimeDAO {
        @Override
        public LocalDateTime now() {
            return serverNow;
        }
    }

    public static class FakeStudents extends StudentDAO {
        @Override
        public Student findById(String id) {
            switch (id) {
                case "S101": return new Student("S101", "Ali");
                case "S102": return new Student("S102", "Sara");
                default:     return null;
            }
        }
    }

    public static class FakeQuizzes extends QuizDAO {
        @Override
        public List<Quiz> findAll() {
            return List.of(QUIZ);
        }

        @Override
        public Quiz findById(int quizId) {
            return quizId == 1 ? QUIZ : null;
        }
    }

    public static class FakeQuestions extends QuestionDAO {
        @Override
        public List<Question> findByQuizId(int quizId) {
            return quizId == 1 ? QUESTIONS : List.of();
        }
    }

    // Like the attempts table: one row per (quiz, student), auto-numbered IDs.
    public class FakeAttempts extends AttemptDAO {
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

        public final Map<Integer, List<GivenAnswer>> answers = new HashMap<>();   // S12: the answers "table"

        @Override
        public boolean submit(int attemptId, int score, int total, List<GivenAnswer> given) {
            for (Map.Entry<String, Attempt> e : rows.entrySet()) {
                Attempt a = e.getValue();
                if (a.getAttemptId() == attemptId && !a.isSubmitted()) {
                    e.setValue(new Attempt(attemptId, a.getQuizId(), a.getStudentId(), score, total,
                            a.getStartedAt(), serverNow));
                    answers.put(attemptId, List.copyOf(given));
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

    // S12: the focus_events "table" in memory.
    public static class FakeFocusEvents extends FocusEventDAO {
        public final List<FocusEvent> rows = new ArrayList<>();

        @Override
        public synchronized void insert(FocusEvent e) {
            rows.add(e);
        }

        @Override
        public synchronized FocusSummary summary(int attemptId) {
            return FocusSummary.of(rows.stream().filter(e -> e.attemptId() == attemptId).toList());
        }

        @Override
        public synchronized List<FocusEvent> findByQuiz(int quizId) {
            return List.copyOf(rows);   // the fake school has only quiz 1
        }
    }
}
