package com.quizapp.model;

// S12: one answer of a submitted attempt, in the ORIGINAL letter (A-D as stored in questions.correct_option),
// and whether it was right. One row of the answers table.
public record GivenAnswer(int questionId, char chosen, boolean correct) { }
