package com.quizapp.dao;

import com.quizapp.model.Question;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

// Storeroom clerk for the questions table.
public class QuestionDAO {

    // All questions of one quiz, in the order they were added.
    public List<Question> findByQuizId(int quizId) throws SQLException {
        String sql = "SELECT question_id, quiz_id, question_text, option_a, option_b, "
                + "option_c, option_d, correct_option "
                + "FROM questions WHERE quiz_id = ? ORDER BY question_id";
        List<Question> questions = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    questions.add(new Question(
                            rs.getInt("question_id"),
                            rs.getInt("quiz_id"),
                            rs.getString("question_text"),
                            rs.getString("option_a"),
                            rs.getString("option_b"),
                            rs.getString("option_c"),
                            rs.getString("option_d"),
                            rs.getString("correct_option").charAt(0)));
                }
            }
        }
        return questions;
    }
}
