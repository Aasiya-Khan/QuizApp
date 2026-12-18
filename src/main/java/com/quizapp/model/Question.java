package com.quizapp.model;

public class Question {
    private final int questionId;
    private final int quizId;
    private final String questionText;
    private final String optionA;
    private final String optionB;
    private final String optionC;
    private final String optionD;
    private final char correctOption;

    public Question(int questionId, int quizId, String questionText,
                    String optionA, String optionB, String optionC, String optionD,
                    char correctOption) {
        this.questionId = questionId;
        this.quizId = quizId;
        this.questionText = questionText;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.correctOption = correctOption;
    }

    public int getQuestionId() { return questionId; }
    public int getQuizId() { return quizId; }
    public String getQuestionText() { return questionText; }
    public String getOptionA() { return optionA; }
    public String getOptionB() { return optionB; }
    public String getOptionC() { return optionC; }
    public String getOptionD() { return optionD; }
    public char getCorrectOption() { return correctOption; }

    // The text of option 'A', 'B', 'C' or 'D'.
    public String getOption(char letter) {
        switch (letter) {
            case 'A': return optionA;
            case 'B': return optionB;
            case 'C': return optionC;
            case 'D': return optionD;
            default:  throw new IllegalArgumentException("Not an option letter: " + letter);
        }
    }
}