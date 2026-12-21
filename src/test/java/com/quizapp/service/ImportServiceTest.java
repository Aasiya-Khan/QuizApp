package com.quizapp.service;

import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.StudentDAO;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.Student;
import com.quizapp.util.CsvParser;
import com.quizapp.util.DBConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// CSV parsing and validation (no database), then the all-or-nothing saving on a temporary H2 database.
class ImportServiceTest {

    private static final String HEADER = ImportService.QUESTION_HEADER + "\n";

    @TempDir
    Path folder;

    private boolean usingH2;

    // ---- CSV rules ----

    @Test
    void csvParserKnowsQuotesCommasAndLineEndings() {
        List<CsvParser.Row> rows = CsvParser.parse("\uFEFFa,\"b, c\",\"say \"\"hi\"\"\"\r\n\"two\nlines\",x\n\nlast");
        assertEquals(List.of("a", "b, c", "say \"hi\""), rows.get(0).cells());
        assertEquals(List.of("two\nlines", "x"), rows.get(1).cells());
        assertTrue(rows.get(2).isBlank());
        assertEquals(List.of("last"), rows.get(3).cells());
        assertEquals(5, rows.get(3).line(), "line numbers count the line break inside quotes");
        assertThrows(IllegalArgumentException.class, () -> CsvParser.parse("a,\"never closed\nb"));
    }

    @Test
    void theExistingSampleTestFileIsValid() throws QuizException {
        String csv = ImportService.readFile(Path.of("docs/sample_test.csv"));
        List<Question> questions = ImportService.checkQuestions(csv);
        assertTrue(questions.size() >= 4);
        assertEquals("Which method is called first, when a Java program starts?", questions.get(2).getQuestionText());
        assertEquals('C', questions.get(2).getCorrectOption());
    }

    @Test
    void everyBadQuestionRowIsReportedWithItsLineNumber() {
        String csv = HEADER
                + "Q1,a,b,c,d,b\n"             // fine ("b" -> B)
                + "Q2,a,b,c,d,E\n"             // line 3: wrong letter
                + "Q3,a,,c,d,A\n"              // line 4: empty option
                + "Q4,a,b,c\n";                // line 5: too few columns
        QuizException e = assertThrows(QuizException.class, () -> ImportService.checkQuestions(csv));
        assertTrue(e.getMessage().startsWith("Nothing was saved"), e.getMessage());
        assertTrue(e.getMessage().contains("Line 3: correct must be A, B, C or D, found \"E\""), e.getMessage());
        assertTrue(e.getMessage().contains("Line 4: option_b is empty"), e.getMessage());
        assertTrue(e.getMessage().contains("Line 5: needs 6 columns"), e.getMessage());
    }

    @Test
    void wrongHeaderEmptyFileAndTooLongText() {
        assertThrows(QuizException.class, () -> ImportService.checkQuestions("q,a,b,c,d,correct\nQ,a,b,c,d,A"));
        assertThrows(QuizException.class, () -> ImportService.checkQuestions(""));
        assertThrows(QuizException.class, () -> ImportService.checkQuestions(HEADER), "header only, no questions");
        String longText = "x".repeat(501);
        QuizException e = assertThrows(QuizException.class,
                () -> ImportService.checkQuestions(HEADER + longText + ",a,b,c,d,A"));
        assertTrue(e.getMessage().contains("too long (501 characters, at most 500)"), e.getMessage());
    }

    @Test
    void classListRules() throws QuizException {
        List<Student> ok = ImportService.checkClassList("Student_ID , Name\nS101,Ali Khan\n\nS102,\"Sara, B.\"\n");
        assertEquals(2, ok.size());
        assertEquals("Sara, B.", ok.get(1).getName());

        QuizException e = assertThrows(QuizException.class, () -> ImportService.checkClassList(
                "student_id,name\nS101,Ali\ns101,Again\nS 103,Space\n,NoId\nS105\n" + "X".repeat(21) + ",Long"));
        String m = e.getMessage();
        assertTrue(m.contains("Line 3: student_id s101 appears twice"), m);
        assertTrue(m.contains("Line 4: student_id must not contain spaces"), m);
        assertTrue(m.contains("Line 5: student_id is empty"), m);
        assertTrue(m.contains("Line 6: needs 2 columns"), m);
        assertTrue(m.contains("Line 7: student_id is too long"), m);
    }

