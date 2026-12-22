package com.quizapp.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

// Opens database connections for the DAOs. Two kinds of database (S7):
//   db.type = h2    (default) the built-in H2 database, a file in ~/QuizApp-v3/data. Nothing to install.
//   db.type = mysql the MySQL server described by db.host / db.port / db.name / db.user / db.password.
// The settings come from db.properties. The installed app has no db.properties, so it uses H2.
public class DBConnection {

    // Server IP typed on the old v1 login screen; null means "use db.host from db.properties".
    // volatile: it is set and read from different background threads (see QuizFrame.runInBackground).
    private static volatile String hostOverride;

    // Settings set by code instead of db.properties (tests use this to point at a temporary H2 database).
    private static volatile Properties settingsOverride;

    // H2 URLs whose tables have already been checked in this run, so CREATE TABLE IF NOT EXISTS runs once, not per query.
    private static volatile String schemaReadyFor;

    // Reads db.properties: first from the folder the app is started in (the file sits next to quizapp.jar),
    // otherwise from the resources folder (running in IntelliJ). No file at all is fine: then everything is default (H2).
    private static Properties loadProperties() {
        if (settingsOverride != null) {
            return settingsOverride;
        }
        Properties props = new Properties();
        Path external = Path.of("db.properties");
        try (InputStream in = Files.exists(external)
                ? Files.newInputStream(external)
                : DBConnection.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not read db.properties", e);
        }
        return props;
    }

    // For tests: use these settings instead of db.properties (null = back to db.properties).
    public static void useSettings(Properties settings) {
        settingsOverride = settings;
        schemaReadyFor = null;
    }

    // "h2" or "mysql".
    public static String type() {
        String type = loadProperties().getProperty("db.type", "h2").trim().toLowerCase();
        if (!type.equals("h2") && !type.equals("mysql")) {
            throw new RuntimeException("db.type must be h2 or mysql, not: " + type);
        }
        return type;
    }

    // Called by the login screen with the teacher's IP, e.g. 10.90.1.169.
    public static void setHost(String host) {
        hostOverride = (host == null || host.isBlank()) ? null : host.trim();
    }

    // The host that will be used: the typed IP if there is one, else db.host.
    public static String getHost() {
        return hostOverride != null ? hostOverride : loadProperties().getProperty("db.host");
    }

    // A short description for the host screen, e.g. "built-in H2 (/Users/ayesha/QuizApp/data)". Never the password.
    public static String describe() {
        Properties p = loadProperties();
        return type().equals("h2")
                ? "built-in H2 (" + h2Folder(p) + ")"
                : "MySQL " + p.getProperty("db.name") + " on " + getHost();
    }

    // Opens a new connection to the chosen database.
    public static Connection getConnection() throws SQLException {
        Properties p = loadProperties();
        return type().equals("h2") ? h2Connection(p) : mysqlConnection(p);
    }

    // MySQL: connectTimeout=5000 gives up after 5 s if nothing answers; socketTimeout=15000 if it stops replying.
    private static Connection mysqlConnection(Properties p) throws SQLException {
        String url = "jdbc:mysql://" + getHost() + ":" + p.getProperty("db.port") + "/"
                + p.getProperty("db.name") + "?connectTimeout=5000&socketTimeout=15000";
        return DriverManager.getConnection(url, p.getProperty("db.user"), p.getProperty("db.password"));
    }

    // H2 in file mode: the whole database is one file, <folder>/quizapp.mv.db, created on the first connection.
    //   MODE=MySQL          understand MySQL's SQL (AUTO_INCREMENT, NOW(), DATETIME), so the DAOs stay the same.
    //   DATABASE_TO_LOWER   table and column names in lower case, like MySQL.
    //   DB_CLOSE_DELAY=-1   keep the database open until the app quits, instead of reopening it for every query.
    // The user "sa" with no password is H2's default: the file is only reachable from inside this app on this computer.
    private static Connection h2Connection(Properties p) throws SQLException {
        String url = "jdbc:h2:file:" + h2Folder(p).resolve("quizapp")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Connection conn = DriverManager.getConnection(url, "sa", "");
        if (!url.equals(schemaReadyFor)) {
            try {
                H2Schema.create(conn);   // first run: make the tables
            } catch (SQLException e) {
                conn.close();
                throw e;
            }
            schemaReadyFor = url;
        }
        return conn;
    }

    // db.h2.folder if set (tests), otherwise ~/QuizApp-v3/data.
    private static Path h2Folder(Properties p) {
        String folder = p.getProperty("db.h2.folder");
        return folder != null ? Path.of(folder) : AppPaths.dataFolder().resolve("data");
    }
}
