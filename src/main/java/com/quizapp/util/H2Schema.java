package com.quizapp.util;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

// The same tables as sql/schema.sql, for the built-in H2 database.
// "IF NOT EXISTS" makes it safe to run on every start: the first run creates the tables,
// later runs change nothing and never delete data (unlike schema.sql, which DROPs the tables first).
public final class H2Schema {

    private static final String[] TABLES = {
        """
        CREATE TABLE IF NOT EXISTS quizzes (
            quiz_id          INT AUTO_INCREMENT PRIMARY KEY,
            title            VARCHAR(100) NOT NULL,
            topic            VARCHAR(50),
            opens_at         DATETIME NOT NULL,
            closes_at        DATETIME NOT NULL,
            duration_minutes INT NOT NULL DEFAULT 30,
            created_at       DATETIME DEFAULT CURRENT_TIMESTAMP
        )""",
        """
        CREATE TABLE IF NOT EXISTS questions (
            question_id    INT AUTO_INCREMENT PRIMARY KEY,
            quiz_id        INT NOT NULL,
            question_text  VARCHAR(500) NOT NULL,
            option_a       VARCHAR(200) NOT NULL,
            option_b       VARCHAR(200) NOT NULL,
            option_c       VARCHAR(200) NOT NULL,
            option_d       VARCHAR(200) NOT NULL,
            correct_option CHAR(1) NOT NULL CHECK (correct_option IN ('A','B','C','D')),
            FOREIGN KEY (quiz_id) REFERENCES quizzes(quiz_id) ON DELETE CASCADE
        )""",
        """
        CREATE TABLE IF NOT EXISTS students (
            student_id VARCHAR(20) PRIMARY KEY,
            name       VARCHAR(100) NOT NULL
        )""",
        """
        CREATE TABLE IF NOT EXISTS attempts (
            attempt_id   INT AUTO_INCREMENT PRIMARY KEY,
            quiz_id      INT NOT NULL,
            student_id   VARCHAR(20) NOT NULL,
            score        INT,
            total        INT,
            started_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            submitted_at DATETIME,
            FOREIGN KEY (quiz_id)    REFERENCES quizzes(quiz_id) ON DELETE CASCADE,
            FOREIGN KEY (student_id) REFERENCES students(student_id),
            UNIQUE (quiz_id, student_id)
        )""",
        // S12: "left the test" events (suspected cheating), see sql/schema.sql
        """
        CREATE TABLE IF NOT EXISTS focus_events (
            focus_id     INT AUTO_INCREMENT PRIMARY KEY,
            attempt_id   INT NOT NULL,
            left_at      DATETIME NOT NULL,
            back_at      DATETIME NOT NULL,
            seconds_away INT NOT NULL,
            FOREIGN KEY (attempt_id) REFERENCES attempts(attempt_id) ON DELETE CASCADE
        )""",
        // S12: the answers of submitted attempts (original letters), for question difficulty
        """
        CREATE TABLE IF NOT EXISTS answers (
            attempt_id    INT NOT NULL,
            question_id   INT NOT NULL,
            chosen_option CHAR(1) NOT NULL CHECK (chosen_option IN ('A','B','C','D')),
            is_correct    BOOLEAN NOT NULL,
            PRIMARY KEY (attempt_id, question_id),
            FOREIGN KEY (attempt_id)  REFERENCES attempts(attempt_id)   ON DELETE CASCADE,
            FOREIGN KEY (question_id) REFERENCES questions(question_id) ON DELETE CASCADE
        )"""
    };

    private H2Schema() { }

    // Parents (quizzes, students) are created before the children that point to them.
    public static void create(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            for (String sql : TABLES) {
                st.execute(sql);
            }
        }
    }
}
