package com.quizapp.service;

import com.quizapp.dao.TeacherPasswordDAO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// S9: teacher login for the dashboard: right/wrong password, lockout per device, logout, expiry.
class TeacherSessionsTest {

    @TempDir
    Path folder;

    private long now = 1_000_000;
    private TeacherAccount account;
    private TeacherSessions sessions;

    @BeforeEach
    void setUp() throws QuizException {
        account = new TeacherAccount(new TeacherPasswordDAO(folder.resolve("teacher.properties")), new PasswordHasher(1_000));
        sessions = new TeacherSessions(account, () -> now);
    }

    private void setPassword() throws QuizException {
        account.setPassword("secret123".toCharArray(), "secret123".toCharArray());
    }

    @Test
    void noPasswordYetMeansSetItInTheAppFirst() {
        assertEquals(QuizException.Kind.CONFLICT,
                assertThrows(QuizException.class, () -> sessions.login("x".toCharArray(), "10.0.0.2")).getKind());
    }

    @Test
    void rightPasswordGivesAWorkingTokenWrongOneDoesNot() throws QuizException {
        setPassword();
        String token = sessions.login("secret123".toCharArray(), "10.0.0.2");
        assertDoesNotThrow(() -> sessions.check(token));
        assertNotEquals(token, sessions.login("secret123".toCharArray(), "10.0.0.2"));
        assertEquals(QuizException.Kind.NOT_LOGGED_IN,
                assertThrows(QuizException.class, () -> sessions.login("wrong".toCharArray(), "10.0.0.2")).getKind());
        assertThrows(QuizException.class, () -> sessions.check("made-up"));
        assertThrows(QuizException.class, () -> sessions.check(null));
    }

    @Test
    void fiveWrongPasswordsLockThatDeviceForFiveMinutesOnly() throws QuizException {
        setPassword();
        for (int i = 0; i < TeacherSessions.MAX_FAILURES; i++) {
            assertThrows(QuizException.class, () -> sessions.login("guess".toCharArray(), "10.0.0.66"));
        }
        // even the right password is refused from that device now
        assertEquals(QuizException.Kind.TOO_MANY,
                assertThrows(QuizException.class, () -> sessions.login("secret123".toCharArray(), "10.0.0.66")).getKind());
        // the teacher's own computer is not locked out
        assertDoesNotThrow(() -> sessions.login("secret123".toCharArray(), "127.0.0.1"));
        now += TeacherSessions.FAILURE_WINDOW_MS + 1;
        assertDoesNotThrow(() -> sessions.login("secret123".toCharArray(), "10.0.0.66"));
    }

    @Test
    void logoutAndExpiryEndTheSession() throws QuizException {
        setPassword();
        String a = sessions.login("secret123".toCharArray(), "10.0.0.2");
        String b = sessions.login("secret123".toCharArray(), "10.0.0.2");
        sessions.logout(a);
        assertThrows(QuizException.class, () -> sessions.check(a));
        assertDoesNotThrow(() -> sessions.check(b));
        now += TeacherSessions.SESSION_MS + 1;
        assertThrows(QuizException.class, () -> sessions.check(b));
    }
}
