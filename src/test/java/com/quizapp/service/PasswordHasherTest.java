package com.quizapp.service;

import com.quizapp.dao.TeacherPasswordDAO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Password hashing (PBKDF2 + salt) and the teacher password rules. Few iterations so the tests are fast.
class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher(1_000);

    @TempDir
    Path folder;

    @Test
    void theRightPasswordMatchesAndAWrongOneDoesNot() {
        String stored = hasher.hash("secret123".toCharArray());
        assertTrue(hasher.matches("secret123".toCharArray(), stored));
        assertFalse(hasher.matches("secret124".toCharArray(), stored));
        assertFalse(hasher.matches("".toCharArray(), stored));
    }

    @Test
    void theStoredLineHasTheFormatAndNotThePassword() {
        String stored = hasher.hash("secret123".toCharArray());
        String[] parts = stored.split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2-sha256", parts[0]);
        assertEquals("1000", parts[1]);
        assertFalse(stored.contains("secret123"));
    }

    @Test
    void theSamePasswordGivesADifferentHashEachTimeBecauseOfTheSalt() {
        String first = hasher.hash("secret123".toCharArray());
        String second = hasher.hash("secret123".toCharArray());
        assertNotEquals(first, second);
        assertTrue(hasher.matches("secret123".toCharArray(), first));
        assertTrue(hasher.matches("secret123".toCharArray(), second));
    }

    @Test
    void theIterationsAreReadFromTheStoredLine() {
        String stored = new PasswordHasher(2_000).hash("secret123".toCharArray());
        assertTrue(hasher.matches("secret123".toCharArray(), stored), "a hasher set to 1000 still checks a 2000 line");
    }

    @Test
    void aDamagedLineIsJustAWrongPassword() {
        String stored = hasher.hash("secret123".toCharArray());
        String changedHash = stored.substring(0, stored.length() - 4) + "AAA=";
        assertFalse(hasher.matches("secret123".toCharArray(), changedHash));
        assertFalse(hasher.matches("secret123".toCharArray(), null));
        assertFalse(hasher.matches("secret123".toCharArray(), "plain-text"));
        assertFalse(hasher.matches("secret123".toCharArray(), "pbkdf2-sha256$abc$!!$!!"));
    }

    @Test
    void firstRunSetsThePasswordAndLaterRunsCheckIt() throws Exception {
        Path file = folder.resolve("teacher.properties");
        TeacherAccount account = new TeacherAccount(new TeacherPasswordDAO(file), hasher);
        assertTrue(account.needsPassword());

        account.setPassword("secret123".toCharArray(), "secret123".toCharArray());

        assertFalse(account.needsPassword());
        assertDoesNotThrow(() -> account.checkPassword("secret123".toCharArray()));
        QuizException wrong = assertThrows(QuizException.class, () -> account.checkPassword("nope12345".toCharArray()));
        assertEquals(QuizException.Kind.NOT_LOGGED_IN, wrong.getKind());
        assertFalse(Files.readString(file).contains("secret123"), "the file holds only the hash");
    }

    @Test
    void setPasswordRules() throws Exception {
        TeacherAccount account = new TeacherAccount(new TeacherPasswordDAO(folder.resolve("t.properties")), hasher);
        assertThrows(QuizException.class, () -> account.setPassword("short".toCharArray(), "short".toCharArray()));
        assertThrows(QuizException.class, () -> account.setPassword("secret123".toCharArray(), "secret124".toCharArray()));
        assertTrue(account.needsPassword(), "nothing was saved");

        account.setPassword("secret123".toCharArray(), "secret123".toCharArray());
        // a second "first run" can't overwrite the password
        assertThrows(QuizException.class, () -> account.setPassword("another123".toCharArray(), "another123".toCharArray()));
    }
}
