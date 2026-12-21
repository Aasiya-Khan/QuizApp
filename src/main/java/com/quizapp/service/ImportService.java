package com.quizapp.service;

import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.StudentDAO;
import com.quizapp.model.Question;
import com.quizapp.model.Quiz;
import com.quizapp.model.Student;
import com.quizapp.util.CsvParser;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// FR-32: the teacher imports a class list and tests from CSV files.
// Two steps, always in this order:
//   1. CHECK every row and collect ALL problems with their line numbers (nothing is saved yet);
//   2. only if there are no problems, SAVE everything in one database transaction (all rows or none).
public class ImportService {

    public static final String CLASS_HEADER = "student_id,name";
    public static final String QUESTION_HEADER = "question,option_a,option_b,option_c,option_d,correct";
    public static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    static final int MAX_ERRORS_SHOWN = 10;

    private final StudentDAO studentDAO;
    private final QuizDAO quizDAO;

    public ImportService() {
        this(new StudentDAO(), new QuizDAO());
    }

    public ImportService(StudentDAO studentDAO, QuizDAO quizDAO) {
        this.studentDAO = studentDAO;
        this.quizDAO = quizDAO;
    }

    // For the host screen, e.g. "12 students · 3 tests".
    public String classSummary() throws QuizException {
        try {
            return studentDAO.count() + " students · " + quizDAO.findAll().size() + " tests";
        } catch (SQLException e) {
            throw new QuizException("Cannot read the class list from the database.", e);
        }
    }

    // ---- class list: student_id,name ----

    // Returns e.g. "12 students added, 3 updated." An ID that is already in the database gets the new name.
    public String importClassList(String csv) throws QuizException {
        List<Student> students = checkClassList(csv);
        try {
            int[] addedUpdated = studentDAO.saveAll(students);
            return addedUpdated[0] + " students added, " + addedUpdated[1] + " updated.";
        } catch (SQLException e) {
            throw new QuizException("Nothing was saved: the database refused the class list. (" + e.getMessage() + ")", e);
        }
    }

