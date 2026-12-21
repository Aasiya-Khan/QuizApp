package com.quizapp.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// Where the app keeps its own files on this computer: ~/QuizApp (e.g. /Users/ayesha/QuizApp or C:\Users\ayesha\QuizApp).
// It holds the built-in H2 database (data/) and the teacher's hashed password (teacher.properties).
// Tests point it at a temporary folder with System.setProperty("quizapp.home", ...), so they never touch the real one.
public final class AppPaths {

    private AppPaths() { }

    public static Path dataFolder() {
        String override = System.getProperty("quizapp.home");
        Path folder = override != null ? Path.of(override) : Path.of(System.getProperty("user.home"), "QuizApp");
        try {
            Files.createDirectories(folder);   // does nothing if it already exists
        } catch (IOException e) {
            throw new RuntimeException("Cannot create the QuizApp data folder: " + folder, e);
        }
        return folder;
    }
}