    @Test
    void testDetailsRules() throws QuizException {
        Quiz quiz = ImportService.checkTestDetails(" OOP Quiz ", "", "2026-12-22 09:00", "2026-12-22 17:00", "30");
        assertEquals("OOP Quiz", quiz.getTitle());
        assertNull(quiz.getTopic());
        assertEquals(LocalDateTime.of(2026, 12, 22, 9, 0), quiz.getOpensAt());

        QuizException e = assertThrows(QuizException.class, () ->
                ImportService.checkTestDetails("", "Java", "22/12/2026", "2026-12-22 08:00", "abc"));
        String m = e.getMessage();
        assertTrue(m.contains("Title is empty"), m);
        assertTrue(m.contains("Opens must look like 2026-12-22 09:00"), m);
        assertTrue(m.contains("Duration must be a whole number"), m);
        assertThrows(QuizException.class, () ->
                ImportService.checkTestDetails("T", "", "2026-12-22 09:00", "2026-12-22 09:00", "30"), "closes = opens");
        assertThrows(QuizException.class, () ->
                ImportService.checkTestDetails("T", "", "2026-12-22 09:00", "2026-12-22 10:00", "0"));
    }

    @Test
    void windowsExcelFilesAreReadToo() throws Exception {
        Path file = folder.resolve("excel.csv");
        Files.write(file, "student_id,name\nS101,Zoë\n".getBytes(Charset.forName("windows-1252")));
        assertEquals("Zoë", ImportService.checkClassList(ImportService.readFile(file)).get(0).getName());
    }

    // ---- saving: one transaction on a real (temporary) H2 database ----

    @Test
    void aValidTestIsSavedWithAllItsQuestions() throws Exception {
        useH2();
        ImportService imports = new ImportService();
        int id = imports.importTest("OOP Quiz", "Java", "2026-12-22 09:00", "2026-12-29 17:00", "20",
                ImportService.readFile(Path.of("docs/oop_quiz.csv")));
        assertEquals(1, count("SELECT COUNT(*) FROM quizzes WHERE quiz_id = " + id));
        assertTrue(count("SELECT COUNT(*) FROM questions WHERE quiz_id = " + id) >= 4);
    }

    @Test
    void ifOneQuestionFailsInTheDatabaseTheQuizIsNotSavedEither() throws Exception {
        useH2();
        Quiz quiz = ImportService.checkTestDetails("T", "", "2026-12-22 09:00", "2026-12-22 10:00", "30");
        List<Question> questions = List.of(
                new Question(0, 0, "Q1", "a", "b", "c", "d", 'A'),
                new Question(0, 0, "Q2", "a", "b", "c", "d", 'E'));   // the CHECK constraint rejects 'E'
        assertThrows(SQLException.class, () -> new QuizDAO().insertWithQuestions(quiz, questions));
        assertEquals(0, count("SELECT COUNT(*) FROM quizzes"), "rollback removed the quiz row");
        assertEquals(0, count("SELECT COUNT(*) FROM questions"), "and the first question");
    }

    @Test
    void classListIsSavedAllOrNothingAndUpdatesNames() throws Exception {
        useH2();
        ImportService imports = new ImportService();
        assertEquals("2 students added, 0 updated.", imports.importClassList("student_id,name\nS101,Ali\nS102,Sara\n"));
        assertEquals("1 students added, 1 updated.", imports.importClassList("student_id,name\nS101,Ali Khan\nS103,Omar\n"));
        assertEquals("Ali Khan", new StudentDAO().findById("S101").getName());

        // the 2nd student is too long for the database (bypassing the Service's checks): the 1st is undone too
        List<Student> bad = List.of(new Student("S104", "Ok"), new Student("S105", "x".repeat(101)));
        assertThrows(SQLException.class, () -> new StudentDAO().saveAll(bad));
        assertEquals(3, new StudentDAO().count());
    }

    private void useH2() {
        Properties settings = new Properties();
        settings.setProperty("db.type", "h2");
        settings.setProperty("db.h2.folder", folder.toString());
        DBConnection.useSettings(settings);
        usingH2 = true;
    }

    @AfterEach
    void closeH2() throws SQLException {
        if (usingH2) {
            try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement()) {
                st.execute("SHUTDOWN");
            }
            DBConnection.useSettings(null);
        }
    }

    private static int count(String sql) throws SQLException {
        try (Connection conn = DBConnection.getConnection(); Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
