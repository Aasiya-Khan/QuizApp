package com.quizapp.dao;

import com.quizapp.model.QuizSummary;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Storeroom clerk for the quizzes table.
// It only fetches rows; deciding whether a quiz is open is the Service's job (Sprint 2).
public class QuizDAO {

    private static final String COLUMNS =
            "quiz_id, title, topic, opens_at, closes_at, duration_minutes";

    // All quizzes, earliest opening time first.
    public List<Quiz> findAll() throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM quizzes ORDER BY opens_at";
        List<Quiz> quizzes = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                quizzes.add(mapRow(rs));
            }
        }
        return quizzes;
    }

    // One quiz by its ID, or null if there is no such quiz.
    public Quiz findById(int quizId) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM quizzes WHERE quiz_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    // Copies the current row of the ResultSet into a Quiz object.
    private Quiz mapRow(ResultSet rs) throws SQLException {
        return new Quiz(
                rs.getInt("quiz_id"),
                rs.getString("title"),
                rs.getString("topic"),
                rs.getObject("opens_at", LocalDateTime.class),
                rs.getObject("closes_at", LocalDateTime.class),
                rs.getInt("duration_minutes"));
    }

    // S7: saves a new quiz and all its questions in ONE transaction, so a test is never half-saved.
    // Returns the new quiz_id (the AUTO_INCREMENT value the database gave it).
    public int insertWithQuestions(Quiz quiz, List<Question> questions) throws SQLException {
        String quizSql = "INSERT INTO quizzes (title, topic, opens_at, closes_at, duration_minutes) VALUES (?, ?, ?, ?, ?)";
        String questionSql = "INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, "
                + "correct_option) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);   // start a transaction
            try (PreparedStatement qs = conn.prepareStatement(quizSql, Statement.RETURN_GENERATED_KEYS);
                 PreparedStatement ps = conn.prepareStatement(questionSql)) {
                qs.setString(1, quiz.getTitle());
                qs.setString(2, quiz.getTopic());
                qs.setObject(3, quiz.getOpensAt());
                qs.setObject(4, quiz.getClosesAt());
                qs.setInt(5, quiz.getDurationMinutes());
                qs.executeUpdate();
                int quizId;
                try (ResultSet keys = qs.getGeneratedKeys()) {
                    keys.next();
                    quizId = keys.getInt(1);
                }
                for (Question q : questions) {
                    ps.setInt(1, quizId);
                    ps.setString(2, q.getQuestionText());
                    ps.setString(3, q.getOptionA());
                    ps.setString(4, q.getOptionB());
                    ps.setString(5, q.getOptionC());
                    ps.setString(6, q.getOptionD());
                    ps.setString(7, String.valueOf(q.getCorrectOption()));
                    ps.addBatch();       // collect all questions, then send them together
                }
                ps.executeBatch();
                conn.commit();           // quiz and questions become permanent together
                return quizId;
            } catch (SQLException e) {
                conn.rollback();         // e.g. one bad question: the quiz row is removed again too
                throw e;
            }
        }
    }

    // ---- S9: the teacher's test management ----

    // Every quiz with its number of questions, started attempts and submitted attempts (one query, sub-selects).
    public List<QuizSummary> findSummaries() throws SQLException {
        String sql = "SELECT " + COLUMNS + ", "
                + "(SELECT COUNT(*) FROM questions x WHERE x.quiz_id = q.quiz_id) AS question_count, "
                + "(SELECT COUNT(*) FROM attempts a WHERE a.quiz_id = q.quiz_id) AS started_count, "
                + "(SELECT COUNT(*) FROM attempts a WHERE a.quiz_id = q.quiz_id AND a.submitted_at IS NOT NULL) "
                + "AS submitted_count FROM quizzes q ORDER BY opens_at";
        List<QuizSummary> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new QuizSummary(mapRow(rs), rs.getInt("question_count"), rs.getInt("started_count"),
                        rs.getInt("submitted_count")));
            }
        }
        return list;
    }

    // Changes title, topic, window and duration. Returns false if there is no such quiz.
    public boolean update(Quiz quiz) throws SQLException {
        String sql = "UPDATE quizzes SET title = ?, topic = ?, opens_at = ?, closes_at = ?, duration_minutes = ? "
                + "WHERE quiz_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, quiz.getTitle());
            ps.setString(2, quiz.getTopic());
            ps.setObject(3, quiz.getOpensAt());
            ps.setObject(4, quiz.getClosesAt());
            ps.setInt(5, quiz.getDurationMinutes());
            ps.setInt(6, quiz.getQuizId());
            return ps.executeUpdate() == 1;
        }
    }

    // Deletes the quiz; ON DELETE CASCADE removes its questions and attempts too. False if there is no such quiz.
    public boolean delete(int quizId) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM quizzes WHERE quiz_id = ?")) {
            ps.setInt(1, quizId);
            return ps.executeUpdate() == 1;
        }
    }

    // Replaces ALL questions of a quiz in one transaction (old ones out, new ones in, or nothing changes).
    public void replaceQuestions(int quizId, List<Question> questions) throws SQLException {
        String insert = "INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, "
                + "correct_option) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement del = conn.prepareStatement("DELETE FROM questions WHERE quiz_id = ?");
                 PreparedStatement ps = conn.prepareStatement(insert)) {
                del.setInt(1, quizId);
                del.executeUpdate();
                for (Question q : questions) {
                    ps.setInt(1, quizId);
                    ps.setString(2, q.getQuestionText());
                    ps.setString(3, q.getOptionA());
                    ps.setString(4, q.getOptionB());
                    ps.setString(5, q.getOptionC());
                    ps.setString(6, q.getOptionD());
                    ps.setString(7, String.valueOf(q.getCorrectOption()));
                    ps.addBatch();
                }
                ps.executeBatch();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    // How many students have started (or submitted) this quiz.
    public int countAttempts(int quizId) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM attempts WHERE quiz_id = ?")) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
