package com.quizapp.dao;

import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// S12: storeroom clerk for the focus_events table ("left the test" flags).
public class FocusEventDAO {

    public void insert(FocusEvent e) throws SQLException {
        String sql = "INSERT INTO focus_events (attempt_id, left_at, back_at, seconds_away) VALUES (?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, e.attemptId());
            ps.setObject(2, e.leftAt());
            ps.setObject(3, e.backAt());
            ps.setInt(4, e.secondsAway());
            ps.executeUpdate();
        }
    }

    // How many flags this attempt has and the total time away. COUNT and SUM work over all its rows;
    // COALESCE turns SUM's NULL (no rows at all) into 0.
    public FocusSummary summary(int attemptId) throws SQLException {
        String sql = "SELECT COUNT(*), COALESCE(SUM(seconds_away), 0) FROM focus_events WHERE attempt_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, attemptId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new FocusSummary(rs.getInt(1), rs.getInt(2));
            }
        }
    }

    // Every flag of every attempt at one quiz, oldest first. focus_events has no quiz_id, so we JOIN attempts
    // to find which quiz each event belongs to.
    public List<FocusEvent> findByQuiz(int quizId) throws SQLException {
        String sql = "SELECT f.attempt_id, f.left_at, f.back_at, f.seconds_away "
                + "FROM focus_events f JOIN attempts a ON a.attempt_id = f.attempt_id "
                + "WHERE a.quiz_id = ? ORDER BY f.attempt_id, f.left_at";
        List<FocusEvent> events = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    events.add(new FocusEvent(rs.getInt("attempt_id"),
                            rs.getObject("left_at", LocalDateTime.class),
                            rs.getObject("back_at", LocalDateTime.class),
                            rs.getInt("seconds_away")));
                }
            }
        }
        return events;
    }
}
