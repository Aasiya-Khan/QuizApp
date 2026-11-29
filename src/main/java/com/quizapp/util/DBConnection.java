package com.quizapp.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DBConnection {

    // Server IP typed on the login screen; null means "use db.host from db.properties".
    // volatile: it is set and read from different background threads (see QuizFrame.runInBackground).
    private static volatile String hostOverride;

    // Reads db.properties: first from the folder the app is started in (student laptops:
    // the file sits next to quizapp.jar), otherwise from the resources folder (running in IntelliJ).
    private static Properties loadProperties() {
        Properties props = new Properties();
        Path external = Path.of("db.properties");
        try (InputStream in = Files.exists(external)
                ? Files.newInputStream(external)
                : DBConnection.class.getResourceAsStream("/db.properties")) {
            if (in == null) {
                throw new RuntimeException("db.properties not found (next to the app or in src/main/resources)");
            }
            props.load(in);
        } catch (IOException e) {
            throw new RuntimeException("Could not read db.properties", e);
        }
        return props;
    }

    // Called by the login screen with the teacher's IP, e.g. 10.90.1.169.
    public static void setHost(String host) {
        hostOverride = (host == null || host.isBlank()) ? null : host.trim();
    }

    // The host that will be used: the typed IP if there is one, else db.host.
    public static String getHost() {
        return hostOverride != null ? hostOverride : loadProperties().getProperty("db.host");
    }

    // Opens a new connection to MySQL.
    // connectTimeout=5000: give up after 5 seconds if nothing answers at that IP.
    // socketTimeout=15000: give up if the server stops replying in the middle of a query.
    public static Connection getConnection() throws SQLException {
        Properties p = loadProperties();
        String url = "jdbc:mysql://" + getHost() + ":" + p.getProperty("db.port") + "/"
                + p.getProperty("db.name") + "?connectTimeout=5000&socketTimeout=15000";
        return DriverManager.getConnection(url, p.getProperty("db.user"), p.getProperty("db.password"));
    }
}
