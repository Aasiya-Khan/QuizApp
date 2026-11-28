package com.quizapp.dao;

import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

// Asks MySQL for the current time.
// The server's clock is the official exam clock: student laptops may be set wrong,
// and quiz times (opens_at, closes_at, started_at) were all made with MySQL's NOW().
public class TimeDAO {

    public LocalDateTime now() throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT NOW()");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getObject(1, LocalDateTime.class);
        }
    }
}
