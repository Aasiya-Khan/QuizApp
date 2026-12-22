package com.quizapp.service;

import com.quizapp.model.GivenAnswer;
import com.quizapp.model.QuestionDifficulty;
import com.quizapp.model.QuestionStats;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S12: question difficulty rules (no database). The SQL counting is tested on H2 in TeacherServiceTest.
class DifficultyTest {

    @Test
    void labelsAtTheBorders() {
        assertEquals("Easy", DifficultyRules.label(100));
        assertEquals("Easy", DifficultyRules.label(80));
        assertEquals("Medium", DifficultyRules.label(79));
        assertEquals("Medium", DifficultyRules.label(50));
        assertEquals("Hard", DifficultyRules.label(49));
        assertEquals("Hard", DifficultyRules.label(0));
        assertEquals("No answers yet", DifficultyRules.label(null));
    }

    @Test
    void percentAndHardestFirstForAKnownDataSet() {
        List<QuestionDifficulty> ranked = DifficultyRules.rank(List.of(
                new QuestionStats(11, "Q1", 5, 5),    // 100% Easy
                new QuestionStats(12, "Q2", 5, 3),    //  60% Medium
                new QuestionStats(13, "Q3", 4, 1),    //  25% Hard
                new QuestionStats(14, "Q4", 0, 0),    //  nobody answered
                new QuestionStats(15, "Q5", 6, 4)));  //  66.6% -> 66 Medium (rounded down)
        assertEquals(List.of("Q3", "Q2", "Q5", "Q1", "Q4"), ranked.stream().map(QuestionDifficulty::text).toList());
        QuestionDifficulty hard = ranked.get(0);
        assertEquals(3, hard.number());              // keeps its place in the test
        assertEquals(25, hard.percent());
        assertEquals("Hard", hard.label());
        assertEquals(66, ranked.get(2).percent());
        assertEquals("Medium", ranked.get(2).label());
        assertEquals("Easy", ranked.get(3).label());
        assertNull(ranked.get(4).percent());
    }

    @Test
    void submitStoresEachAnswerInOriginalLettersWithRightOrWrong() throws QuizException {
        FakeSchool school = new FakeSchool();
        FakeSchool.FakeAttempts attempts = school.new FakeAttempts();
        QuizService service = new QuizService(new FakeSchool.FakeStudents(), new FakeSchool.FakeQuizzes(),
                new FakeSchool.FakeQuestions(), attempts, school.new FakeTime());
        QuizSession session = service.startQuiz(new Student("S101", "Ali"), 1);
        Map<Integer, Character> onScreen = new HashMap<>();
        for (ShuffledQuestion q : session.getQuestions()) {
            if (q.getQuestionId() == 11) onScreen.put(11, q.screenLetter('B'));   // right (correct B)
            if (q.getQuestionId() == 12) onScreen.put(12, q.screenLetter('A'));   // wrong (correct C)
        }                                                                         // question 13: not answered
        service.submit(session, onScreen);

        Map<Integer, GivenAnswer> stored = new HashMap<>();
        attempts.answers.get(session.getAttemptId()).forEach(a -> stored.put(a.questionId(), a));
        assertEquals(2, stored.size());
        assertEquals('B', stored.get(11).chosen());
        assertTrue(stored.get(11).correct());
        assertEquals('A', stored.get(12).chosen());
        assertFalse(stored.get(12).correct());
    }
}
