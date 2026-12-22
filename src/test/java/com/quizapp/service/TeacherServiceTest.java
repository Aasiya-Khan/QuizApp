package com.quizapp.service;

import com.quizapp.dao.FocusEventDAO;
import com.quizapp.model.FocusEvent;
import com.quizapp.model.FocusSummary;
import com.quizapp.model.LiveRow;
import com.quizapp.model.QuestionDifficulty;
import com.quizapp.model.QuizSession;
import com.quizapp.model.QuizSummary;
import com.quizapp.model.ResultRow;
import com.quizapp.model.Student;
import com.quizapp.util.DBConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S9: the dashboard's rules on a real (temporary) H2 database with the real DAOs.
class TeacherServiceTest {

    private static final String QUESTIONS = ImportService.QUESTION_HEADER + "\nQ1,a,b,c,d,A\nQ2,a,b,c,d,B\n";

    @TempDir
    Path folder;

    private final TeacherService teacher = new TeacherService();
    private int quizId;

    @BeforeEach
    void setUp() throws QuizException {
        Properties p = new Properties();
        p.setProperty("db.type", "h2");
        p.setProperty("db.h2.folder", folder.toString());
        DBConnection.useSettings(p);
        teacher.importClassList("student_id,name\nS101,Ali\nS102,Sara\n");
        LocalDateTime now = LocalDateTime.now();
        quizId = teacher.createTest("Java Basics", "Java", now.minusHours(1).format(ImportService.WHEN),
                now.plusHours(1).format(ImportService.WHEN), "30", QUESTIONS);
    }

    @AfterEach
    void tearDown() throws SQLException {
        try (Connection c = DBConnection.getConnection(); Statement st = c.createStatement()) {
            st.execute("SHUTDOWN");
        }
        DBConnection.useSettings(null);
    }

    // Ali starts and submits through the normal student service (2 questions; he answers both correctly).
    private void aliWritesTheTest() throws QuizException {
        QuizService service = new QuizService();
        Student ali = service.login("S101");
        QuizSession s = service.startQuiz(ali, quizId);
        Map<Integer, Character> answers = new java.util.HashMap<>();
        s.getQuestions().forEach(q -> answers.put(q.getQuestionId(),
                q.screenLetter(q.getQuestionText().equals("Q1") ? 'A' : 'B')));
        service.submit(s, answers);
    }

    @Test
    void theTestListShowsCounts() throws QuizException {
        aliWritesTheTest();
        QuizSummary s = teacher.tests().get(0);
        assertEquals("Java Basics", s.quiz().getTitle());
        assertEquals(2, s.questions());
        assertEquals(1, s.started());
        assertEquals(1, s.submitted());
    }

    @Test
    void resultsAndCsvExport() throws QuizException {
        aliWritesTheTest();
        new QuizService().startQuiz(new Student("S102", "Sara"), quizId);   // Sara started, not submitted
        List<ResultRow> rows = teacher.results(quizId);
        assertEquals(2, rows.size());
        assertEquals("Ali", rows.get(0).name());
        assertEquals(2, rows.get(0).score());
        assertNull(rows.get(1).score());

        String csv = teacher.resultsCsv(quizId);
        String[] lines = csv.split("\r\n");
        assertEquals("student_id,name,score,total,percent,started_at,submitted_at,"
                + "suspected_cheating_flags,seconds_away,times_away", lines[0]);
        assertTrue(lines[1].startsWith("S101,Ali,2,2,100,"), lines[1]);
        assertTrue(lines[2].startsWith("S102,Sara,,,,"), lines[2]);
        assertThrows(QuizException.class, () -> teacher.results(999));
    }

    // S12: flags stored in H2 with the real FocusEventDAO, then shown in results, CSV and the Live snapshot.
    @Test
    void suspectedCheatingFlagsInResultsCsvAndLive() throws Exception {
        aliWritesTheTest();
        int ali = teacher.results(quizId).get(0).attemptId();
        LocalDateTime t = LocalDateTime.of(2026, 12, 22, 10, 12, 5);
        FocusEventDAO dao = new FocusEventDAO();
        dao.insert(new FocusEvent(ali, t, t.plusSeconds(35), 35));
        dao.insert(new FocusEvent(ali, t.plusMinutes(8), t.plusMinutes(8).plusSeconds(9), 9));
        assertEquals(new FocusSummary(2, 44), dao.summary(ali));

        List<FocusEvent> own = teacher.focusEvents(quizId).get(ali);
        assertEquals(2, own.size());
        assertEquals(35, own.get(0).secondsAway());   // oldest first

        String line = teacher.resultsCsv(quizId).split("\r\n")[1];
        assertTrue(line.endsWith(",2,44,10:12:05-10:12:40 (35 s); 10:20:05-10:20:14 (9 s)"), line);

        LiveRow row = teacher.live(quizId, new LiveMonitor()).rows().stream()
                .filter(r -> r.studentId().equals("S101")).findFirst().orElseThrow();
        assertEquals(2, row.flags());
        assertEquals(44, row.awaySeconds());

        teacher.resetAttempt(ali);   // ON DELETE CASCADE: the attempt's flags go with it
        assertEquals(FocusSummary.NONE, dao.summary(ali));
    }

