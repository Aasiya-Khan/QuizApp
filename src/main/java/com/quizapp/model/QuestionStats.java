package com.quizapp.model;

// S12: what the database counts for one question of a test: how many students answered it and how many got it right.
public record QuestionStats(int questionId, String text, int answered, int correct) { }
