package com.quizapp.dao;

import java.util.List;
import java.util.ArrayList;
import com.quizapp.model.ResultRow;
import com.quizapp.model.Attempt;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

// Storeroom clerk for the attempts table.
public class AttemptDAO {

    // The student's attempt at this quiz, or null if they have not started it.
    public Attempt findByQuizAndStudent(int quizId, String studentId) throws SQLException {
        String sql = "SELECT attempt_id, quiz_id, student_id, score, total, started_at, submitted_at "
                + "FROM attempts WHERE quiz_id = ? AND student_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            ps.setString(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Attempt(
                        rs.getInt("attempt_id"),
                        rs.getInt("quiz_id"),
                        rs.getString("student_id"),
                        rs.getObject("score", Integer.class),   // may be NULL
                        rs.getObject("total", Integer.class),   // may be NULL
                        rs.getObject("started_at", LocalDateTime.class),
                        rs.getObject("submitted_at", LocalDateTime.class));
            }
        }
    }

    // Records that the student has started the quiz; returns the new attempt_id.
    // If the student already has an attempt, MySQL's UNIQUE (quiz_id, student_id)
    // rejects the insert and this throws SQLIntegrityConstraintViolationException.
    public int start(int quizId, String studentId) throws SQLException {
        String sql = "INSERT INTO attempts (quiz_id, student_id) VALUES (?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, quizId);
            ps.setString(2, studentId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    // Saves the final score. "submitted_at IS NULL" makes sure a test can only be submitted once.
    // Returns true if the score was saved, false if it was already submitted.
    public boolean submit(int attemptId, int score, int total) throws SQLException {
        String sql = "UPDATE attempts SET score = ?, total = ?, submitted_at = NOW() "
                + "WHERE attempt_id = ? AND submitted_at IS NULL";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, score);
            ps.setInt(2, total);
            ps.setInt(3, attemptId);
            return ps.executeUpdate() == 1;
        }
    }

    // v2: the IDs of the quizzes this student has already submitted (for "alreadyAttempted" in the quiz list).
    public Set<Integer> findSubmittedQuizIds(String studentId) throws SQLException {
        String sql = "SELECT quiz_id FROM attempts WHERE student_id = ? AND submitted_at IS NOT NULL";
        Set<Integer> ids = new HashSet<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt("quiz_id"));
                }
            }
        }
        return ids;
    }

    // ---- S9: the teacher's results ----

    // Every attempt at one quiz with the student's name (JOIN), best score first, then by name.
    public List<ResultRow> findResults(int quizId) throws SQLException {
        String sql = "SELECT a.attempt_id, a.student_id, s.name, a.score, a.total, a.started_at, a.submitted_at "
                + "FROM attempts a JOIN students s ON s.student_id = a.student_id "
                + "WHERE a.quiz_id = ? ORDER BY a.score DESC, s.name";
        List<ResultRow> rows = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new ResultRow(rs.getInt("attempt_id"), rs.getString("student_id"), rs.getString("name"),
                            rs.getObject("score", Integer.class), rs.getObject("total", Integer.class),
                            rs.getObject("started_at", LocalDateTime.class),
                            rs.getObject("submitted_at", LocalDateTime.class)));
                }
            }
        }
        return rows;
    }

    // Resets an attempt: the row is deleted, so the student can start the quiz again. False if there is none.
    public boolean delete(int attemptId) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM attempts WHERE attempt_id = ?")) {
            ps.setInt(1, attemptId);
            return ps.executeUpdate() == 1;
        }
    }
}