    public static List<Student> checkClassList(String csv) throws QuizException {
        List<String> errors = new ArrayList<>();
        List<CsvParser.Row> rows = dataRows(csv, CLASS_HEADER, errors);
        List<Student> students = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CsvParser.Row row : rows) {
            String where = "Line " + row.line() + ": ";
            if (row.cells().size() != 2) {
                errors.add(where + "needs 2 columns (student_id,name), found " + row.cells().size() + ".");
                continue;
            }
            String id = row.cells().get(0).trim();
            String name = row.cells().get(1).trim();
            int before = errors.size();
            checkText(errors, where, "student_id", id, 20);
            checkText(errors, where, "name", name, 100);
            if (id.contains(" ")) {
                errors.add(where + "student_id must not contain spaces: \"" + id + "\".");
            }
            if (!id.isEmpty() && !seen.add(id.toUpperCase())) {
                errors.add(where + "student_id " + id + " appears twice in the file.");
            }
            if (errors.size() == before) {
                students.add(new Student(id, name));
            }
        }
        if (errors.isEmpty() && students.isEmpty()) {
            errors.add("The file has no students under the header.");
        }
        throwIfAny(errors);
        return students;
    }

    // S9: one student typed on the dashboard: the same rules as one row of the class list.
    public static Student checkStudent(String studentId, String name) throws QuizException {
        List<String> errors = new ArrayList<>();
        String id = studentId == null ? "" : studentId.trim();
        String n = name == null ? "" : name.trim();
        checkText(errors, "", "Student ID", id, 20);
        checkText(errors, "", "Name", n, 100);
        if (id.contains(" ")) {
            errors.add("Student ID must not contain spaces.");
        }
        throwIfAny(errors);
        return new Student(id, n);
    }

    // ---- a test: details typed on the host screen + questions from CSV ----

    // Returns the new quiz's id. opens and closes are typed as "2026-12-22 09:00".
    public int importTest(String title, String topic, String opens, String closes, String duration, String csv)
            throws QuizException {
        Quiz quiz = checkTestDetails(title, topic, opens, closes, duration);
        List<Question> questions = checkQuestions(csv);
        try {
            return quizDAO.insertWithQuestions(quiz, questions);
        } catch (SQLException e) {
            throw new QuizException("Nothing was saved: the database refused the test. (" + e.getMessage() + ")", e);
        }
    }

    public static Quiz checkTestDetails(String title, String topic, String opens, String closes, String duration)
            throws QuizException {
        List<String> errors = new ArrayList<>();
        String t = title == null ? "" : title.trim();
        String tp = topic == null ? "" : topic.trim();
        checkText(errors, "", "Title", t, 100);
        if (tp.length() > 50) {
            errors.add("Topic is too long (" + tp.length() + " characters, at most 50).");
        }
        LocalDateTime opensAt = time(errors, "Opens", opens);
        LocalDateTime closesAt = time(errors, "Closes", closes);
        if (opensAt != null && closesAt != null && !closesAt.isAfter(opensAt)) {
            errors.add("Closes must be after Opens.");
        }
        int minutes = 0;
        try {
            minutes = Integer.parseInt(duration == null ? "" : duration.trim());
            if (minutes < 1 || minutes > Quiz.NO_TIME_LIMIT) {
                errors.add("Duration must be between 1 and " + Quiz.NO_TIME_LIMIT + " minutes ("
                        + Quiz.NO_TIME_LIMIT + " = no time limit).");
            }
        } catch (NumberFormatException e) {
            errors.add("Duration must be a whole number of minutes, e.g. 30.");
        }
        throwIfAny(errors);
        return new Quiz(0, t, tp.isEmpty() ? null : tp, opensAt, closesAt, minutes);
    }

    public static List<Question> checkQuestions(String csv) throws QuizException {
        List<String> errors = new ArrayList<>();
        List<CsvParser.Row> rows = dataRows(csv, QUESTION_HEADER, errors);
        List<Question> questions = new ArrayList<>();
        for (CsvParser.Row row : rows) {
            String where = "Line " + row.line() + ": ";
            List<String> c = row.cells();
            if (c.size() != 6) {
                errors.add(where + "needs 6 columns (" + QUESTION_HEADER + "), found " + c.size()
                        + ". Put text with commas in \"quotes\".");
                continue;
            }
            int before = errors.size();
            checkText(errors, where, "question", c.get(0).trim(), 500);
            String[] names = {"option_a", "option_b", "option_c", "option_d"};
            for (int i = 0; i < 4; i++) {
                checkText(errors, where, names[i], c.get(i + 1).trim(), 200);
            }
            String correct = c.get(5).trim().toUpperCase();
            if (!correct.matches("[ABCD]")) {
                errors.add(where + "correct must be A, B, C or D, found \"" + c.get(5).trim() + "\".");
            }
            if (errors.size() == before) {
                questions.add(new Question(0, 0, c.get(0).trim(), c.get(1).trim(), c.get(2).trim(),
                        c.get(3).trim(), c.get(4).trim(), correct.charAt(0)));
            }
        }
        if (errors.isEmpty() && questions.isEmpty()) {
            errors.add("The file has no questions under the header.");
        }
        throwIfAny(errors);
        return questions;
    }

    // Reads a CSV file. Excel on Windows often saves in "Windows-1252" instead of UTF-8:
    // if the bytes are not valid UTF-8, read them as Windows-1252 so é and ü still come out right.
    public static String readFile(Path file) throws QuizException {
        try {
            byte[] bytes = Files.readAllBytes(file);
            try {
                return StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes)).toString();
            } catch (CharacterCodingException notUtf8) {
                return new String(bytes, Charset.forName("windows-1252"));
            }
        } catch (IOException e) {
            throw new QuizException("Cannot read the file " + file.getFileName() + ": " + e.getMessage());
        }
    }

    // ---- shared checks ----

    // Parses the CSV, checks the header and returns the rows below it (blank rows skipped).
    private static List<CsvParser.Row> dataRows(String csv, String header, List<String> errors) throws QuizException {
        List<CsvParser.Row> rows;
        try {
            rows = CsvParser.parse(csv == null ? "" : csv);
        } catch (IllegalArgumentException e) {
            throw new QuizException(e.getMessage());
        }
        rows.removeIf(CsvParser.Row::isBlank);
        if (rows.isEmpty()) {
            throw new QuizException("The file is empty. The first line must be: " + header);
        }
        String found = String.join(",", rows.get(0).cells().stream().map(s -> s.trim().toLowerCase()).toList());
        if (!found.equals(header)) {
            throw new QuizException("Line " + rows.get(0).line() + ": the first line must be\n  " + header
                    + "\nbut it is\n  " + String.join(",", rows.get(0).cells()));
        }
        return rows.subList(1, rows.size());
    }

    private static void checkText(List<String> errors, String where, String field, String value, int max) {
        if (value.isEmpty()) {
            errors.add(where + field + " is empty.");
        } else if (value.length() > max) {
            errors.add(where + field + " is too long (" + value.length() + " characters, at most " + max + ").");
        }
    }

    private static LocalDateTime time(List<String> errors, String field, String text) {
        try {
            return LocalDateTime.parse(text == null ? "" : text.trim(), WHEN);
        } catch (DateTimeParseException e) {
            errors.add(field + " must look like 2026-12-22 09:00 (year-month-day hour:minute), found \""
                    + (text == null ? "" : text.trim()) + "\".");
            return null;
        }
    }

    // One message with every problem (at most 10 shown), so the teacher can fix the file in one go.
    private static void throwIfAny(List<String> errors) throws QuizException {
        if (errors.isEmpty()) {
            return;
        }
        StringBuilder msg = new StringBuilder("Nothing was saved. Please fix the file:\n");
        errors.stream().limit(MAX_ERRORS_SHOWN).forEach(e -> msg.append("• ").append(e).append('\n'));
        if (errors.size() > MAX_ERRORS_SHOWN) {
            msg.append("… and ").append(errors.size() - MAX_ERRORS_SHOWN).append(" more problems.");
        }
        throw new QuizException(msg.toString().trim());
    }
}
