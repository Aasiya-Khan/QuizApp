package com.quizapp.dao;

import com.quizapp.model.QuestionStats;
import com.quizapp.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

// S12: storeroom clerk for the answers table (rows are written by AttemptDAO.submit, together with the score).
public class AnswerDAO {

    // Per question of one test: how many students answered it and how many got it right, counted by the database.
    //   LEFT JOIN  keeps questions nobody has answered yet (their answers columns are NULL -> COUNT gives 0).
    //   GROUP BY   makes one result row per question; COUNT and SUM then work inside each group.
    //   SUM(CASE ...) counts only the rows where is_correct is true.
    public List<QuestionStats> statsByQuestion(int quizId) throws SQLException {
        String sql = "SELECT q.question_id, q.question_text, "
                + "COUNT(a.question_id) AS answered, "
                + "COALESCE(SUM(CASE WHEN a.is_correct THEN 1 ELSE 0 END), 0) AS correct "
                + "FROM questions q LEFT JOIN answers a ON a.question_id = q.question_id "
                + "WHERE q.quiz_id = ? "
                + "GROUP BY q.question_id, q.question_text "
                + "ORDER BY q.question_id";
        List<QuestionStats> stats = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quizId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stats.add(new QuestionStats(rs.getInt("question_id"), rs.getString("question_text"),
                            rs.getInt("answered"), rs.getInt("correct")));
                }
            }
        }
        return stats;
    }
}
