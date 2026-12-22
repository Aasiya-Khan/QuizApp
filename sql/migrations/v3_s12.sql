-- S12 (v3): adds the new tables to an EXISTING quizapp_v3 database without deleting anything
-- (schema.sql would drop and recreate every table). Safe to run more than once.
-- Run:  mysql -u root -p < sql/migrations/v3_s12.sql
USE quizapp_v3;

CREATE TABLE IF NOT EXISTS focus_events (
    focus_id     INT AUTO_INCREMENT PRIMARY KEY,
    attempt_id   INT NOT NULL,
    left_at      DATETIME NOT NULL,
    back_at      DATETIME NOT NULL,
    seconds_away INT NOT NULL,
    FOREIGN KEY (attempt_id) REFERENCES attempts(attempt_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS answers (
    attempt_id    INT NOT NULL,
    question_id   INT NOT NULL,
    chosen_option CHAR(1) NOT NULL CHECK (chosen_option IN ('A','B','C','D')),
    is_correct    BOOLEAN NOT NULL,
    PRIMARY KEY (attempt_id, question_id),
    FOREIGN KEY (attempt_id)  REFERENCES attempts(attempt_id)   ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES questions(question_id) ON DELETE CASCADE
);
