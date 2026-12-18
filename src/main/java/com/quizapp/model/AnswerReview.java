package com.quizapp.model;

// One line of the review on the result screen: one question, what the student picked,
// and what the right answer was. Letters are the ON-SCREEN letters the student saw (after shuffling).
public class AnswerReview {
    private final int number;             // 1 = the first question the student saw
    private final String questionText;
    private final Character chosenLetter; // null if not answered
    private final String chosenText;      // null if not answered
    private final Character correctLetter; // null while the correct answers are hidden (quiz still open)
    private final String correctText;      // null while the correct answers are hidden
    private final boolean correct;

    public AnswerReview(int number, String questionText, Character chosenLetter, String chosenText,
                        Character correctLetter, String correctText, boolean correct) {
        this.number = number;
        this.questionText = questionText;
        this.chosenLetter = chosenLetter;
        this.chosenText = chosenText;
        this.correctLetter = correctLetter;
        this.correctText = correctText;
        this.correct = correct;
    }

    public int getNumber() { return number; }
    public String getQuestionText() { return questionText; }
    public Character getChosenLetter() { return chosenLetter; }
    public String getChosenText() { return chosenText; }
    public Character getCorrectLetter() { return correctLetter; }
    public String getCorrectText() { return correctText; }
    public boolean isCorrect() { return correct; }
    public boolean isAnswered() { return chosenLetter != null; }
    public boolean isCorrectAnswerShown() { return correctText != null; }
}
