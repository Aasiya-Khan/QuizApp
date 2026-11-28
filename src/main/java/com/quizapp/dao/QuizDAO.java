package com.quizapp.dao;

import com.quizapp.model.Quiz;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
}
