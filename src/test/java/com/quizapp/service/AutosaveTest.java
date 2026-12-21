package com.quizapp.service;

import com.quizapp.model.QuizResult;
import com.quizapp.model.QuizSession;
import com.quizapp.model.ShuffledQuestion;
import com.quizapp.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S10 phone rules: answers are saved on the server after every tap; a reload (Start again) keeps them and the
// deadline; a late Submit (phone locked) marks only what was saved in time. Fake school: start 10:05, deadline 10:35.
class AutosaveTest {

    private FakeSchool school;
    private StudentSessions sessions;
    private Student ali;
    private QuizSession session;

    @BeforeEach
    void startQuiz() throws QuizException {
        school = new FakeSchool();
        sessions = new StudentSessions(school.service());
        ali = sessions.studentFor(sessions.login("S101"));
        session = sessions.start(ali, 1);
    }

    // The on-screen letter of the correct option of question i (questions are shuffled per attempt).
    private Map.Entry<Integer, Character> right(int i) {
        ShuffledQuestion q = session.getQuestions().get(i);
        char original = FakeSchool.QUESTIONS.stream()
                .filter(x -> x.getQuestionId() == q.getQuestionId()).findFirst().orElseThrow().getCorrectOption();
        return Map.entry(q.getQuestionId(), q.screenLetter(original));
    }

    @Test
    void savingTheSameAnswersTwiceIsHarmless() throws QuizException {
        Map<Integer, Character> answers = Map.ofEntries(right(0));
        assertEquals(1, sessions.saveAnswers(ali, session.getAttemptId(), answers));
        assertEquals(1, sessions.saveAnswers(ali, session.getAttemptId(), answers));   // a retry: same state
        assertEquals(answers, sessions.savedAnswers(ali, session.getAttemptId()));
    }

    @Test
    void aReloadKeepsTheSavedAnswersTheOrderAndTheDeadline() throws QuizException {
        sessions.saveAnswers(ali, session.getAttemptId(), Map.ofEntries(right(0), right(1)));
        school.serverNow = school.serverNow.plusMinutes(10);   // the student reloads 10 minutes later

        QuizSession again = sessions.start(ali, 1);

        assertEquals(session.getAttemptId(), again.getAttemptId());
        assertEquals(session.getDeadline(), again.getDeadline(), "no extra time after a reload");
        assertEquals(session.getQuestions().get(0).getQuestionId(), again.getQuestions().get(0).getQuestionId());
        assertEquals(2, sessions.savedAnswers(ali, again.getAttemptId()).size());
    }

    @Test
    void afterTheDeadlineNothingMoreIsSaved() throws QuizException {
        school.serverNow = session.getDeadline().plusSeconds(QuizRules.GRACE_SECONDS + 1);
        QuizException e = assertThrows(QuizException.class,
                () -> sessions.saveAnswers(ali, session.getAttemptId(), Map.ofEntries(right(0))));
        assertEquals(QuizException.Kind.CONFLICT, e.getKind());
        assertTrue(sessions.savedAnswers(ali, session.getAttemptId()).isEmpty());
    }

    @Test
    void aLateSubmitMarksOnlyWhatWasSavedInTime() throws QuizException {
        sessions.saveAnswers(ali, session.getAttemptId(), Map.ofEntries(right(0), right(1)));   // 2 right, in time
        school.serverNow = session.getDeadline().plusMinutes(5);                                 // phone was locked

        // the late request claims all 3 right: only the 2 saved before the deadline count
        QuizResult result = sessions.submit(ali, session.getAttemptId(), Map.ofEntries(right(0), right(1), right(2)));

        assertEquals(2, result.getScore());
        assertEquals(3, result.getTotal());
        assertEquals(QuizException.Kind.CONFLICT, assertThrows(QuizException.class,
                () -> sessions.submit(ali, session.getAttemptId(), Map.of())).getKind(), "still only once");
    }

    @Test
    void aLateSubmitWithNothingSavedIsStillRefusedAsInV1() {
        school.serverNow = session.getDeadline().plusMinutes(5);
        QuizException e = assertThrows(QuizException.class,
                () -> sessions.submit(ali, session.getAttemptId(), Map.ofEntries(right(0))));
        assertTrue(e.getMessage().startsWith("Time was up"), e.getMessage());
    }

    @Test
    void anInTimeSubmitUsesTheSubmittedAnswersNotTheSavedOnes() throws QuizException {
        sessions.saveAnswers(ali, session.getAttemptId(), Map.ofEntries(right(0)));
        QuizResult result = sessions.submit(ali, session.getAttemptId(), Map.ofEntries(right(0), right(1), right(2)));
        assertEquals(3, result.getScore());
    }

    @Test
    void onlyYourOwnAttemptAndNotAfterSubmitting() throws QuizException {
        Student sara = sessions.studentFor(sessions.login("S102"));
        assertEquals(QuizException.Kind.NOT_ALLOWED, assertThrows(QuizException.class,
                () -> sessions.saveAnswers(sara, session.getAttemptId(), Map.of())).getKind());
        sessions.submit(ali, session.getAttemptId(), Map.of());
        assertEquals(QuizException.Kind.CONFLICT, assertThrows(QuizException.class,
                () -> sessions.saveAnswers(ali, session.getAttemptId(), Map.of())).getKind());
    }
}
