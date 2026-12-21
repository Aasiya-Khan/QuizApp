-- LAN setup: run ONCE on the teacher's Mac, as root.
-- Creates the 'student' account that the student laptops use to connect.
--
-- Before running: replace CHANGE_ME with a real password (do NOT commit the real one).
-- Run:  mysql -u root -p < sql/lan_setup.sql

USE quizapp_v2;

-- '%' = may connect from any computer (any IP on the hotspot).
CREATE USER IF NOT EXISTS 'student'@'%' IDENTIFIED BY 'CHANGE_ME';

-- Least privilege: only what the student app needs, nothing more.
GRANT SELECT ON quizapp_v2.students  TO 'student'@'%';   -- login check
GRANT SELECT ON quizapp_v2.quizzes   TO 'student'@'%';   -- quiz list
GRANT SELECT ON quizapp_v2.questions TO 'student'@'%';   -- questions
GRANT SELECT, INSERT ON quizapp_v2.attempts TO 'student'@'%';                 -- start an attempt
GRANT UPDATE (score, total, submitted_at) ON quizapp_v2.attempts TO 'student'@'%';   -- submit

-- Check: should list exactly the grants above.
SHOW GRANTS FOR 'student'@'%';
