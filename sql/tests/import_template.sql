-- Import one test from a CSV file (saved from Excel or Google Sheets).
-- CSV header must be:  question,option_a,option_b,option_c,option_d,correct
--
-- 1. Copy this file, e.g. sql/tests/my_test.sql, and change every "CHANGE THIS" value.
-- 2. Run it from the project folder:
--      /usr/local/mysql/bin/mysql --local-infile=1 -u root -p < sql/tests/my_test.sql
-- 3. Read the output at the end: SHOW WARNINGS must print nothing, and the question count
--    must match the number of rows in your CSV. A bad row (e.g. correct = 'E') is SKIPPED with a warning, not loaded.

USE quizapp_v3;

-- Step 1: create the quiz
INSERT INTO quizzes (title, topic, opens_at, closes_at, duration_minutes) VALUES (
    'My Test',               -- CHANGE THIS: title students will see
    'Java',                  -- CHANGE THIS: topic
    '2026-12-01 09:00:00',   -- CHANGE THIS: opens at  (YYYY-MM-DD HH:MM:SS)
    '2026-12-08 17:00:00',   -- CHANGE THIS: closes at (must be after opens at)
    30                       -- CHANGE THIS: duration in minutes
);

-- Step 2: remember the new quiz's id (the AUTO_INCREMENT value MySQL just gave it)
SET @qid = LAST_INSERT_ID();

-- Step 3: load every CSV row as one question of that quiz
LOAD DATA LOCAL INFILE 'docs/your_test.csv'   -- CHANGE THIS: path to your CSV (relative to the project folder)
INTO TABLE questions
CHARACTER SET utf8mb4
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"'
LINES TERMINATED BY '\n'
IGNORE 1 LINES                                 -- skip the header row
(@question, @a, @b, @c, @d, @correct)          -- read each column into a variable first
SET quiz_id        = @qid,
    question_text  = TRIM(@question),
    option_a       = TRIM(@a),
    option_b       = TRIM(@b),
    option_c       = TRIM(@c),
    option_d       = TRIM(@d),
    correct_option = UPPER(TRIM(REPLACE(@correct, '\r', '')));   -- ' b\r' -> 'B'

-- Step 4: check. SHOW WARNINGS must come straight after LOAD DATA:
-- the next statement that reads a table clears the warning list.
SHOW WARNINGS;
SELECT @qid AS quiz_id, COUNT(*) AS questions_loaded FROM questions WHERE quiz_id = @qid;
