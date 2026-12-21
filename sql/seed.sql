USE quizapp_v2;

-- Class list: 70 students, IDs 126M1H001 to 126M1H070.
-- Replace 'Student 01' etc. with real names if you like (keep the IDs).
INSERT INTO students (student_id, name) VALUES
    ('126M1H001', 'Student 01'),
    ('126M1H002', 'Student 02'),
    ('126M1H003', 'Student 03'),
    ('126M1H004', 'Student 04'),
    ('126M1H005', 'Student 05'),
    ('126M1H006', 'Student 06'),
    ('126M1H007', 'Student 07'),
    ('126M1H008', 'Student 08'),
    ('126M1H009', 'Student 09'),
    ('126M1H010', 'Student 10'),
    ('126M1H011', 'Student 11'),
    ('126M1H012', 'Student 12'),
    ('126M1H013', 'Student 13'),
    ('126M1H014', 'Student 14'),
    ('126M1H015', 'Student 15'),
    ('126M1H016', 'Student 16'),
    ('126M1H017', 'Student 17'),
    ('126M1H018', 'Student 18'),
    ('126M1H019', 'Student 19'),
    ('126M1H020', 'Student 20'),
    ('126M1H021', 'Student 21'),
    ('126M1H022', 'Student 22'),
    ('126M1H023', 'Student 23'),
    ('126M1H024', 'Student 24'),
    ('126M1H025', 'Student 25'),
    ('126M1H026', 'Student 26'),
    ('126M1H027', 'Student 27'),
    ('126M1H028', 'Student 28'),
    ('126M1H029', 'Student 29'),
    ('126M1H030', 'Student 30'),
    ('126M1H031', 'Student 31'),
    ('126M1H032', 'Student 32'),
    ('126M1H033', 'Student 33'),
    ('126M1H034', 'Student 34'),
    ('126M1H035', 'Student 35'),
    ('126M1H036', 'Student 36'),
    ('126M1H037', 'Student 37'),
    ('126M1H038', 'Student 38'),
    ('126M1H039', 'Student 39'),
    ('126M1H040', 'Student 40'),
    ('126M1H041', 'Student 41'),
    ('126M1H042', 'Student 42'),
    ('126M1H043', 'Student 43'),
    ('126M1H044', 'Student 44'),
    ('126M1H045', 'Student 45'),
    ('126M1H046', 'Student 46'),
    ('126M1H047', 'Student 47'),
    ('126M1H048', 'Student 48'),
    ('126M1H049', 'Student 49'),
    ('126M1H050', 'Student 50'),
    ('126M1H051', 'Student 51'),
    ('126M1H052', 'Student 52'),
    ('126M1H053', 'Student 53'),
    ('126M1H054', 'Student 54'),
    ('126M1H055', 'Student 55'),
    ('126M1H056', 'Student 56'),
    ('126M1H057', 'Student 57'),
    ('126M1H058', 'Student 58'),
    ('126M1H059', 'Student 59'),
    ('126M1H060', 'Student 60'),
    ('126M1H061', 'Student 61'),
    ('126M1H062', 'Student 62'),
    ('126M1H063', 'Student 63'),
    ('126M1H064', 'Student 64'),
    ('126M1H065', 'Student 65'),
    ('126M1H066', 'Student 66'),
    ('126M1H067', 'Student 67'),
    ('126M1H068', 'Student 68'),
    ('126M1H069', 'Student 69'),
    ('126M1H070', 'Student 70');

-- Tests: open now / opens tomorrow / already closed / open for two weeks
INSERT INTO quizzes (title, topic, opens_at, closes_at, duration_minutes) VALUES
    ('Java Basics',   'Java',    NOW() - INTERVAL 1 HOUR, NOW() + INTERVAL 7 DAY,  30),
    ('SQL Basics',    'SQL',     NOW() + INTERVAL 1 DAY,  NOW() + INTERVAL 2 DAY,  30),
    ('Old Test',      'General', NOW() - INTERVAL 3 DAY,  NOW() - INTERVAL 2 DAY,  30),
    ('Java Practice', 'Java',    NOW() - INTERVAL 1 HOUR, NOW() + INTERVAL 14 DAY, 20);

-- Questions for quiz 1 (Java Basics)
INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, correct_option) VALUES
    (1, 'What does the keyword new do?', 'Deletes an object', 'Creates an object', 'Starts a loop', 'Prints text', 'B'),
    (1, 'Which type stores whole numbers?', 'String', 'boolean', 'int', 'double', 'C'),
    (1, 'Which method runs first in a Java app?', 'start()', 'run()', 'init()', 'main()', 'D');

-- Questions for quiz 2 (SQL Basics)
INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, correct_option) VALUES
    (2, 'Which command reads rows?', 'SELECT', 'INSERT', 'DROP', 'CREATE', 'A'),
    (2, 'What does a PRIMARY KEY do?', 'Sorts rows', 'Uniquely identifies a row', 'Deletes rows', 'Joins tables', 'B');

-- Questions for quiz 4 (Java Practice): 10 simple questions
INSERT INTO questions (quiz_id, question_text, option_a, option_b, option_c, option_d, correct_option) VALUES
    (4, 'Which keyword makes a variable a constant (its value cannot change)?', 'final', 'const', 'static', 'fixed', 'A'),
    (4, 'What is the default value of an int field in a class?', 'null', '0', '1', 'It has no value', 'B'),
    (4, 'Which statement prints a line of text to the console?', 'print("Hi")', 'echo("Hi")', 'System.out.println("Hi")', 'console.log("Hi")', 'C'),
    (4, 'How many bits does an int use in Java?', '8', '16', '64', '32', 'D'),
    (4, 'Which of these is NOT a primitive type?', 'String', 'int', 'boolean', 'char', 'A'),
    (4, 'Which loop always runs its body at least once?', 'for', 'do-while', 'while', 'for-each', 'B'),
    (4, 'What is the index of the first element in a Java array?', '1', '-1', '0', 'It depends on the array', 'C'),
    (4, 'For two objects, what does == compare?', 'Their values', 'Their lengths', 'Their types', 'Whether they are the same object in memory', 'D'),
    (4, 'Which keyword makes one class inherit from another?', 'extends', 'implements', 'inherits', 'super', 'A'),
    (4, 'What value does int x = 7 / 2 store?', '3.5', '3', '4', 'It gives an error', 'B');
