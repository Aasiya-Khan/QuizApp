package com.quizapp.model;

// A question as one student sees it: the same question, but its four options in a mixed-up order.
// 'order' is the key to the shuffle: order[0] is the ORIGINAL letter of the option shown first (as A),
// order[1] the one shown second (as B), and so on.
// Example: order = {'C','A','D','B'} -> on screen "A)" shows the original option C.
// The question itself (and its correct letter) is never changed, so scoring stays correct.
public class ShuffledQuestion {
    private final Question question;
    private final char[] order;

    public ShuffledQuestion(Question question, char[] order) {
        this.question = question;
        this.order = order.clone();   // our own copy, so nobody can change it later
    }

    public Question getQuestion() { return question; }
    public int getQuestionId() { return question.getQuestionId(); }
    public String getQuestionText() { return question.getQuestionText(); }

    // Text of the option shown at this place on screen (0 = first = "A").
    public String getOptionText(int position) {
        return question.getOption(order[position]);
    }

    // On-screen letter -> original letter. "The student clicked B on screen: which option was that really?"
    public char originalLetter(char screenLetter) {
        return order[screenLetter - 'A'];
    }

    // Original letter -> on-screen letter. "Where on screen did original option C appear?"
    public char screenLetter(char originalLetter) {
        for (int i = 0; i < order.length; i++) {
            if (order[i] == originalLetter) {
                return (char) ('A' + i);
            }
        }
        throw new IllegalArgumentException("Not an option letter: " + originalLetter);
    }
}
