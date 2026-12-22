package com.quizapp.model;

// S12: one question as the teacher sees it: number = its place in the test (1, 2, ...), percent = % correct
// (null if nobody answered it yet), label = Easy / Medium / Hard (decided in DifficultyRules).
public record QuestionDifficulty(int number, int questionId, String text, int answered, int correct,
                                 Integer percent, String label) { }
