package com.quizapp.service;

import com.quizapp.model.QuestionDifficulty;
import com.quizapp.model.QuestionStats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// S12: how hard was each question? Pure Java rules on top of the counts the database made (AnswerDAO).
//   Easy   = 80% or more answered it correctly
//   Medium = 50% to 79%
//   Hard   = less than 50%
// % correct = correct / answered, rounded DOWN like every percentage in QuizApp (79.9% is 79%, so still Medium).
public final class DifficultyRules {

    public static final int EASY_FROM = 80;
    public static final int MEDIUM_FROM = 50;
    public static final String EASY = "Easy";
    public static final String MEDIUM = "Medium";
    public static final String HARD = "Hard";
    public static final String NO_ANSWERS = "No answers yet";

    private DifficultyRules() { }

    public static String label(Integer percent) {
        if (percent == null) {
            return NO_ANSWERS;
        }
        if (percent >= EASY_FROM) {
            return EASY;
        }
        return percent >= MEDIUM_FROM ? MEDIUM : HARD;
    }

    // stats come in test order (question_id). Each question keeps its number (Q1, Q2, ...), then the list is sorted
    // hardest first: lowest % first; the same % -> the test's order; questions nobody answered go last.
    public static List<QuestionDifficulty> rank(List<QuestionStats> stats) {
        List<QuestionDifficulty> list = new ArrayList<>();
        int number = 1;
        for (QuestionStats s : stats) {
            Integer percent = s.answered() == 0 ? null : QuizRules.percent(s.correct(), s.answered());
            list.add(new QuestionDifficulty(number++, s.questionId(), s.text(), s.answered(), s.correct(),
                    percent, label(percent)));
        }
        list.sort(Comparator.comparing(QuestionDifficulty::percent, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
                .thenComparing(QuestionDifficulty::number));
        return list;
    }
}
