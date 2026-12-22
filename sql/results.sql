USE quizapp_v3;

SELECT s.student_id, s.name, q.title, a.score, a.total, a.started_at, a.submitted_at
FROM attempts a
JOIN students s ON s.student_id = a.student_id
JOIN quizzes  q ON q.quiz_id    = a.quiz_id
ORDER BY q.title, a.score DESC;
-- S12 (v3): suspected cheating per attempt (left the test for more than 2 s)
SELECT s.name, q.title, COUNT(f.focus_id) AS flags, COALESCE(SUM(f.seconds_away), 0) AS seconds_away
FROM attempts a
JOIN students s ON s.student_id = a.student_id
JOIN quizzes  q ON q.quiz_id    = a.quiz_id
LEFT JOIN focus_events f ON f.attempt_id = a.attempt_id
GROUP BY a.attempt_id, s.name, q.title
ORDER BY flags DESC;

-- S12 (v3): question difficulty (% correct of the students who answered), hardest first
SELECT q.title, qu.question_text, COUNT(an.question_id) AS answered,
       SUM(CASE WHEN an.is_correct THEN 1 ELSE 0 END) AS correct,
       FLOOR(100 * SUM(CASE WHEN an.is_correct THEN 1 ELSE 0 END) / COUNT(an.question_id)) AS percent_correct
FROM questions qu
JOIN quizzes q ON q.quiz_id = qu.quiz_id
JOIN answers an ON an.question_id = qu.question_id
GROUP BY q.title, qu.question_id, qu.question_text
ORDER BY q.title, percent_correct;
