package com.quizapp.model;

// S9: one row of the teacher's test list: the quiz plus how many questions it has and how many students
// have started and submitted it.
public record QuizSummary(Quiz quiz, int questions, int started, int submitted) { }
