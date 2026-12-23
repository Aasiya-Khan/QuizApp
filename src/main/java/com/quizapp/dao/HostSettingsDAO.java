package com.quizapp.dao;

import com.quizapp.util.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

// S8: the host's own settings, ~/QuizApp-v3/host.properties. For now only the class name that is announced on the network.
public class HostSettingsDAO {

    private static final String CLASS_NAME = "class.name";

    private final Path file;

    public HostSettingsDAO() {
        this(AppPaths.dataFolder().resolve("host.properties"));
    }

    public HostSettingsDAO(Path file) {
        this.file = file;
    }

    // The saved class name, or null if none was saved yet.
    public String className() throws IOException {
        if (!Files.exists(file)) {
            return null;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        }
        return p.getProperty(CLASS_NAME);
    }

    public void saveClassName(String name) throws IOException {
        Properties p = new Properties();
        p.setProperty(CLASS_NAME, name);
        Files.createDirectories(file.getParent());
        try (OutputStream out = Files.newOutputStream(file)) {
            p.store(out, "LANtern host settings");
        }
    }
}
