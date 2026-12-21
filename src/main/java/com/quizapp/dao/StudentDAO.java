package com.quizapp.dao;

import java.util.ArrayList;
import com.quizapp.model.Student;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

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

    // How many students are on the class list (shown on the host screen).
    public int count() throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM students");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // S7: saves a whole class list in ONE transaction: all students, or (if anything fails) none.
    // An ID that already exists gets the new name (UPDATE); a new ID is added (INSERT).
    // This UPDATE-then-INSERT works the same in H2 and MySQL. Returns {added, updated}.
    public int[] saveAll(List<Student> students) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);   // start a transaction: nothing is final until commit()
            try (PreparedStatement update = conn.prepareStatement("UPDATE students SET name = ? WHERE student_id = ?");
                 PreparedStatement insert = conn.prepareStatement("INSERT INTO students (student_id, name) VALUES (?, ?)")) {
                int added = 0;
                int updated = 0;
                for (Student s : students) {
                    update.setString(1, s.getName());
                    update.setString(2, s.getStudentId());
                    if (update.executeUpdate() == 1) {
                        updated++;
                    } else {
                        insert.setString(1, s.getStudentId());
                        insert.setString(2, s.getName());
                        insert.executeUpdate();
                        added++;
                    }
                }
                conn.commit();           // everything worked: make it permanent
                return new int[] {added, updated};
            } catch (SQLException e) {
                conn.rollback();         // something failed: undo every row of this import
                throw e;
            }
        }
    }

    // ---- S9: the teacher's class list ----

    // The whole class list, sorted by ID.
    public List<Student> findAll() throws SQLException {
        List<Student> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT student_id, name FROM students ORDER BY student_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Student(rs.getString("student_id"), rs.getString("name")));
            }
        }
        return list;
    }

    // Adds one student. An ID that already exists makes the database throw (PRIMARY KEY).
    public void insert(Student s) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT INTO students (student_id, name) VALUES (?, ?)")) {
            ps.setString(1, s.getStudentId());
            ps.setString(2, s.getName());
            ps.executeUpdate();
        }
    }

    // Removes a student AND their attempts, in one transaction (attempts point to students, so they go first).
    // False if there is no such student.
    public boolean delete(String studentId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement attempts = conn.prepareStatement("DELETE FROM attempts WHERE student_id = ?");
                 PreparedStatement student = conn.prepareStatement("DELETE FROM students WHERE student_id = ?")) {
                attempts.setString(1, studentId);
                attempts.executeUpdate();
                student.setString(1, studentId);
                boolean found = student.executeUpdate() == 1;
                conn.commit();
                return found;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }
}
