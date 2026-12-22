-- !! v1 ONLY (direct MySQL access from the student laptops, database quizapp).
-- !! Do NOT run this for v3 (or v2): since v2 students use the API, so the 'student'@'%' account gets nothing on quizapp_v3.
--
-- LAN setup: run ONCE on the teacher's Mac, as root.
-- Creates the 'student' account that the student laptops use to connect.
--
-- Before running: replace CHANGE_ME with a real password (do NOT commit the real one).
-- Run:  mysql -u root -p < sql/lan_setup.sql

USE quizapp;

-- '%' = may connect from any computer (any IP on the hotspot).
CREATE USER IF NOT EXISTS 'student'@'%' IDENTIFIED BY 'CHANGE_ME';

-- Least privilege: only what the student app needs, nothing more.
GRANT SELECT ON quizapp.students  TO 'student'@'%';   -- login check
GRANT SELECT ON quizapp.quizzes   TO 'student'@'%';   -- quiz list
GRANT SELECT ON quizapp.questions TO 'student'@'%';   -- questions
GRANT SELECT, INSERT ON quizapp.attempts TO 'student'@'%';                 -- start an attempt
GRANT UPDATE (score, total, submitted_at) ON quizapp.attempts TO 'student'@'%';   -- submit

-- Check: should list exactly the grants above.
SHOW GRANTS FOR 'student'@'%';