    // S12: question difficulty counted by the real SQL (GROUP BY) on H2. Q1 = A, Q2 = B, Q3 = C. Five students:
    //   Q1: 5 of 5 right (100% Easy) · Q2: 3 of 5 (60% Medium) · Q3: 1 of 4, one skipped it (25% Hard)
    @Test
    void questionDifficultyFromStoredAnswers() throws QuizException {
        teacher.replaceQuestions(quizId, QUESTIONS + "Q3,a,b,c,d,C\n");
        teacher.importClassList("student_id,name\nS103,Omar\nS104,Lina\nS105,Zara\n");
        String[][] answers = {   // Q1, Q2, Q3 (original letters; null = not answered)
            {"A", "B", "C"}, {"A", "B", "A"}, {"A", "B", "B"}, {"A", "D", "D"}, {"A", "C", null}};
        String[] ids = {"S101", "S102", "S103", "S104", "S105"};
        QuizService service = new QuizService();
        for (int i = 0; i < ids.length; i++) {
            QuizSession session = service.startQuiz(service.login(ids[i]), quizId);
            Map<Integer, Character> onScreen = new java.util.HashMap<>();
            for (var q : session.getQuestions()) {
                String letter = answers[i][Integer.parseInt(q.getQuestionText().substring(1)) - 1];
                if (letter != null) {
                    onScreen.put(q.getQuestionId(), q.screenLetter(letter.charAt(0)));
                }
            }
            service.submit(session, onScreen);
        }

        List<QuestionDifficulty> rows = teacher.difficulty(quizId);
        assertEquals(List.of("Q3", "Q2", "Q1"), rows.stream().map(QuestionDifficulty::text).toList());
        assertEquals(List.of(4, 5, 5), rows.stream().map(QuestionDifficulty::answered).toList());
        assertEquals(List.of(1, 3, 5), rows.stream().map(QuestionDifficulty::correct).toList());
        assertEquals(List.of(25, 60, 100), rows.stream().map(QuestionDifficulty::percent).toList());
        assertEquals(List.of("Hard", "Medium", "Easy"), rows.stream().map(QuestionDifficulty::label).toList());

        String[] csv = teacher.difficultyCsv(quizId).split("\r\n");
        assertEquals("question_number,question,answered,correct,percent_correct,difficulty", csv[0]);
        assertEquals("3,Q3,4,1,25,Hard", csv[1]);
        assertThrows(QuizException.class, () -> teacher.difficulty(999));
    }

    @Test
    void csvCellsAreQuotedAndFormulasDefused() {
        assertEquals("Ali", TeacherService.cell("Ali"));
        assertEquals("\"Khan, Ali\"", TeacherService.cell("Khan, Ali"));
        assertEquals("\"Ali \"\"the best\"\"\"", TeacherService.cell("Ali \"the best\""));
        assertEquals("'=HYPERLINK(1)", TeacherService.cell("=HYPERLINK(1)"));
        assertEquals("'+1", TeacherService.cell("+1"));
    }

    @Test
    void editingTheWindowIsCheckedAndSaved() throws QuizException {
        teacher.updateTest(quizId, "Java Basics (retake)", "", "2026-12-22 09:00", "2026-12-22 10:00", "45");
        QuizSummary s = teacher.tests().get(0);
        assertEquals("Java Basics (retake)", s.quiz().getTitle());
        assertEquals(45, s.quiz().getDurationMinutes());
        assertThrows(QuizException.class, () ->
                teacher.updateTest(quizId, "T", "", "2026-12-22 10:00", "2026-12-22 09:00", "45"), "closes before opens");
        assertEquals(QuizException.Kind.NOT_FOUND, assertThrows(QuizException.class, () ->
                teacher.updateTest(999, "T", "", "2026-12-22 09:00", "2026-12-22 10:00", "45")).getKind());
    }

    @Test
    void questionsCanBeReplacedOnlyBeforeAnyoneStarted() throws QuizException {
        assertEquals(3, teacher.replaceQuestions(quizId, QUESTIONS + "Q3,a,b,c,d,C\n"));
        assertEquals(3, teacher.tests().get(0).questions());
        new QuizService().startQuiz(new Student("S102", "Sara"), quizId);
        QuizException e = assertThrows(QuizException.class, () -> teacher.replaceQuestions(quizId, QUESTIONS));
        assertEquals(QuizException.Kind.CONFLICT, e.getKind());
        assertEquals(3, teacher.tests().get(0).questions(), "nothing changed");
    }

    @Test
    void resetLetsAStudentTakeTheTestAgain() throws QuizException {
        aliWritesTheTest();
        Student ali = new Student("S101", "Ali");
        assertThrows(QuizException.class, () -> new QuizService().startQuiz(ali, quizId), "already submitted");
        teacher.resetAttempt(teacher.results(quizId).get(0).attemptId());
        new QuizService().startQuiz(ali, quizId);   // allowed again
        assertThrows(QuizException.class, () -> teacher.resetAttempt(999));
    }

    @Test
    void deletingATestRemovesItsQuestionsAndResults() throws QuizException {
        aliWritesTheTest();
        teacher.deleteTest(quizId);
        assertTrue(teacher.tests().isEmpty());
        assertEquals(QuizException.Kind.NOT_FOUND, assertThrows(QuizException.class, () -> teacher.deleteTest(quizId)).getKind());
    }

    @Test
    void classListAddRemove() throws QuizException {
        teacher.addStudent(" S103 ", "Omar");
        assertEquals(3, teacher.students().size());
        assertEquals(QuizException.Kind.CONFLICT,
                assertThrows(QuizException.class, () -> teacher.addStudent("S103", "Again")).getKind());
        assertThrows(QuizException.class, () -> teacher.addStudent("S 104", "Space"));

        aliWritesTheTest();
        teacher.removeStudent("S101");          // removes Ali and his result
        assertEquals(2, teacher.students().size());
        assertTrue(teacher.results(quizId).isEmpty());
        assertThrows(QuizException.class, () -> teacher.removeStudent("S101"));
    }
}
