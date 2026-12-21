package com.quizapp.util;

import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import com.quizapp.service.QuizException;
import com.quizapp.service.QuizService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The built-in H2 database in a temporary folder (deleted after each test), with the REAL DAOs. No MySQL needed.
class H2SchemaTest {

    @TempDir
    Path folder;

    @BeforeEach
    void useTemporaryH2() {
        Properties settings = new Properties();
        settings.setProperty("db.type", "h2");
        settings.setProperty("db.h2.folder", folder.toString());
        DBConnection.useSettings(settings);
    }

    // SHUTDOWN closes the H2 file (it stays open because of DB_CLOSE_DELAY=-1), so the temp folder can be deleted.
    @AfterEach
    void closeAndGoBackToDbProperties() throws SQLException {
        try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
            st.execute("SHUTDOWN");
        }
        DBConnection.useSettings(null);
    }

    @Test
    void firstConnectionCreatesTheFileAndAllFourTables() throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            for (String table : new String[] {"quizzes", "questions", "students", "attempts"}) {
                assertEquals(0, count(conn, "SELECT COUNT(*) FROM " + table), table + " exists and is empty");
            }
        }
        assertTrue(Files.exists(folder.resolve("quizapp.mv.db")), "the database is one file in the folder");
    }

    @Test
    void creatingTheSchemaAgainKeepsTheData() throws SQLException {
        try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
            st.execute("INSERT INTO students VALUES ('S101', 'Ali')");
            H2Schema.create(conn);   // like the next start of the app
            assertEquals(1, count(conn, "SELECT COUNT(*) FROM students"));
        }
    }

    @Test
    void theDatabaseRulesFromSchemaSqlAreThere() throws SQLException {
        try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
            st.execute("INSERT INTO quizzes (title, opens_at, closes_at) VALUES ('T', NOW(), NOW())");
            // correct_option must be A-D (CHECK)
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, correct_option)"
                            + " VALUES (1, 'Q', 'a', 'b', 'c', 'd', 'E')"));
            // an attempt needs a real student (FOREIGN KEY)
            assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO attempts (quiz_id, student_id) VALUES (1, 'NOBODY')"));
        }
    }

    @Test
    void theWholeStudentFlowWorksOnH2WithTheRealDaos() throws SQLException, QuizException {
        try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
            st.execute("INSERT INTO students VALUES ('S101', 'Ali')");
            st.execute("INSERT INTO quizzes (title, topic, opens_at, closes_at, duration_minutes) VALUES "
                    + "('Java Basics', 'Java', NOW() - INTERVAL '1' HOUR, NOW() + INTERVAL '1' DAY, 30)");
            st.execute("INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, correct_option)"
                    + " VALUES (1, 'What does JVM stand for?', 'Java Virtual Machine', 'b', 'c', 'd', 'A')");
        }
        QuizService service = new QuizService();   // real DAOs -> DBConnection -> H2
        Student ali = service.login("S101");
        assertEquals("Ali", ali.getName());
        assertEquals(1, service.listQuizzes().size());

        QuizSession session = service.startQuiz(ali, 1);
        ShuffledQuestion q = session.getQuestions().get(0);
        QuizResult result = service.submit(session, Map.of(q.getQuestionId(), q.screenLetter('A')));
        assertEquals(1, result.getScore());

        // UNIQUE (quiz_id, student_id): starting again gives the friendly "already" message
        QuizException again = assertThrows(QuizException.class, () -> service.startQuiz(ali, 1));
        assertTrue(again.getMessage().contains("already"), again.getMessage());
    }

    private static int count(Connection conn, String sql) throws SQLException {
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
