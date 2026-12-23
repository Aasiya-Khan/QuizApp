package com.quizapp.dao;

import com.quizapp.util.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Properties;

// Storeroom clerk for the teacher's password hash: the file ~/QuizApp-v3/teacher.properties.
// It is a file, not a table, so it works the same with H2 and MySQL. It only holds the hash (never the password),
// and it lives in the user's home folder, never in the project or the installer.
public class TeacherPasswordDAO {

    private static final String KEY = "teacher.password.hash";

    private final Path file;

    public TeacherPasswordDAO() {
        this(AppPaths.dataFolder().resolve("teacher.properties"));
    }

    public TeacherPasswordDAO(Path file) {
        this.file = file;
    }

    // The stored hash line, or null on the very first run.
    public String load() throws IOException {
        if (!Files.exists(file)) {
            return null;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        }
        return p.getProperty(KEY);
    }

    public void save(String hash) throws IOException {
        Properties p = new Properties();
        p.setProperty(KEY, hash);
        Files.createDirectories(file.getParent());
        try (OutputStream out = Files.newOutputStream(file)) {
            p.store(out, "LANtern teacher password (salted PBKDF2 hash, not the password)");
        }
        try {
            // macOS/Linux: only this user may read it (rw-------). Windows has no such permissions: skipped.
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException e) {
            // Windows: the file is already inside the user's own folder
        }
    }
}
