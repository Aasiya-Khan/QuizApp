package com.quizapp.service;

import com.quizapp.dao.TeacherPasswordDAO;

import java.io.IOException;
import java.util.Arrays;

// Service rules for the teacher password (FR-31): the first run sets it, later runs check it.
// The GUI only collects the typed characters; every decision is made here.
public class TeacherAccount {

    public static final int MIN_LENGTH = 8;

    private final TeacherPasswordDAO dao;
    private final PasswordHasher hasher;

    public TeacherAccount() {
        this(new TeacherPasswordDAO(), new PasswordHasher());
    }

    public TeacherAccount(TeacherPasswordDAO dao, PasswordHasher hasher) {
        this.dao = dao;
        this.hasher = hasher;
    }

    // True on the first run: the host screen then asks to choose a password instead of typing it.
    public boolean needsPassword() throws QuizException {
        try {
            return dao.load() == null;
        } catch (IOException e) {
            throw fileError(e);
        }
    }

    // First run: both boxes must match and be long enough; then only the salted hash is saved.
    public void setPassword(char[] password, char[] repeat) throws QuizException {
        if (password == null || password.length < MIN_LENGTH) {
            throw new QuizException("The password needs at least " + MIN_LENGTH + " characters.");
        }
        if (!Arrays.equals(password, repeat)) {
            throw new QuizException("The two passwords are not the same.");
        }
        if (!needsPassword()) {
            throw new QuizException(QuizException.Kind.CONFLICT, "A teacher password is already set.");
        }
        try {
            dao.save(hasher.hash(password));
        } catch (IOException e) {
            throw fileError(e);
        }
    }

    // Later runs: the typed password must match the stored hash.
    public void checkPassword(char[] password) throws QuizException {
        String stored;
        try {
            stored = dao.load();
        } catch (IOException e) {
            throw fileError(e);
        }
        if (password == null || !hasher.matches(password, stored)) {
            throw new QuizException(QuizException.Kind.NOT_LOGGED_IN, "Wrong teacher password.");
        }
    }

    private static QuizException fileError(IOException e) {
        return new QuizException("Cannot read or save the teacher password file: " + e.getMessage());
    }
}
