-- LANtern (QuizApp v3) database schema
CREATE DATABASE IF NOT EXISTS quizapp_v3;
USE quizapp_v3;

-- Remove old tables (children first, parents last)
DROP TABLE IF EXISTS answers;
DROP TABLE IF EXISTS focus_events;
DROP TABLE IF EXISTS attempts;
DROP TABLE IF EXISTS questions;
DROP TABLE IF EXISTS students;
DROP TABLE IF EXISTS quizzes;

-- One row per test
CREATE TABLE quizzes (
    quiz_id          INT AUTO_INCREMENT PRIMARY KEY,
    title            VARCHAR(100) NOT NULL,
    topic            VARCHAR(50),
    opens_at         DATETIME NOT NULL,
    closes_at        DATETIME NOT NULL,
    duration_minutes INT NOT NULL DEFAULT 30,
    created_at       DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- One row per question; each belongs to one quiz
CREATE TABLE questions (
    question_id    INT AUTO_INCREMENT PRIMARY KEY,
    quiz_id        INT NOT NULL,
    question_text  VARCHAR(500) NOT NULL,
    option_a       VARCHAR(200) NOT NULL,
    option_b       VARCHAR(200) NOT NULL,
    option_c       VARCHAR(200) NOT NULL,
    option_d       VARCHAR(200) NOT NULL,
    correct_option CHAR(1) NOT NULL CHECK (correct_option IN ('A','B','C','D')),
    FOREIGN KEY (quiz_id) REFERENCES quizzes(quiz_id) ON DELETE CASCADE
);
-- The class list
CREATE TABLE students (
    student_id VARCHAR(20) PRIMARY KEY,
    name       VARCHAR(100) NOT NULL
);

-- One row per student per test
CREATE TABLE attempts (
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
);

-- S12 (v3): each time a student left the test window or page for more than 2 seconds ("suspected cheating").
-- Times are the SERVER's clock. Deleting an attempt (reset) deletes its events too.
CREATE TABLE focus_events (
    focus_id     INT AUTO_INCREMENT PRIMARY KEY,
    attempt_id   INT NOT NULL,
    left_at      DATETIME NOT NULL,
    back_at      DATETIME NOT NULL,
    seconds_away INT NOT NULL,
    FOREIGN KEY (attempt_id) REFERENCES attempts(attempt_id) ON DELETE CASCADE
);

-- S12 (v3): each answer of a SUBMITTED attempt, in the ORIGINAL letters (not the shuffled screen letters),
-- saved together with the score. Unanswered questions have no row. Used for "question difficulty".
CREATE TABLE answers (
    attempt_id    INT NOT NULL,
    question_id   INT NOT NULL,
    chosen_option CHAR(1) NOT NULL CHECK (chosen_option IN ('A','B','C','D')),
    is_correct    BOOLEAN NOT NULL,
    PRIMARY KEY (attempt_id, question_id),
    FOREIGN KEY (attempt_id)  REFERENCES attempts(attempt_id)   ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES questions(question_id) ON DELETE CASCADE
);
