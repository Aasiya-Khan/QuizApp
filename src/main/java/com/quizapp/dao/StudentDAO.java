package com.quizapp.dao;

import com.quizapp.model.Student;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// Storeroom clerk for the students table.
public class StudentDAO {

    // Returns the student with this ID, or null if the ID is not on the class list.
    public Student findById(String studentId) throws SQLException {
        String sql = "SELECT student_id, name FROM students WHERE student_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Student(rs.getString("student_id"), rs.getString("name"));
                }
                return null;
            }
        }
    }
}
