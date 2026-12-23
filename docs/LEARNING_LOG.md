# Learning Log

## S1-01 · Create Maven project (25 Nov)
- **Did:** created a Maven project with pom.xml, src folders and Main.java.
- **Why:** Maven gives a standard folder layout and manages libraries via pom.xml.
- **Learned:** package name must match the folder path; target/ holds compiled .class files and is not committed.

## S1-02 · Database schema (26 Nov)
- **Did:** wrote sql/schema.sql with quizzes, questions, students, attempts.
- **Why:** one file rebuilds the same database anywhere.
- **Learned:**
  - Why drop questions before quizzes? questions point to quizzes through the FK. MySQL won't delete a parent while children still point to it, so children go first.
  - What happens if quiz 1 is deleted? Its questions are deleted automatically, because of ON DELETE CASCADE on the foreign key.
  - What does MySQL do with 'E'? It refuses the insert with an error, because of the CHECK (correct_option IN ('A','B','C','D')) rule.

## S1-03 · Seed data (26 Nov)
- **Did:** wrote sql/seed.sql with 3 students, 3 quizzes and their questions.
- **Why:** "seed" = starter data to test with. In the core version this file is the teacher's "create test" screen. Layer: database (teacher admin).
- **Notes:** times use NOW() so they're always relative to today, which gives three test cases:
  - quiz 1 open (all week, so I can test any evening)
  - quiz 2 opens tomorrow
  - quiz 3 already closed
- **Learned:** _(your words)_

## S1-04 · Results query (26 Nov)
- **Did:** wrote sql/results.sql, which JOINs attempts with students and quizzes.
- **Why:** in the core version this file is the teacher's results screen (FR-02). attempts only stores IDs; a JOIN looks up the matching name and title, like matching locker numbers across notebooks.
- **Notes:**
  - `attempts a`: a is an alias, so I can write a.score instead of attempts.score.
  - `JOIN students s ON s.student_id = a.student_id`: for each attempt, find the student with the matching ID and put their columns on the same row. The second JOIN does the same for the quiz title.
  - `ORDER BY q.title, a.score DESC`: group by test, highest score first (DESC = descending).
- **Learned:**
  - In Duplicate entry '1-S101', 1 is quiz_id and S101 is student_id. MySQL shows the pair that already exists: student S101 has already attempted quiz 1.
  - Without the JOIN, the teacher sees only IDs, like S102 | 1 | 3 | 3, instead of "Sara | Java Basics | 3/3". The JOIN looks up the name and title using those IDs.

## S1-05 · Dependencies: MySQL driver + JUnit (26 Nov)
- **Did:** added mysql-connector-j and junit-jupiter to pom.xml.
- **Why:** Java can't talk to MySQL alone; it needs a driver (a translator library), MySQL Connector/J. JUnit is the testing library for Sprint 2's rule tests. Layer: none yet, toolbox setup.
- **Notes:** a dependency is a library the project depends on; I list it in the pom and Maven downloads it.
- **Learned:** _(your words: what a dependency is, and why JUnit has test scope)_

## S1-06 · DBConnection + db.properties (26 Nov)
- **Did:** created db.properties (git-ignored) and util/DBConnection; Main prints "Connected! Quizzes in database: 3".
- **Why:** db.properties is the address card for the storeroom (where it is, which door, and the key). DBConnection is the storeroom key: every DAO (clerk) asks it for a connection before running SQL. Layer: util (shared by all DAOs). Host and port are separate on purpose: in Sprint 3 the student's Server IP box just replaces db.host.
- **Notes:**
  - `Properties` is Java's built-in reader for key=value files.
  - `getResourceAsStream("/db.properties")` opens the file from resources; it returns null if missing, so we throw a clear error instead of a confusing one later.
  - `try ( … )` = try-with-resources: Java closes the file automatically, even if an error happens.
  - `RuntimeException` means "stop the app with this message".
  - The url is e.g. jdbc:mysql://localhost:3306/quizapp; `jdbc:mysql://` means "use the MySQL driver".
  - `DriverManager.getConnection(url, user, password)` asks the driver to open the door and returns a `Connection`, an open line to MySQL.
  - `static` means I can call DBConnection.getConnection() without creating an object.
  - `throws SQLException` means "this can fail (wrong password, MySQL off), and whoever calls me must handle it".
- **Learned:** _(your words: what db.properties is, why it's git-ignored, and what getConnection() returns)_

## Spike · LAN feasibility test (26 Nov)
- **Did:** served a file from my Mac over my phone hotspot (mobile data off); opened it on my phone.
- **Why:** prove devices can talk without internet before building LAN mode.
- **Learned:** LAN ≠ internet; same network required; Mac firewall blocked Python until allowed.

## Concept · How a LAN works without internet
- **LAN (Local Area Network):** devices in one place connected through one router
  (here: my phone's hotspot). **Internet** = connecting that LAN to the outside world.
- **Wi-Fi = radio.** Devices talk by radio to the router, like walkie-talkies; no internet needed for that.
- **IP address:** the router gives each device a number (via DHCP),
  e.g. Mac = 10.100.225.103. Like house numbers on a street.
- **Packets:** data is sent in small "envelopes" labelled *from IP → to IP : port*.
  The router delivers envelopes for devices in the room directly.
  Only envelopes for outside addresses need the internet.
- **Port:** a numbered "door" on a device for one program.
  8000 = Python test server, 3306 = MySQL. The IP picks the house, the port picks the door.
- **Firewall:** a guard on the Mac that can refuse incoming connections.
  It turned away the phone's requests to Python until I turned it off for the test.
- **Real-world examples:** Mini Militia over hotspot, Minecraft "Open to LAN",
  printing to a home Wi-Fi printer when the internet is down, shop billing systems.
- **For QuizApp:** student apps send SQL in packets to my Mac's IP on port 3306;
  MySQL answers back the same way, all inside the hotspot.
- **Viva one-liner:** "The hotspot acts as a router. Devices get local IP addresses and exchange packets directly. The internet is only needed for addresses outside the network, so MySQL on port 3306 is reachable offline."
## S1-07 · Model classes: Quiz, Question, Attempt (29 Nov)
- **Did:** created com.quizapp.model with Quiz and Question (typed by me) and Attempt (written by Claude); each has private final fields, a constructor and getters.
- **Why:** a ResultSet disappears when the connection closes, so the DAO copies each row into an object. Models are the "plates" passed between layers; the GUI never needs SQL or column names.
- **Notes:**
  - One field per column; SQL → Java: INT → int, VARCHAR → String, DATETIME → LocalDateTime, CHAR(1) → char.
  - `final` + no setters: the student app only reads quizzes, so nothing can change them by accident.
  - `this.title = title`: left = the object's field, right = the constructor parameter.
  - Attempt uses `Integer` (not `int`) for score/total because they are NULL in MySQL until the test is submitted; `int` can't hold null.
- **Learned:** _(your words)_

## S1-08 · Student model + DAOs (29 Nov)
- **Did:** added model/Student and dao/StudentDAO, QuizDAO, QuestionDAO, AttemptDAO. Tested them against the real database (lookups, start attempt, duplicate blocked, submit once).
- **Why:** the DAO is the storeroom clerk: the only layer that writes SQL. It gets a connection from DBConnection, runs one query, copies rows into model objects and closes everything. The Service and GUI never see SQL.
- **Notes:**
  - **One method = one question to the database:** `StudentDAO.findById` (login check), `QuizDAO.findAll / findById`, `QuestionDAO.findByQuizId`, `AttemptDAO.findByQuizAndStudent / start / submit`.
  - **PreparedStatement + `?`:** the SQL is sent first, the values are filled in separately with `ps.setInt(1, …)` / `ps.setString(2, …)` (positions start at 1). Values are never glued into the SQL text, so a student typing `' OR '1'='1` as their ID can't change the query (this attack is called **SQL injection**).
  - **try-with-resources** closes Connection, PreparedStatement and ResultSet automatically, even on errors, so connections don't leak.
  - **`return null`** when nothing is found (unknown student, no attempt yet); the Service decides what that means.
  - **`mapRow`** in QuizDAO: one private helper copies a row into a Quiz, so `findAll` and `findById` don't repeat the same code.
  - **`rs.getObject("opens_at", LocalDateTime.class)`** reads DATETIME straight into LocalDateTime; **`rs.getObject("score", Integer.class)`** keeps NULL as null (`getInt` would turn NULL into 0).
  - **`correct_option`** comes back as a String like "B"; `.charAt(0)` turns it into the char 'B'.
  - **`start`** inserts only quiz_id and student_id; MySQL fills started_at (DEFAULT CURRENT_TIMESTAMP) and attempt_id (AUTO_INCREMENT). `RETURN_GENERATED_KEYS` hands back the new attempt_id.
  - **Second `start` for the same pair** → MySQL's UNIQUE (quiz_id, student_id) throws `SQLIntegrityConstraintViolationException: Duplicate entry '3-S103'`. The database itself enforces "one attempt only".
  - **`submit`** uses `WHERE attempt_id = ? AND submitted_at IS NULL`, so a second submit changes 0 rows and returns false: a score can't be overwritten.
  - **No open/closed check here** on purpose: that is a business rule, so it goes in the Service (Sprint 2).
  - Seed times are relative to when seed.sql was run (26 Nov), so quiz 2 has already closed by now. Re-run schema.sql + seed.sql before a demo to get open / opens-tomorrow / closed again.
- **Learned:** _(your words)_

## S2-01 · Exam rules as pure functions + tests (29 Nov)
- **Did:** added model/QuizStatus (NOT_OPEN_YET / OPEN / CLOSED), service/QuizRules and test QuizRulesTest (13 tests, all pass). Added the Surefire plugin to pom.xml so `mvn test` runs JUnit 5.
- **Why:** the rules are the heart of the exam, so they live in one small class with no database and no clock. Same inputs → same answer, which makes them easy to test and easy to explain.
- **Notes:**
  - **status:** open from opens_at (inclusive) to closes_at (exclusive). Exactly 12:00 when it closes at 12:00 → CLOSED.
  - **deadline:** started_at + duration_minutes, but never after closes_at. A student who starts at 11:50 on a quiz that closes at 12:00 gets 10 minutes, not 30.
  - **isLate:** answers count until deadline + 30 s (GRACE_SECONDS), so the GUI's auto-submit has time to reach the server.
  - **score:** one mark per correct letter; unanswered = missing from the map = 0; 'b' counts as 'B'.
  - **enum:** a fixed list of named values. Safer than strings like "open", because a typo won't compile.
  - **final class + private constructor:** QuizRules only has static methods, so nobody needs (or can make) a QuizRules object.
  - **Tests** check the edges (one minute before opening, exactly at opening, exactly at closing), because bugs hide at boundaries.
  - **How to run the tests in IntelliJ:** right-click src/test/java → Run 'All Tests'.
- **Learned:** _(your words)_

## S2-02 · QuizService (the chef) + service tests (29 Nov)
- **Did:** added service/QuizService, service/QuizException, dao/TimeDAO, model/QuizSession, model/QuizResult and test QuizServiceTest (14 tests, all pass). Also ran the real service against MySQL: status of all 3 quizzes, closed quiz refused, start → submit → score 2/3, second attempt refused (practice row deleted afterwards).
- **Why:** the GUI should only say "log in", "start quiz 1", "submit these answers". The Service decides whether that's allowed, using the DAOs for data and QuizRules for the rules.
- **Notes:**
  - **login:** blank → "Please enter your student ID"; unknown → "Student ID not found". Spaces are trimmed.
  - **startQuiz checks, in order:** quiz exists → OPEN → has questions → not already submitted → time not up. Then it returns a QuizSession (attemptId, quiz, questions, deadline) for the GUI.
  - **Resume:** if a started attempt was never submitted (laptop crashed), the student continues the same attempt with the original deadline: no extra time, still one attempt.
  - **submit:** refuses late answers, scores with QuizRules.score, saves with AttemptDAO.submit; a second submit is refused and the first score is kept.
  - **Two safety nets for "one attempt":** the Service checks first, and MySQL's UNIQUE key catches the rare case where two clicks race past the check (SQLIntegrityConstraintViolationException → friendly message).
  - **Official clock = MySQL's NOW()** (TimeDAO). Student laptops may show the wrong time; quiz times were created with MySQL's clock. Like the exam hall wall clock vs. each student's watch.
  - **QuizException:** every problem becomes one exception with a message ready to show; the GUI only catches this one type. SQLState "08…" (connection failed) becomes "Cannot reach the quiz server. Check the server IP…".
  - **Two constructors:** `new QuizService()` uses the real DAOs; tests pass in fake DAOs. This is called **dependency injection**: the chef is handed its clerks instead of hiring them itself.
  - **Fake DAOs in tests** extend the real DAO and override its methods to keep data in memory, so the tests run without MySQL, in under a second, and can set "now" to any time.
- **Learned:** _(your words)_

## S3-01 · Swing GUI: login → quiz list → questions → result (29 Nov)
- **Did:** added gui/QuizFrame, LoginPanel, QuizListPanel, QuestionPanel, ResultPanel; Main now opens the window. DBConnection accepts the Server IP typed at login. Checked all four screens against the real database (log in as Ali → list → quiz 1 → answer → "You scored 1 / 3"; practice row deleted).
- **Why:** this is the waiter: it takes the student's clicks to the Service and shows what comes back. It never touches SQL or DAOs.
- **Notes:**
  - **One window, four screens:** QuizFrame uses a **CardLayout**, a deck of cards where only the top one shows. Changing screen = `cards.show(deck, "list")`.
  - **Layouts:** GridBagLayout (grid of labels and boxes, login and result), BorderLayout (north / centre / south: list and question screens), BoxLayout (options under each other), FlowLayout (row of buttons).
  - **Events:** `button.addActionListener(e -> …)` = "when clicked, run this". Enter in the Student ID box also logs in.
  - **runBusy:** every Service call goes through one helper that shows a wait cursor and turns any QuizException into a message box, so each screen doesn't need its own try/catch.
  - **Layer trace, "Start quiz":** Start button → QuizListPanel.startSelected → QuizFrame.startQuiz → QuizService.startQuiz (rules) → QuizDAO.findById / QuestionDAO.findByQuizId / AttemptDAO.findByQuizAndStudent / AttemptDAO.start → `INSERT INTO attempts (quiz_id, student_id) VALUES (?, ?)` → QuizSession back up → QuestionPanel shows question 1.
  - **Server IP flow:** LoginPanel → QuizFrame.login → QuizService.login(serverIp, id) → DBConnection.setHost(ip). From then on every connection goes to the teacher's Mac. The GUI still only talks to the Service.
  - **Answers:** a `Map<Integer, Character>` (question_id → letter). Saved the moment a radio button is clicked, so Previous / Next never lose an answer. A **ButtonGroup** allows only one option per question.
  - **Countdown:** a Swing `Timer` calls tick() every second. It uses the server's clock: at start, clockOffset = server time − laptop time; each tick, server now ≈ laptop now + offset. At 00:00 it submits automatically.
  - **finish()** stops the timer **before** submitting, and only runs once (so the auto-submit and the Submit button can't both send).
  - **Closing the window mid-quiz** asks first; the attempt can be resumed until the deadline (see S2-02).
  - **connectTimeout=5000** in the JDBC URL: a wrong IP fails after 5 s with "Cannot reach the quiz server" instead of freezing.
  - `escape()` turns `<` into `&lt;` so a question like "List<String>" isn't read as HTML.
  - **Known limitation:** Service calls run on the Swing thread, so the window pauses briefly during each call. Fine on a LAN; a bigger app would use SwingWorker.
- **Learned:** _(your words)_

## S3-02 · LAN setup + runnable jar (29 Nov)
- **Did:** added sql/lan_setup.sql (limited 'student' MySQL account), README.md (teacher and student steps), Maven Shade plugin (`mvn package` → target/quizapp.jar), and db.properties can now sit next to the jar.
- **Why:** student laptops need (1) the app as one file they can double-click/run, (2) a MySQL account that can't damage anything, (3) the teacher's Mac to accept connections.
- **Notes:**
  - **MySQL already listens on all interfaces** (`*.3306`), so no bind-address change was needed. The Mac **firewall** must allow `mysqld`, just like Python in the LAN spike.
  - **Least privilege:** 'student' can only SELECT students / quizzes / questions, INSERT + SELECT attempts, and UPDATE only score, total, submitted_at. It can't DELETE, DROP or change quizzes. Even if a student finds the password, the damage is limited.
  - `'student'@'%'`: `%` means "from any IP", needed because hotspot IPs change.
  - **Shade plugin** packs our classes + the MySQL driver into one jar with `Main-Class: com.quizapp.Main` in its manifest, so `java -jar quizapp.jar` works.
  - **db.properties is excluded from the jar:** DBConnection first looks for db.properties in the folder the app runs from, then in resources (IntelliJ). Each laptop keeps its own; no password is baked into the jar.
  - **Known limitation (good viva answer):** the student app reads `correct_option` to score, so a student with the password and a MySQL client could read the answers. Fix for a later version: score on the server (stored procedure or a small server program). Listed under "Won't have (this time)".
- **Learned:** _(your words)_

## S3-03 · LAN test on one Mac + clearer connection errors (29 Nov)
- **Did:** created the limited 'student' MySQL account (random password, saved only in git-ignored dist/db.properties) and ran the packaged jar from dist/ as 'student' over the Mac's LAN IP (10.90.1.169), not localhost. Added friendly messages for two more connection errors, with 2 new tests (29 tests in total, all pass).
- **Why:** proves the student side works over the network with the limited account before a real classroom test.
- **Results:**
  - Connected as `student@10.90.1.169`; Sara logged in, took quiz 1, scored 3/3; a second try was refused.
  - **Refused by MySQL** (least privilege works): DELETE FROM attempts, changing student_id on an attempt, extending a quiz's closes_at, adding a student, DROP TABLE.
  - **Wrong IP** (192.0.2.1, an address reserved for testing) → after 5 s: "Cannot reach the quiz server…".
- **Notes:**
  - **Error 1130** "Host … is not allowed to connect": a MySQL server answered at that IP, but it's not the teacher's (or the user isn't allowed from this computer) → "Check that you typed the teacher's server IP".
  - **Error 1045** "Access denied": wrong user or password in db.properties → "Ask the teacher to check db.properties".
  - `getSQLState()` gives a category ("08" = connection failed), `getErrorCode()` gives MySQL's exact error number.
  - **Not yet tested:** the Mac firewall. Connecting to your own IP never passes through it. That needs a second device (README step 3 allows mysqld).
  - **dist/** = the folder to copy to a student laptop: quizapp.jar + db.properties (student account). It's git-ignored because it contains a password.
- **Learned:** _(your words)_

## S3-04 · More seed data: 70 students + Java Practice quiz (29 Nov)
- **Did:** rewrote sql/seed.sql: 70 students with IDs 126M1H001 to 126M1H070 (replacing S101–S103), and quiz 4 "Java Practice" (Java, open for 14 days, 20 minutes) with 10 simple questions. Reloaded schema.sql + seed.sql and checked it through the app as a student over the LAN.
- **Why:** a realistic class size and a proper quiz to practise with. The ID format matches the real roll-number style.
- **Notes:**
  - IDs are VARCHAR(20), so "126M1H001" fits; the leading zero is kept because it's text, not a number.
  - Names are placeholders ('Student 01' …). Replace them with real names in seed.sql, keeping the IDs.
  - Quiz 4's correct answers are spread over A, B, C and D, so guessing one letter doesn't win.
  - Re-running schema.sql drops and recreates the tables, but the 'student' account's permissions survive: MySQL stores grants separately (in its own mysql database), by table name.
  - **The Mac's IP changes with the network** (10.90.1.169 yesterday, 10.100.225.103 on the hotspot today). With the old IP the app correctly said "Cannot reach the quiz server". Always check with `ipconfig getifaddr en0` before class.
  - Checked: old ID S101 and out-of-range IDs (126M1H000, 126M1H071) are refused; 126M1H001 and 126M1H070 log in; quiz 4 has 10 questions and scores 10/10 when all are correct.
- **Learned:** _(your words)_

## S3-05 · Fix: window froze ("spinning wheel") when the server didn't answer (29 Nov)
- **Problem:** typed the hotspot IP 10.100.225.103 while the Mac was on the hostel Wi-Fi (IP 10.90.1.169). Nothing answered at that address, and the window froze with the spinning wheel.
- **Did:** every server call now runs on a background thread (SwingWorker) with a "Connecting to the server..." message over the window; added socketTimeout=15000; the quiz list asks for the time once instead of once per quiz; the Student ID stays filled in after a failed login. Checked in the real GUI: with an unreachable IP the window keeps responding (1 ms), and the error appears after about 6 s. Then a full Java Practice run worked. 30 tests pass.
- **Why it froze:** Swing has **one thread** (the Event Dispatch Thread, EDT) that both draws the window and handles clicks. The old code called MySQL on that thread, so while it waited for the network, nothing could be drawn: macOS shows the spinning wheel when an app stops responding.
- **Notes:**
  - **SwingWorker:** `doInBackground()` runs on a worker thread (talks to MySQL); `done()` runs back on the EDT, the only place where it is safe to change the screen. `get()` returns the result or throws what doInBackground threw (wrapped in ExecutionException).
  - **Analogy:** before, the waiter walked to the storeroom himself and the restaurant stood still. Now the waiter hands the order to a runner and keeps serving; the runner comes back with the plate.
  - **runInBackground(message, task, onSuccess, onFailure):** one helper used for login, quiz list, start and submit, so the threading code lives in one place.
  - **Busy layer = glass pane:** a see-through sheet over the whole window. While visible it shows the message and swallows clicks; the `busy` flag also ignores a second Enter press, so there's only one server call at a time.
  - **volatile** on DBConnection.hostOverride: it's written by one worker thread and read by later ones; volatile makes sure every thread sees the latest value.
  - **connectTimeout vs socketTimeout:** connect = how long to wait for the server to pick up (5 s); socket = how long to wait for an answer once connected (15 s).
  - **Lesson:** the Mac's IP depends on the network it is on. Check `ipconfig getifaddr en0`, or use `localhost` when the app runs on the teacher's Mac itself.
- **Learned:** _(your words)_

## S3-06 · FlatLaf look-and-feel (30 Nov)
- **Did:** added the FlatLaf 3.8 dependency (latest on Maven Central) to pom.xml and called `FlatLightLaf.setup()` at the start of Main. Checked: `mvn -q compile` OK, the app starts with look-and-feel "FlatLaf Light", 30 tests pass, quizapp.jar includes FlatLaf.
- **Why:** Swing's default look is old-fashioned. A look-and-feel (LaF) changes how every button, box and table is drawn, without changing any screen code.
- **Notes:**
  - It must be set **before any window is created**: components pick up their look when they're built, so a window made earlier would keep the old look.
  - It's one line in Main; no GUI class changed. That's the benefit of a LaF: it's like changing the restaurant's plates and tablecloths without changing the recipes.
  - The Shade plugin packs FlatLaf into quizapp.jar automatically, so student laptops need nothing extra.
- **Learned:** _(your words)_

## S3-07 · Polish: login screen + Style class (30 Nov)
- **Did:** added gui/Style (one place for fonts and padding) and used it on the login screen: title 22pt bold, everything else 16pt, padding around the edge.
- **Why:** bigger text is easier to read in a classroom; one Style class means the sizes are the same on every screen and can be changed in one place.
- **Notes:**
  - `Style.TITLE`, `Style.BODY`, `Style.BIG` are `static final` fonts: shared constants, made once.
  - `Style.padding()` returns an **EmptyBorder**: invisible space around a panel's edge (like a margin on paper).
  - Fonts are based on FlatLaf's own font (`UIManager.getFont("Label.font")`), so they keep its style, only bigger.
- **Learned:** _(your words)_

## S3-08 · Polish: quiz list screen (30 Nov)
- **Did:** welcome line in the title font, table and buttons in the body font, bold table header, taller rows (32 px), "Start selected quiz" in bold, Style padding.
- **Why:** easier to read and to click the right row; the main action stands out.
- **Notes:**
  - `table.getTableHeader()` is the grey row with the column names; it has its own font.
  - `setRowHeight(32)`: rows must be taller when the font is bigger, or the text gets cut off.
- **Learned:** _(your words)_

## S3-11 · Removed the coloured answer buttons and the review list (30 Nov)
- **Did:** undid S3-09 and S3-10 with `git revert` (also removed the now-unused Style.escape). The test screen is back to radio buttons, and the result screen just shows the score.
- **Why:** the coloured 2x2 buttons looked too much like Kahoot and didn't suit the app; the review list was pointless without the correct answers. Simpler is better for this project.
- **Notes:** `git revert <commit>` makes a new commit that does the exact opposite of an old one. History is kept (nothing is erased), but the code goes back.

## S3-12 · Import a test from a CSV file with LOAD DATA (terminal) (1 Dec)
- **Did:** added docs/sample_test.csv (5 Java questions), sql/tests/import_template.sql and sql/tests/sample_import.sql; turned on `local_infile` on the server; README "How to add a test from a spreadsheet". No Java changes.
- **Why:** the teacher can write questions in Excel / Google Sheets and load a whole test with one command instead of typing INSERTs.
- **Tested:** sample_import.sql → quiz 5 "Java Sample (CSV)" with 5 questions, no warnings, shows as Open in the student app; the question with a comma and the one with "static" in quotes were stored exactly. A CSV with one `correct = E` row (and Windows line endings, and " b ") → 2 of 3 rows loaded, warning 3819 "Check constraint 'questions_chk_1' is violated"; " b \r" became exactly 'B'. That test quiz was deleted afterwards.
- **Notes:**
  - **LOAD DATA LOCAL INFILE:** the mysql client reads the file on my Mac and sends it to the server, which turns each line into a row. Needs `local_infile = 1` on the server **and** `--local-infile=1` on the client (both sides must agree, because reading files is a security risk).
  - `FIELDS TERMINATED BY ','` splits columns; `OPTIONALLY ENCLOSED BY '"'` lets a field contain commas when it is in quotes; `""` inside quotes means one `"`. `IGNORE 1 LINES` skips the header.
  - **Columns go into variables first** (`@question, @a, … @correct`), then `SET` cleans them up and fills the real columns. That's how `quiz_id` is added: it isn't in the CSV at all.
  - **`SET @qid = LAST_INSERT_ID();`** right after the quiz INSERT: LAST_INSERT_ID() gives the AUTO_INCREMENT id this connection just created, so every question gets the right quiz_id.
  - `UPPER(TRIM(REPLACE(@correct, '\r', '')))`: Excel saves Windows line endings (`\r\n`), so the last column ends with a hidden `\r`; remove it, trim spaces, make it uppercase.
  - **CHECK constraints are enforced** (MySQL 8.0.46; enforced since 8.0.16), which is what rejects `E`.
  - **LOCAL means "skip bad rows, don't stop":** a bad row becomes a warning and the rest is saved. That's why the script prints SHOW WARNINGS **straight after** LOAD DATA (the next statement that reads a table clears the warnings) and then the count.
  - Not all-or-nothing: the quiz is created even if rows are skipped. Fix the CSV, delete the quiz, run again.
  - My `mysql` command is Anaconda's old 5.7 client; use `/usr/local/mysql/bin/mysql` (the MySQL 8 one).
  - `SET GLOBAL local_infile = 1` resets when MySQL restarts; `SET PERSIST` keeps it.
- **Learned:** _(your words)_

## S3-13 · OOP Quiz imported from CSV (1 Dec)
- **Did:** wrote docs/oop_quiz.csv (10 OOP questions: encapsulation, inheritance, constructors, polymorphism, this, abstract classes, private, overriding, single inheritance, interfaces) and sql/tests/oop_quiz.sql from the template; imported it as quiz 7 "OOP Quiz" (open until 15 Dec, 20 minutes).
- **Result:** 10 rows loaded, no warnings; shows as Open in the student list; answers containing commas ("No, only one") were stored correctly because they are in quotes in the CSV.
- **Learned:** _(your words)_

## S4-01 · Live test list: countdowns that update by themselves (18 Dec)
- **Did:** the Status column now counts down every second: "Opens in 01:59" → "Open, closes in 1:45:12" → "Closed", and the Start button switches on only while the selected quiz is open. New `service/ServerClock`, new `QuizRules.statusText()` + `countdown()`, new `QuizService.serverClock()`; `QuizListPanel` got a 1-second `javax.swing.Timer`; `QuizFrame` stops that timer when the list is left (quiz started, log out, window closed). 5 new JUnit tests.
- **Why:** before, a student had to keep pressing Refresh to see a quiz open. Now the screen does it, so everyone can start the moment the quiz opens.
- **Layers:** GUI (`QuizListPanel`: shows the text, runs the timer) → Service (`QuizRules`: decides the status and the text; `ServerClock`: the time) → DAO (`TimeDAO.now()`) → MySQL (`SELECT NOW()`).
- **Tested:** quiz 9 "Flip Test" created to open 2 minutes later and close 1 minute after that. Without any clicking the row went "Opens in 00:02" (Start off) → "Open, closes in 00:52" (Start on) → "Closed"; the 60-second re-syncs happened in between without disturbing it.
- **Notes:**
  - **Server time, never the laptop clock.** A student's laptop clock can be wrong (or changed on purpose). So the list asks MySQL `SELECT NOW()` once, and `ServerClock` remembers the **offset** = server time − laptop time. Every second: server time = laptop time + offset. No server call per second.
  - **Re-sync every 60 s:** the laptop clock can drift a little, so once a minute the list quietly asks MySQL again (a `SwingWorker`, so the window never freezes; no "please wait" box). If the server can't be reached, it keeps the old clock and tries again a minute later.
  - **`javax.swing.Timer`** (not `java.util.Timer`) runs its code on the Swing thread, so it is safe to change the table from it. Same timer type as the countdown on the question screen.
  - **Countdown format:** under an hour `mm:ss` (01:59); an hour or more `h:mm:ss` (1:45:12), so the two can't be confused and the seconds always tick. Seconds round **up**, so it never shows 00:00 while the quiz is still closed.
  - The status rule lives in the Service (`QuizRules`), the GUI only displays it. Start being greyed out is just a hint: `QuizService.startQuiz()` still checks the time on the server when Start is pressed.
  - `stopLiveUpdates()` is called when the list is left, and before the app exits, so the timer isn't ticking for a hidden screen.
  - SQL for a test quiz that opens in 2 minutes:
    `INSERT INTO quizzes (title, topic, opens_at, closes_at, duration_minutes) VALUES ('Live Test', 'Java', NOW() + INTERVAL 2 MINUTE, NOW() + INTERVAL 3 HOUR, 15);`
- **Learned:** The app asks the server "what time is it?" only once a minute, and counts the seconds itself in between, like setting your watch by the school bell and then just reading your watch. The Timer is an alarm that rings every second; each ring, the app rewrites the Status column. The rule "is this quiz open?" sits in the Service, so the screen only shows what the Service decides.

## S4-02 · Shuffled questions and options (18 Dec)
- **Did:** each attempt now shows the questions in a random order, and each question's four options in a random order. New `model/ShuffledQuestion`; `QuizRules.shuffle()`, `toOriginalAnswers()`, `originals()`; `Question.getOption(letter)`; `QuizSession` now holds `ShuffledQuestion`s; `QuizService.startQuiz()` shuffles and `submit()` translates the answers back before scoring; `QuestionPanel` shows `getOptionText(i)`. 4 new tests in QuizRulesTest, 1 in QuizServiceTest; 2 old service tests updated to click "on screen" letters.
- **Why:** students sitting next to each other see different orders, so copying "the answer is C" from a neighbour doesn't work.
- **Layers:** Service shuffles and translates (all the logic), Model carries the shuffled question, GUI just shows option i and remembers which on-screen letter was clicked. The DAO and the database are unchanged: the shuffle is never saved.
- **Tested:** in the real app as 126M1H011 on "Live Test": the questions came in the order q39, q43, q36, … and e.g. q39's options were shown as A,C,B,D. The script clicked the correct option wherever it appeared on screen → MySQL saved score 10 / 10.
- **Notes:**
  - **The key idea, `order`:** for each question we keep a small array, e.g. `{'C','A','D','B'}` = "screen A shows original C, screen B shows original A, …". `originalLetter('B')` → 'A'; `screenLetter('C')` → 'A'.
  - **Scoring never uses the on-screen letter.** The GUI sends what was clicked on screen; `toOriginalAnswers()` turns each into the original letter; then the old `score()` compares it with `correct_option` from MySQL, exactly as before. So `score()` didn't change at all.
  - `Collections.shuffle(list, random)` = shuffling a deck of cards. We shuffle a **copy**; the list from the database is never changed.
  - **Seed = attempt ID.** `new Random(attemptId)`: a "seed" is the starting point of the random numbers. Different attempt → different order; the same attempt resumed after a crash → the same order again, so the student isn't confused.
  - Tests use `new Random(seed)` with 50 different seeds, so they aren't "lucky" with one order and they give the same result every run.
- **Learned:** The Service mixes up the questions like a deck of cards and writes down a small "key" for each question saying which original option went where. When the student submits, the Service uses the key to turn their on-screen letters back into the original letters, and only then marks them. So the shuffle changes what the student sees, but never the marking.

## S4-03 · Animated result screen with a per-question review (18 Dec)
- **Did:** the result screen now has a score bar (`JProgressBar`) that fills from 0 to the score in about 1 second, a message by percentage (80%+ "Excellent!" in green, 50–79% "Good job!" in amber, below 50% "Keep practising!" in red), and a scrollable review: ✓ or ✗ per question, "Your answer" (green if right, red if wrong) and, when wrong, "Correct answer" highlighted in green. New `model/AnswerReview`; `QuizResult` now also carries percent, message and reviews; `QuizRules.percent()`, `message()`, `review()`; `escape()` moved to `Style` so both screens share it. 3 new tests in QuizRulesTest, 1 in QuizServiceTest.
- **Why:** students learn from their mistakes straight away, and the animation and message make finishing a test feel rewarding.
- **Layers:** Service decides everything (percent, which message, right/wrong for each question, which on-screen letters to show); Model `QuizResult` + `AnswerReview` carry it; GUI `ResultPanel` only draws it and animates the bar. Nothing new is saved in MySQL (no schema change).
- **Tested:** in the real app, 126M1H012 and 126M1H013 took "Live Test" with 3 wrong on purpose and 1 skipped → "You scored 6 / 10", bar at 26% after a fraction of a second and 60% at the end, "Good job!" in amber, wrong rows red with ✗ and the right answer in green, the skipped question shown as "(not answered) ✗".
- **Notes:**
  - **Animation with a Swing Timer:** a `Timer` fires every 15 ms; each time, `animate()` works out how much of the 1 second has passed (`System.nanoTime()`) and sets the bar to that share of the score. It uses real time, not "number of ticks", so a slow laptop still takes about 1 second. "Ease out" (`1 - (1-p)³`) makes it start fast and slow down at the end.
  - **Percent rounds down** (7/9 = 77.7% → 77%), so the score is never shown better than it is, and 79.9% can't become "Excellent!".
  - **The 80/50 rule is written once**, in `QuizRules.message()`. The GUI picks the colour by comparing the message with `QuizRules.EXCELLENT` / `GOOD_JOB`, instead of repeating the numbers.
  - **Colour AND symbols:** ✓/✗ and the words "Your answer" / "Correct answer" carry the meaning, so a colour-blind student loses nothing.
  - **macOS colours:** a `JLabel` is see-through by default, so `setBackground()` does nothing until `setOpaque(true)`. `bar.setBorderPainted(false)` removes the progress bar's grey frame so it looks the same everywhere.
  - Review letters are the **on-screen** letters (what the student saw after shuffling); right/wrong is decided with the **original** letters, exactly like the score.
  - **Trade-off to know for the viva:** the correct answers are shown as soon as a student submits, while the quiz may still be open for others. A student who finished could tell a friend. (In S3-10 the plan was to show answers only after the quiz closes.) Fine for practice quizzes; for a graded test, the review could be hidden until `closes_at`.
- **Learned:** The Service works out everything about the result (the score, the percent, the message and which answers were right) and puts it in a QuizResult "box". The result screen just unpacks the box and draws it. The bar uses a Timer that ticks every 15 ms and pushes the bar a bit further each time, so it looks like it is filling up. A label only shows a background colour if you tell it it isn't see-through (`setOpaque(true)`).

## S4-04 · Hide correct answers until the quiz window closes (18 Dec)
- **Did:** the result screen keeps the animated bar, the message and ✓/✗ for every question, but the **correct answers** are only shown if the quiz has already closed (server time). Before that it says, e.g., "Correct answers will be shown after 19 Dec, 01:11." New `QuizRules.answersVisible()`; `QuizRules.review()` got a `showCorrect` flag; `QuizResult.getAnswersNote()`; `AnswerReview.isCorrectAnswerShown()` (correct letter/text are now `null` when hidden); `ResultPanel` shows the note and skips the "Correct answer" line. 2 new tests in QuizRulesTest, 2 in QuizServiceTest.
- **Why:** fixes the trade-off noted in S4-03: a student who finished early could read the answers off their screen and pass them to students still taking the quiz.
- **Layers:** Service decides (`answersVisible` = quiz status is CLOSED at the server's `NOW()`, the same time already read to check "late"), and leaves the correct answers **out of the result completely**, so the GUI can't show them by mistake. GUI only shows the note if there is one.
- **Tested:** in the real app, 126M1H015 took "Live Test" (open until 19 Dec 01:11) with wrong and skipped answers → "You scored 6 / 10", bar to 60%, "Good job!", ✗ rows show only "Your answer …", and the italic note "Correct answers will be shown after 19 Dec, 01:11."
- **Notes:**
  - **Server time again:** `submit()` already asks MySQL for `NOW()` to check lateness; the same value decides whether answers are visible. The laptop clock is never used.
  - **When can they be shown?** Only when a submit arrives after `closes_at`, which happens when a student starts late (deadline capped at `closes_at`) and their answers arrive in the 30-second grace period. Tested in `correctAnswersShownWhenSubmittedAfterTheQuizClosed`.
  - **Limit to know for the viva:** the result screen only appears right after submitting, so for most students the answers stay hidden; there is no "view my results later" screen yet. Also, the student app still loads `correct_option` from MySQL to mark the quiz on the laptop, so this hides answers on screen, but a student who took the app apart could still find them. Marking on the server would be the full fix.
  - `null` means "not sent": the Service doesn't hide the answer, it never puts it in the box.
- **Learned:** The Service now checks the server clock when a quiz is submitted: if the quiz is still open for others, it leaves the correct answers out of the result and adds a note with the closing time instead. The student still sees their score, the message and which ones were right or wrong, just not what the right answers were.

## S4-05 · Quizzes without a time limit (20 Dec)
- **Did:** `duration_minutes = 999999` now means "no time limit". New `Quiz.NO_TIME_LIMIT` and `Quiz.hasTimeLimit()`; `QuizRules.deadline()` returns `closes_at` for such a quiz; the quiz list shows "No limit" and the question screen shows "No time limit". 1 new test in QuizRulesTest.
- **Why:** practice quizzes should not rush the student.
- **Layers:** Model knows what 999999 means, Service (`QuizRules`) decides the deadline, GUI only changes the text. The DAO and the schema are unchanged.
- **Notes:**
  - **The quiz still has a closing time.** `closes_at` is NOT NULL, so that is the only deadline. In the last hour before it, the normal countdown appears, so the auto-submit is not a surprise.
  - **Why not 0?** An older copy of the app would calculate "start + 0 minutes" and say "Your time for this quiz is up". With 999999 an old copy still works; it just shows a very long countdown.
  - **A special value like this is called a "sentinel".** It is written once, in `Quiz`, so no other class repeats the number.
  - **pom.xml:** fixed `maven-compiler-plugin` to 3.13.0. IntelliJ's built-in Maven 3.6.3 otherwise picks 3.1, which ignores `maven.compiler.release` and fails with "Source option 5 is no longer supported".
- **Learned:** (write in my own words)

# QuizApp v2

## S5-00 · Isolate the v2 database (21 Dec)
- **Did:** every SQL file (schema, seed, results, lan_setup, tests/*) and db.properties(.example) now use `quizapp_v2`. Created it with schema.sql + seed.sql (4 quizzes, 15 questions, 70 students). Row counts of the v1 database `quizapp` were the same before and after (12 / 80 / 70 / 17, plus a checksum of attempts). `mvn -q test`: 49 tests pass.
- **Why:** v2 will change the tables a lot; v1.1 and its real results in `quizapp` must stay safe.
- **Learned:** Two databases on one MySQL server are like two separate cupboards. Changing `USE quizapp` to `USE quizapp_v2` makes every script open the new cupboard, so `DROP TABLE` in schema.sql can never empty the old one.

## S5-01 · Javalin web server with /api/health (21 Dec)
- **Did:** pom.xml: Javalin 7.3.0 (web server), Jackson 2.23.1 (JSON), slf4j-simple (server log). New `api/ApiServerMain` with its own `main`: starts Javalin on port 8080 on all network interfaces (`0.0.0.0`) and prints the LAN URLs. `GET /api/health` → `{"status":"ok"}`. Tested with curl on `localhost` and on the Mac's LAN IP.
- **Why:** v2 moves the database behind a server, so other devices talk HTTP to the teacher's Mac instead of MySQL. A health check is the simplest way to prove "the server is up and I can reach it".
- **Notes:**
  - **localhost vs 0.0.0.0:** `localhost` only accepts requests from this Mac. `0.0.0.0` means "every network card", so a phone on the hotspot can connect too.
  - **Route:** `config.routes.get("/api/health", ctx -> ...)` = "when a GET request for this path arrives, run this code". `ctx` (context) holds the request and the response.
  - `ctx.json(Map.of("status","ok"))`: Jackson turns the Java map into the text `{"status":"ok"}`.
  - Javalin 7 needs Java 17 (it runs on Jetty 12), the same version this project already uses.
- **Learned:** The API server is a new front door to the same kitchen: it listens on port 8080 and answers web requests with JSON. Listening on 0.0.0.0 lets other devices on the hotspot reach it, not just this Mac.

## S5-02 · GET /api/quizzes with a DTO (21 Dec)
- **Did:** new `api/QuizDto` (record: id, title, topic, opens_at, closes_at, duration_minutes, status). `GET /api/quizzes` uses the **existing** `QuizService.listQuizzes()` and `statusesOf()` (one `SELECT NOW()` on the server), then turns each quiz into a `QuizDto`. Status words: OPEN / UPCOMING / CLOSED. New `QuizDtoTest` (4 tests: field mapping, status words, exact JSON, list with a fake server clock). 53 tests pass.
- **Why:** other devices need the quiz list, but must never receive the questions or the correct answers.
- **Layers:** API (`ApiServerMain.quizList`) → Service (`listQuizzes`, `statusesOf` decide everything) → DAO (`QuizDAO`, `TimeDAO`) → MySQL `quizapp_v2`. The API only repackages; no rule lives there.
- **Notes:**
  - **DTO = an envelope with only the allowed fields.** The model `Quiz` stays as it is; the DTO decides what goes over the network. Questions are not in it, so they can't leak.
  - **record:** `record QuizDto(int id, ...)` writes the final fields, constructor and getters (`dto.id()`) for us.
  - `@JsonProperty("opens_at")`: the Java name stays `opensAt`, the JSON name is `opens_at`.
  - Times are sent as text `2026-12-21T10:00:00` (ISO 8601) with a fixed pattern, so seconds are always shown.
  - The test builds a real `QuizService` with fake DAOs (anonymous subclasses), so no MySQL and no server are needed.
- **Learned:** The API puts each quiz into a small "envelope" (the DTO) that only has the fields students may see. The Service still decides open, upcoming or closed with the server's clock; the API just copies the answer into the envelope.

## S5-03 · Friendly JSON errors (21 Dec)
- **Did:** new `api/ApiErrors`: every problem is answered as `{"error":"..."}` with a status code. `QuizException` → 400 (a rule said no) or 503 (the database can't be reached); any other exception → 500 with a general message (the stack trace is printed only in the server window); unknown URL → 404 `{"error":"Not found: GET /api/quizes"}`. New `ApiErrorsTest` (3 tests). 56 tests pass. Checked with curl: 404 for a typo, and 503 when the server's db.properties points at a port where no MySQL is running.
- **Why:** a client (desktop app now, phone page later) needs a short message it can show the student, not a page of Java errors. Stack traces can also reveal internal details.
- **Notes:**
  - **HTTP status codes:** 2xx = OK, 4xx = the client asked for something wrong, 5xx = the server has a problem. 503 "Service Unavailable" means "I'm up, but something I depend on (MySQL) isn't".
  - `config.routes.exception(QuizException.class, ...)` = "if this kind of exception escapes a route, run this code instead of crashing the request".
  - The more specific handler (`QuizException`) wins over the general one (`Exception`).
  - We re-use the Service's messages: `databaseError()` already turns an SQLException into friendly text.
- **Learned:** When something goes wrong, the server now answers with a short JSON message and a number (400, 404, 500, 503) that says whose fault it is. The long technical error is only printed on the teacher's screen.

## S5-04 · Sprint S5 done: README, roadmap, tag v2.0-alpha1 (21 Dec)
- **Did:** README section "v2: HTTP API server" (how to start it, endpoints, phone test, macOS firewall). ROADMAP_V2: S5 and FR-21, FR-22, FR-23 marked ☑. Checked: no file of the desktop app (gui, service, dao, model, util, Main) changed in S5; `quizapp.jar` still starts the desktop app, has no db.properties, and can also run the API (`java -cp quizapp.jar com.quizapp.api.ApiServerMain`). Tag `v2.0-alpha1`.
- **Why:** the end of every sprint is a fixed point you can go back to and show.
- **Notes:** the jar grew from about 5.5 MB to 15 MB because Javalin brings the Jetty web server with it.
- **Learned:** At the end of a sprint we write down how to use the new feature, tick the finished requirements, and put a tag on the commit so this exact version can always be found again.

## S6-01 · Error kinds: the Service says what went wrong, the API picks the HTTP code (21 Dec)
- **Did:** `QuizException` got a `Kind` (INVALID, NOT_LOGGED_IN, NOT_ALLOWED, NOT_FOUND, CONFLICT, DATABASE). Every `throw` in `QuizService` now names its kind (e.g. "You have already submitted this quiz." = CONFLICT, "This quiz opens at …" = NOT_ALLOWED). `ApiErrors.statusFor()` turns the kind into 400 / 401 / 403 / 404 / 409 / 503. Messages are unchanged, so the desktop app shows exactly the same text. 1 new test; 57 pass.
- **Why:** S6 needs clear codes (401 not logged in, 403 not allowed, 404 not found, 409 already attempted / closed) so a client can react correctly, not only show text.
- **Notes:**
  - **Separation of layers:** the Service must not know about HTTP (it could be used by a desktop app, a test or a web server). It only says *what kind* of problem; the API layer translates that into HTTP numbers.
  - An `enum` is a fixed list of named values; `switch (e.getKind())` picks a code for each.
  - The old 2-argument constructor (message + SQLException) is only used for database errors, so it sets DATABASE.
- **Learned:** Each problem the Service reports now carries a label such as "not found" or "conflict". The API reads the label and sends the matching number, like 404 or 409, while the message stays the same.

## S6-02 · Student flow over HTTP on the server: login token, start, submit, result (21 Dec)
- **Did:**
  - New `service/StudentSessions`: login → random token (UUID) kept in server memory; `studentFor(token)` (401 if unknown); `start` (the existing `QuizService.startQuiz` rules) remembers the session with its shuffled order; `submit` marks **on the server** and checks: your own attempt (403), it exists (404), not submitted twice (409), letters A–D for questions of this quiz (400); `result` gives the same result again, with correct answers once the quiz has closed.
  - `QuizService`: `result()` (the result again, with the server time now), `submittedQuizIds()`; the scoring code moved into `buildResult()` so submit and result share it. `AttemptDAO.findSubmittedQuizIds()` (one SELECT).
  - API: `POST /api/login`, `GET /api/quizzes` (now needs the token, plus `alreadyAttempted`), `POST /api/quizzes/{id}/start`, `POST /api/attempts/{id}/submit`, `GET /api/attempts/{id}/result`, `GET /api/time`. New `api/Dtos` (LoginRequest/Response, QuestionDto, StartResponse, SubmitRequest, ResultDto, ReviewDto, TimeDto). The 404 handler now keeps the Service's message.
  - New `StudentSessionsTest` (11 tests); 68 pass. Live curl run on `quizapp_v2`: 401 / 403 / 404 / 409 / 400 all as expected, the start JSON contains no correct answers.
- **Why:** so far the desktop app loaded `correct_option` from MySQL and marked on the laptop: a student who took the app apart could find the answers. Now the answers never leave the server before the quiz closes.
- **Notes:**
  - **Token = cloakroom ticket.** The server keeps `token → student` in a `ConcurrentHashMap` (safe when many requests arrive at once). Every request sends `Authorization: Bearer <token>`.
  - **The shuffle is remembered on the server** (the `QuizSession` per attempt), so the on-screen letters the client sends can be translated back to the original letters before marking, exactly as in v1.
  - **Kept rule (on purpose):** a late starter's deadline is still capped at `closes_at`, as in v1. If late starters got their full duration after closing, they would still be writing while the correct answers are already visible to others.
  - **Limit:** tokens and the remembered answers live in memory. After a server restart students log in again and press Start (the MySQL attempt is resumed with its original deadline); a result submitted before the restart can't be reopened (only the score is in MySQL).
  - `synchronized (state)`: two Submit requests for the same attempt at the same moment: one waits, then gets 409.
- **Learned:** When a student logs in, the server gives them a secret ticket (token) and remembers it. With that ticket they can start a quiz and send their answers, and the server marks them itself, so the correct answers never have to be sent to the student's device.

## S6-03 · Desktop app talks HTTP: ApiClient replaces the DAOs in the GUI (21 Dec)
- **Did:** new `client/ApiClient` (Java's built-in `java.net.http.HttpClient` + Jackson) with the same methods the GUI used on `QuizService`: `login(server, id)`, `listQuizzes()`, `serverClock()` (new `GET /api/time`), `startQuiz()`, `submit()`, `defaultServer()` ("localhost"). `QuizFrame` now holds an `ApiClient` instead of a `QuizService`; no other GUI code changed. The Server IP box accepts `10.0.0.5` (port 8080 is added) or `10.0.0.5:9090`. Timeouts: 5 s to connect, 15 s per request. Errors become the same friendly `QuizException` messages (the server's `{"error"}` text, or "Cannot reach the quiz server at …"). Test fakes moved into a shared `FakeSchool`; new `ApiClientTest` (5 tests) starts a real Javalin server on a free port and runs the whole quiz through `ApiClient`. 73 pass. The Javalin banner is switched off.
- **Why:** the student's laptop no longer needs MySQL access or a database password; it only needs the server's address.
- **Layers now:** GUI → `ApiClient` → (HTTP) → API (`ApiServerMain`) → Service (`StudentSessions`, `QuizService`) → DAO → MySQL. The GUI and the Service are the same classes as before; only the "wire" between them changed.
- **Notes:**
  - **Same methods, different insides:** because `ApiClient` copies the method names and return types of `QuizService`, the screens didn't have to change. This is why layers help.
  - The client builds each question with `'?'` as its correct option and the order `A,B,C,D`: the options already come shuffled from the server, and the client really doesn't know the answer.
  - `FAIL_ON_UNKNOWN_PROPERTIES = false`: if a newer server adds a JSON field, an older app ignores it instead of crashing.
  - Port `0` in a test = "give me any free port", so the test never clashes with a running server.
- **Learned:** The desktop app now sends its questions to the server over the network instead of opening the database itself. Because the new helper has the same method names as before, the screens stayed the same.

## S6-04 · Sprint S6 done: no password in the student jar, README, roadmap, tag v2.0-alpha2 (21 Dec)
- **Did:** proved the student side needs no database credentials: `quizapp.jar` has **0** `db.properties` entries, and **0** files inside it contain the server's database password (searched every unpacked file; the password was never printed). Ran the student flow with only `quizapp.jar` in an empty folder against the server on the Mac's LAN IP: login, quiz list, start (10 shuffled questions, deadline), submit (1/10, "answers shown after 4 Jan"), start again → 409. README: v2 section rewritten (server, student laptop, endpoints, codes, phone, firewall, limits). ROADMAP: S6 and FR-24 … FR-28 ☑, decisions noted. Tag `v2.0-alpha2`.
- **Why:** "the student app holds no database password" is a requirement (FR-28), so it needs proof, not just a promise.
- **Notes:** `jndi.properties` in the jar comes from Jetty (web server settings, no secrets). The jar still contains the DAO and MySQL driver classes (the same jar is also the server), but without the password they can't log in to MySQL; and the `student` MySQL account is no longer needed by v2.
- **Learned:** I checked the finished app file to make sure the database password is not hidden anywhere inside it. Students now only need the app and the teacher's IP; the server is the only one that can open the database.

## S7-01 · Built-in H2 database: no MySQL needed (db.type = h2 | mysql) (21 Dec)
- **Did:**
  - `pom.xml`: H2 2.6.260 (a whole database engine inside one jar).
  - New `util/AppPaths`: the app's own folder `~/QuizApp` (tests use a temp folder via `quizapp.home`).
  - New `util/H2Schema`: the same 4 tables as `sql/schema.sql`, but `CREATE TABLE IF NOT EXISTS` and no `DROP`, so it can run at every start.
  - `util/DBConnection`: reads `db.type` (default **h2**). H2 → `jdbc:h2:file:~/QuizApp/data/quizapp;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1`, and on the first connection of a run it creates the tables. MySQL → exactly as before. A missing `db.properties` is now fine (= H2). `describe()` for the host screen (never the password). `useSettings()` for tests.
  - My own `src/main/resources/db.properties` (git-ignored) got the line `db.type=mysql`, so IntelliJ keeps using `quizapp_v2`. Checked: `TimeDAO.now()` and the quiz list still come from MySQL.
  - New `H2SchemaTest` (4 tests): the file and 4 tables appear; running the schema again keeps data; CHECK and FOREIGN KEY work; the whole student flow (login, list, start, submit, "already attempted") with the **real DAOs** on H2. 77 pass.
- **Why:** a teacher without MySQL must be able to install one file and host a class (FR-29).
- **Notes:**
  - **Embedded database = a fridge built into the kitchen** instead of a separate storeroom (MySQL server). No install, no password, but only this app on this computer can open it.
  - The DAOs did not change at all: `MODE=MySQL` makes H2 understand `AUTO_INCREMENT`, `NOW()` and `DATETIME`. This is why the DAO layer is the only one that knows SQL.
  - `DB_CLOSE_DELAY=-1`: without it H2 closes the file whenever the last connection closes and reopens it for the next query (slow with a class of students).
  - H2 locks the file: two copies of the app can't host from the same database at the same time.
  - `INTERVAL '1' HOUR` (with quotes) works in both H2 and MySQL; `INTERVAL 1 HOUR` only in MySQL (only seed/test SQL used it).
- **Learned:** The app now has its own small database inside it, saved as one file in a QuizApp folder in my home folder. If no MySQL is set up, it uses that file and makes the tables by itself the first time.

## S7-02 · Teacher password: salted PBKDF2 hash, Java built-in only (21 Dec)
- **Did:**
  - New `service/PasswordHasher`: `hash()` makes a 16-byte random salt (`SecureRandom`) and runs **PBKDF2WithHmacSHA256** 600 000 times → one line `pbkdf2-sha256$600000$<salt>$<hash>` (Base64). `matches()` recomputes with the stored salt and iterations and compares with `MessageDigest.isEqual`. A damaged line = "wrong password", never a crash.
  - New `dao/TeacherPasswordDAO`: reads/writes `~/QuizApp/teacher.properties` (only the hash line), file permissions `rw-------` on macOS.
  - New `service/TeacherAccount` (the rules): `needsPassword()` (first run?), `setPassword(pw, repeat)` (≥ 8 characters, both the same, can't overwrite an existing one), `checkPassword(pw)` (wrong → `NOT_LOGGED_IN`).
  - New `PasswordHasherTest` (7 tests). 84 pass.
- **Why:** FR-31. Hosting a class gives access to all tests and answers, so it needs a password, and the password must never be stored as plain text.
- **Notes:**
  - **Hash = a one-way blender:** you can turn a password into the hash, but not the hash back into the password. To check, blend the typed password the same way and compare.
  - **Salt = a random extra ingredient per password**, stored next to the hash. Two teachers with the same password get different hashes, and pre-computed "hash dictionaries" (rainbow tables) are useless.
  - **600 000 iterations = slow on purpose:** about half a second for one check is fine for a teacher, but makes guessing billions of passwords impossibly slow. The number is stored in the line, so it can be raised later without breaking old passwords. Tests use 1 000 to stay fast.
  - `char[]` instead of `String`: a `char[]` can be wiped (`clearPassword()`); a `String` stays in memory until Java throws it away.
  - `MessageDigest.isEqual` takes the same time whether the first byte or the last byte differs, so the timing of the answer gives nothing away.
  - It's a file, not a table, so it works the same with H2 and MySQL and is never inside the installer.
- **Learned:** The app never saves the teacher's real password. It saves a scrambled version made with a random salt, and to check a password it scrambles the typed one the same way and compares.

## S7-03 · CSV import of the class list and of tests: checked first, saved in one transaction (21 Dec)
- **Did:**
  - New `util/CsvParser`: splits CSV text into rows of cells with their line numbers. Handles `"quoted, text"`, `""` inside quotes, line breaks inside quotes, `\n` / `\r\n`, and Excel's invisible BOM.
  - New `service/ImportService` (the rules):
    - Class list `student_id,name`: 2 columns; ID 1–20 characters, no spaces, not twice in the file (case ignored); name 1–100.
    - Test: title (1–100), topic (≤ 50, optional), opens / closes typed as `2026-12-22 09:00` (closes after opens), duration 1–999999 minutes (999999 = no limit); questions CSV in the existing format `question,option_a,option_b,option_c,option_d,correct`: 6 columns, text ≤ 500, options ≤ 200, none empty, correct A–D (`b` is fine, becomes `B`).
    - **All** problems are collected with line numbers ("Line 4: option_b is empty.", at most 10 shown); nothing is saved if there is even one.
    - `readFile()`: UTF-8, or Windows-1252 if the bytes aren't UTF-8 (Excel on Windows).
  - `StudentDAO.saveAll()` (UPDATE the name if the ID exists, else INSERT) and `count()`; `QuizDAO.insertWithQuestions()` (quiz + all questions with `addBatch`). Both in **one transaction**: `setAutoCommit(false)` … `commit()`, and `rollback()` on any error.
  - New `ImportServiceTest` (10 tests): parser, `docs/sample_test.csv` and `docs/oop_quiz.csv` are valid, every bad row reported, header/empty/too long, class list rules, test details, a Windows-1252 file, and on H2: a valid test is saved; a failing 2nd question also removes the quiz row; a failing 2nd student also removes the 1st. 94 pass.
- **Why:** FR-32. The teacher no longer needs `sql/tests/import_template.sql` and `LOAD DATA` (which silently skipped bad rows with only a warning).
- **Notes:**
  - **Transaction = a shopping basket:** you put rows in, and only at the till (`commit`) are they bought. If anything goes wrong, you put the whole basket back (`rollback`). Nobody ever sees half a test.
  - Two safety nets: the Service checks the rows first (friendly messages); the database's own rules (CHECK, VARCHAR length, PRIMARY KEY) are the second net, and the transaction makes sure a failure there also saves nothing. The tests prove the second net by sending bad rows straight to the DAO.
  - `RETURN_GENERATED_KEYS`: asks the database for the new `quiz_id`, needed for each question's `quiz_id` (same idea as `LAST_INSERT_ID()` in the old SQL script).
  - `addBatch()` / `executeBatch()`: sends all questions together instead of one round trip each.
- **Learned:** Before saving anything, the app checks every line of the CSV file and lists all the mistakes with line numbers. If the file is fine, it saves everything in one go, and if anything goes wrong while saving, nothing is saved at all.

## S7-04 · Start screen "Host a class" / "Join a class"; the host screen (21 Dec)
- **Did:**
  - New `gui/StartPanel`: the first screen, two big buttons. **Join a class** → the existing S6 student login (which got a "← Back" button). **Host a class** → the teacher flow.
  - `QuizFrame.hostClass()`: first run asks for a new teacher password twice (`TeacherAccount.setPassword`), later runs ask for it once (`checkPassword`); the typed `char[]` is wiped afterwards. Then `HostServer.start()`, then the host screen. Closing the window while hosting asks first and stops the server.
  - New `api/HostServer`: opens the database (H2 creates its tables here on the first run) and starts the **same** Javalin API as `ApiServerMain` on `0.0.0.0:8080`, inside the app. Port already in use → a clear message. `addresses()` = the LAN IPs (169.254.x.x left out).
  - New `gui/HostPanel`: the IP and port in 48-pt text ("10.69.126.103 : 8080"), other networks' IPs, the database in use (`DBConnection.describe()`, never a password), "N students · M tests", the firewall hint, and buttons **Import class list (CSV)…**, **Import a test (CSV)…** (title, topic, opens, closes, duration + the questions file; the form keeps what was typed after an error), **Stop hosting**. All imports run in the background through `ImportService`.
  - New `util/Firewall.hint()`: on macOS it asks `socketfilterfw --getglobalstate` (no admin needed) and shows the hint only if the firewall is on; on Windows it always shows it.
  - Smoke test with the packaged jar (no `db.properties` → H2) and a temporary data folder: imported 2 students and `docs/oop_quiz.csv`; then over the LAN IP `curl` login → token, quiz list (OPEN) → start worked. 94 tests pass.
- **Why:** FR-30: the teacher hosts a class from the app, without a terminal, MySQL or SQL scripts.
- **Notes:**
  - **One app, two hats:** the same program is the restaurant (Host: kitchen + front door) or a customer (Join). Host runs GUI → Service → DAO → H2 for imports, and the API for students' requests; Join only talks HTTP.
  - Imports on the host screen go straight to the Service (same computer, same app), not over HTTP. A teacher web dashboard over HTTP comes in S9.
  - The password check runs in the background because 600 000 PBKDF2 rounds take about half a second.
- **Learned:** When the app opens I can choose to host or to join. If I host, it asks for my teacher password, starts the server inside the app and shows my IP address in big letters, so students know what to type.

## S7-05 · Installers: jpackage .dmg with Java inside, GitHub Actions for .dmg + .exe, secret check (21 Dec)
- **Did:**
  - New `packaging/build-mac.sh`: `mvn package` (tests run) → secret check → `jpackage --type app-image` (QuizApp.app = `quizapp.jar` + a Java runtime made by jlink, 52 modules) → secret check of the app folder → `jpackage --type dmg`. Local run: `target/installer/QuizApp-2.0.0.dmg`, 65 MB; the app starts from the bundle.
  - New `packaging/build-windows.sh`: the same for Windows (`--type exe`, per-user install so no administrator is needed, Start-menu entry, desktop shortcut, a fixed upgrade UUID).
  - New `packaging/check-no-secrets.sh`: fails if the jar contains `db.properties`, `config.properties`, `teacher.properties`, an H2 database file, keys or `.env`, or a settings file that sets `db.*=` / `teacher.password.hash=`; and if the app folder holds anything but `quizapp.jar` + `QuizApp.cfg`. Tested both ways: the real jar passes; a jar with a dummy `db.properties` added fails.
  - New `packaging/version.sh`: tag `v2.0-beta1` → jpackage version `2.0` (jpackage only accepts numbers).
  - New `.github/workflows/installers.yml`: on a `v2.*` tag, 3 jobs build `QuizApp-<tag>-macos-intel.dmg` (macos-15-intel), `-macos-arm64.dmg` (macos-15) and `-windows.exe` (windows-2025, which has WiX 3.14), then a 4th job creates the GitHub Release (pre-release for tags with "-") and attaches them. Pushes to `v2` that change `packaging/` or the workflow build without releasing, to test it.
- **Why:** FR-33: a teacher downloads one file, double-clicks and has QuizApp, without installing Java or MySQL. And the build happens on GitHub's computers, the same way every time.
- **Notes:**
  - **jpackage = a removal box:** it packs the app *and* the Java it needs into one installer. jlink is the part that copies only the needed pieces of Java.
  - **CI/CD:** "continuous integration / delivery": a robot that builds, tests and ships on every tag. The `.yml` is its recipe; each job runs on a fresh rented computer.
  - **Why two .dmg files:** Java for Intel Macs and for Apple-silicon (M1–M4) Macs is different machine code. My Mac is Intel.
  - **Why no secrets can leak:** `db.properties` is git-ignored, so it is not on GitHub's computers at all; the shade plugin excludes it; the check script stops the build anyway. The build jobs only get `contents: read`; only the release job gets `contents: write`, and its token is created by GitHub for that one run and expires after it. `persist-credentials: false` keeps it out of `.git`.
  - The apps are not signed (that needs a paid Apple / Microsoft certificate): first start on a Mac = right-click → Open; on Windows = More info → Run anyway.
- **Learned:** I can now make a real installer that already has Java inside, so a teacher only has to install one file. GitHub builds the Mac and Windows versions by itself when I push a tag, and a script checks that no password went into them.

## S7-06 · Sprint S7 done: README, roadmap, FR-29 … FR-33 (21 Dec)
- **Did:** README: new section "host a class without MySQL" (install, start screen, host screen, CSV formats, `db.type`, backups, installers); developer notes say `db.type=mysql`. ROADMAP: S7 and FR-29 … FR-33 ☑, S7 decisions noted. The firewall hint now names the Monterey menu path (System Preferences → Security & Privacy) and the macOS 13+ one. Rebuilt `QuizApp-2.0.0.dmg` (94 tests, both secret checks OK).
- **Why:** the sprint-end checklist: documentation and statuses match what was built.
- **Notes:** the GitHub push of S7-05 was refused because my GitHub token has no `workflow` permission (GitHub protects workflow files, because a workflow can run code with the repository's token). The tag `v2.0-beta1` is pushed only after the branch build on GitHub has passed, because tags are never moved.
- **Learned:** At the end of the sprint I updated the README and the roadmap so they describe the new hosting feature. GitHub needs a special permission before it accepts files that tell its robots what to do.

## S10-01 · Answers saved on the server after every tap; a late Submit marks what was saved in time (21 Dec)
- **Did:**
  - New `PUT /api/attempts/{id}/answers` `{"answers":{"12":"B"}}` → `{"saved":1}`: the phone sends **all** its answers so far after every tap. `StudentSessions.saveAnswers()`: own attempt (403), letters A–D for this quiz (400), not submitted (409), and **refused once the time is up** (409, `QuizService.acceptsAnswers()` = deadline + the 30 s grace, server clock).
  - `StudentSessions.start()` (= Start again after a reload) keeps the saved answers; the start JSON now has `savedAnswers`, so the page shows them again. The order and the deadline were already the same on resume (S4 seed = attempt ID, S6 original start time).
  - Submit after the deadline: if answers were saved in time, `QuizService.submitSaved()` marks **those** (not the late request's answers). If nothing was saved (the desktop app never saves), the v1 rule stays: "Time was up … not accepted". `QuizService.submit()` and `submitSaved()` share one private `mark()`.
  - New `AutosaveTest` (7) and `PhoneApiTest` (2, real HTTP like the browser's `fetch`). 103 pass.
- **Why:** FR-42. A locked phone stops running the page's JavaScript, so its automatic Submit can only arrive after the deadline. Without autosave, every answer would be lost; with "accept anything late" the student would get extra time.
- **Notes:**
  - **Idempotent = pressing a lift button twice:** the result is the same as pressing it once. The page sends the *whole* answer list, not "add this one answer", so a request repeated after a network hiccup can't do harm.
  - **The server's deadline is the truth:** the server decides whether an answer is still accepted, with its own clock. A phone whose clock is wrong, or that was asleep, can't gain time.
  - `attempts.compute(...)`: replaces the remembered attempt but copies its saved answers, in one step that is safe when requests arrive at the same time.
  - Saved answers live in server memory like the S6 tokens: lost if the host stops (then the S6 rule applies).
- **Learned:** The phone sends my answers to the server every time I tap one, but only while there is time left. If my phone was locked when the time ran out, the server marks the answers it already had, so I lose nothing but also get no extra time.

## S10-02 · The phone page at `/`: login → test list → test with countdown → result (21 Dec)
- **Did:**
  - New `src/main/resources/web/`: `index.html` (4 screens in one page), `style.css` (mobile first), `app.js` (plain JavaScript, `fetch`, no framework). `ApiServerMain` serves the folder from inside the jar at `/` (`config.staticFiles`, `Cache-Control: no-cache`, `nosniff`); the API keeps working next to it.
  - **Login:** student ID → token, kept in `localStorage`.
  - **List:** each test with a countdown that ticks every second ("Opens in 02:44", "Open · closes in 1:59:44", "Closed", "Done ✓"); Start only when open; the list reloads from the server when a test opens or closes, and every 30 s.
  - **Test:** a sticky timer ("01:59 left", red in the last minute), "2 / 10 answered", "Saved ✓"; big A–D buttons (54 px high); every tap is saved to the server (S10-01), retried every 3 s if the network drops; auto-submit at 0:00; a confirm if questions are unanswered.
  - **Restore:** a reload, a locked phone or a new login continues the same attempt (Start again → same order, same deadline, `savedAnswers`); a reload on the result screen shows the result again; if the first Submit got through but the answer was lost, a second one gets 409 and the page fetches the result instead.
  - `PhoneApiTest` +2: the page, `app.js` and `style.css` are served (HTML with a viewport tag), unknown paths are still 404, and `app.js` never writes text as HTML. 105 pass.
  - **Real browser test** (headless Chrome at iPhone size 390 × 844, driven over the DevTools protocol, two "phones", server on the LAN IP): 21 checks passed, e.g. unknown ID → message; countdowns tick; tap targets ≥ 48 px; no sideways scrolling; reload after deleting the phone's own copy → the 2 answers come back **from the server**, same order, time left only reduced by the elapsed seconds; result after reload; "Done ✓"; a student named `<b>Omar</b>` is shown as text. "Locked phone": answers 2, timer stopped until 40 s after the deadline, taps a 3rd, unlocks → auto-submit marks only the 2 saved in time.
  - Fixed what the screenshots showed: a Start button on a test that hadn't opened (`display: block` beat the `hidden` attribute → `[hidden] { display: none !important }`), and an old error message staying after login. Added a message after a late auto-submit.
- **Why:** FR-41, FR-42, FR-43: a student with only a phone and a browser takes the test, and a reload or lock loses nothing and gains no time.
- **Notes:**
  - **Responsive / mobile first:** the CSS is written for a small phone; a `@media (min-width: 700px)` rule only adds space on bigger screens. `<meta name="viewport">` stops the phone from pretending to be a desktop.
  - **localStorage** = a small notebook the browser keeps per website, even after a reload. The page keeps the token and the attempt there; the **server** keeps the answers and the deadline, which are the truth.
  - **Client vs server time:** the page computes `server time − phone time` once and counts with it. The deadline is always the server's; a phone with a wrong clock only sees a wrong countdown, it can't get more time.
  - `Date.now()` keeps running while the phone is locked (JavaScript timers don't), so on unlock (`visibilitychange`) the page checks the time at once.
  - `textContent` instead of HTML: text from the server is never turned into HTML, so a question containing `<script>` can't run (XSS).
- **Learned:** Students can now open the server's address in their phone's browser and take the test there. The page remembers who is logged in, and the server remembers the answers and the time, so reloading or locking the phone loses nothing.

## S10-03 · Host screen: the phone address in big text (21 Dec)
- **Did:** the host screen now shows, in 40-pt text, the address phones open: `http://10.69.126.103:8080` (`HostServer.phoneUrl()`), and below it "Laptops with the QuizApp app: Join a class → Server IP 10.69.126.103". Other networks of the computer are listed as URLs too. The firewall hint was cut off on the right (Swing's HTML width isn't exact): narrowed so it wraps inside the window. Checked by rendering the host screen to an image. New `HostServerTest` (2). 107 pass.
- **Why:** there's no QR code yet (S8 comes later), so students need an address they can read from across the room and type into the phone's browser.
- **Notes:** `http://` must be typed on most phones: without it, the browser may search the web for "10.69.126.103:8080" instead of opening it. The student page is at `/`, so nothing after the port is needed.
- **Learned:** The teacher's screen now shows the web address in big letters, so students can type it into their phone's browser and get the test page.

## S10-04 · Sprint S10 done: README checklist, roadmap re-tagged, FR-41 … FR-43, tag v2.0-beta2 (21 Dec)
- **Did:** README: new section "students on phones" (teacher, student, reload/lock, the new request) with a 9-step manual checklist for phones on the hotspot; the S5 phone note now points to the page. ROADMAP: S10 ☑ and FR-41 … FR-43 ☑; S10 was built before S8 and S9, so the tags moved (S10 → `v2.0-beta2`, S8 → `v2.0-beta3`, S9 → `v2.0-rc1`, S11 → `v2.0`; names unchanged); S8's QR code now opens the S10 page instead of a separate welcome page; S10 decisions and limits noted. Tag `v2.0-beta2` (the S7 workflow builds its installers).
- **Why:** the sprint-end checklist.
- **Notes:** limit: with the built-in H2 database the teacher can't see the class's results yet (no SQL tool, no dashboard): that is S9. Students see their own result on the phone.
- **Learned:** I finished the phone sprint, wrote a checklist for testing it with real phones, and moved the later sprints' version numbers because I did this sprint earlier than planned.

## S8-01 · Classes find each other on the network: UDP broadcast + "Join a class" list (21 Dec)
- **Did:**
  - New package `net/`: `DiscoveryMessage` (record `{"app":"QuizApp","className":"…","ip":"…","port":8080}`, `toBytes()`, `parse()` that ignores anything that isn't a valid QuizApp announcement: other app, IP that isn't a plain IPv4 address, port outside 1–65535, not JSON, over 512 bytes; names lose control characters and are cut to 60), `ClassAnnouncer` (host: every 2 s, on every network of the computer, sends the message with **its IP on that network** to that network's broadcast address, UDP port **8081**), `ClassFinder` (student: listens on 8081, keeps what it heard, forgets a class after 6 s of silence).
  - `HostServer` starts the announcer with the server and stops it with "Stop hosting". Class name: saved in `~/QuizApp/host.properties` (`dao/HostSettingsDAO`), default "Class of <user name>", editable on the host screen (**Rename**; the next broadcast, within 2 s, uses it).
  - **Join a class** (`LoginPanel` rewritten): "Classes on this network" list, refreshed every second; choosing a class fills the Server IP, a double-click jumps to the student ID. Typing the IP still works ("Or enter the Server IP"). If port 8081 can't be opened, it says so and the manual box remains.
  - New `DiscoveryTest` (4): exact JSON, round trip, 7 kinds of bad packets ignored, name clean-up, and a real UDP round trip on 127.0.0.1 (heard → renamed → forgotten after the host stops). Checked with real broadcasts on my hotspot: the finder heard `Broadcast check` at 10.69.126.103. 111 pass.
- **Why:** FR-34, FR-35: students shouldn't have to type an IP address.
- **Notes:**
  - **TCP vs UDP:** TCP (HTTP) is a phone call: a connection, everything arrives in order or you hear about it. UDP is shouting a short message into the room: no connection, it may get lost, but you can shout to *everyone* at once. Losing one shout doesn't matter because the next comes 2 s later.
  - **Broadcast address:** on a network 10.69.126.0–255, sending to 10.69.126.255 reaches every device on that network. Routers don't pass it on, so the announcement never leaves the classroom network.
  - **Never trust a packet:** anyone on the Wi-Fi can send UDP to 8081, so the finder checks every field and only shows what looks right. The worst a fake packet can do is add a wrong entry to the list; logging in still needs a real server and a real student ID.
  - The ip inside the message is used (not the sender's address), so a host on two networks announces the right IP on each.
- **Learned:** The teacher's computer now calls out "a class is here" to the whole network every 2 seconds. A student's app listens for that and shows the class in a list, so the student can just pick it instead of typing an IP address.

## S8-02 · QR code on the host screen (ZXing) (21 Dec)
- **Did:** `pom.xml`: ZXing `core` 3.6.0 (only the QR maths: no camera or web parts). New `net/QrCode.image(text, size)`: encodes the phone address (`http://10.69.126.103:8080`) with error correction level M and a 2-module white border, and draws it as a black-and-white `BufferedImage`. The host screen shows it (200 × 200 px) on the right, with "Phones: scan with the camera". New `QrCodeTest`: the picture is read back with ZXing's own reader and gives exactly the URL. Checked the host screen by rendering it to an image. 112 pass; the jar still passes the secret check.
- **Why:** FR-36: a phone opens the student page by pointing the camera at the screen or projector, without typing.
- **Notes:**
  - **A QR code is the text as a grid of black and white squares.** The three big squares in the corners tell the camera where the code is and which way up it is; the rest is the text plus extra "repair" data.
  - **Error correction M:** about 15 % of the squares can be unreadable (glare, a finger, a low-quality projector) and the camera can still rebuild the text.
  - The QR code holds only the address of the page. Logging in still needs a student ID, so a photo of the QR code shared outside the room is useless without the classroom Wi-Fi.
- **Learned:** The teacher's screen now shows a QR code. Students point their phone camera at it and the test page opens, so nobody has to type the address.

## S8-03 · Sprint S8 done: README (join without an IP, UDP firewall), roadmap, FR-34 … FR-36, tag v2.0-beta3 (21 Dec)
- **Did:** README: new section "join without an IP" (class list, QR code, class name, the broadcast message, firewall for UDP 8081 and Wi-Fi "client isolation"). ROADMAP: S8 and FR-34 … FR-36 ☑, S8 decisions. Tag `v2.0-beta3`.
- **Why:** the sprint-end checklist.
- **Notes:** some school Wi-Fi networks stop devices from talking to each other ("client isolation"): then neither the broadcast nor the test itself works there; a phone hotspot or the teacher's own router is needed (same as v1).
- **Learned:** I finished the sprint where students can find the class without typing an IP: from a list on laptops or with a QR code on phones. I also wrote down what to do when a firewall or the Wi-Fi blocks it.

## S9-01 · Teacher API: login cookie, results + CSV, tests, class list, reset (21 Dec)
- **Did:**
  - New `service/TeacherSessions`: `login(password, device)` checks the S7 teacher password (`TeacherAccount`) and gives a random token, valid 8 h; `check(token)`; `logout`. **5 wrong passwords from one device within 5 minutes lock that device for 5 minutes** (new `QuizException.Kind.TOO_MANY` → HTTP 429); counted per IP, so a student can't lock the teacher out. No password set yet → "set it in the app" (409).
  - New `service/TeacherService` (the rules): tests with counts; create (same checks as S7 import); edit title/topic/window/duration (always allowed, checked); **replace questions only before anyone started** (409 otherwise, because existing results would no longer match); delete (cascade); results per test; CSV export; reset an attempt (delete the row → the student may start again); class list: list, import CSV, add one (S7 rules, duplicate → 409), remove (with their attempts, one transaction).
  - DAOs: `QuizDAO.findSummaries()` (one query with sub-selects for questions / started / submitted), `update`, `delete`, `replaceQuestions` (transaction), `countAttempts`; `AttemptDAO.findResults()` (JOIN students), `delete`; `StudentDAO.findAll`, `insert`, `delete` (attempts first, then the student, one transaction). Models `QuizSummary`, `ResultRow`.
  - New `api/TeacherApi`, `/api/teacher/*`: `login`, `logout`, `me`, `quizzes` (GET/POST), `quizzes/{id}` (PUT/DELETE), `quizzes/{id}/questions` (PUT), `quizzes/{id}/results` and `results.csv`, `attempts/{id}` (DELETE), `students` (GET/POST), `students/import`, `students/{id}` (DELETE). A `before` handler checks the cookie on every request, and the `X-QuizApp: 1` header on every change.
  - Tests: `TeacherSessionsTest` (4), `TeacherServiceTest` (8, on H2 with real DAOs), `TeacherApiTest` (3, real HTTP). 127 pass.
- **Why:** FR-37 … FR-40: the teacher manages everything without SQL, also with the built-in H2 database.
- **Notes:**
  - **Cookie vs token header:** the student page keeps its token in JavaScript (localStorage). The teacher's token is an **HttpOnly cookie**: the browser sends it by itself and JavaScript can't read it, so even an injected script couldn't steal the teacher's login.
  - **CSRF (cross-site request forgery):** a cookie is sent automatically, so another website could try to make the teacher's browser send `DELETE /api/teacher/quizzes/3`. Two locks: `SameSite=Strict` (the browser doesn't send the cookie from other sites) and the custom `X-QuizApp` header (other sites can't add it).
  - **CSV injection:** a name like `=HYPERLINK(...)` would run as a formula in Excel; cells starting with `= + - @` get a leading `'`. The file starts with a BOM so Excel reads ü and é correctly.
  - **Limit:** plain HTTP: on the classroom network the password could be read by someone sniffing the Wi-Fi. HTTPS would need a certificate; use the dashboard on the host computer (`localhost`) when in doubt.
- **Learned:** The server now has teacher-only pages behind a password. After logging in, the browser keeps a secret cookie that scripts can't read, and with it the teacher can see results, change tests and manage the class list.

## S9-02 · The teacher dashboard page `/teacher` + "Open teacher dashboard" (21 Dec)
- **Did:**
  - New `web/teacher/` (`index.html`, `teacher.css`, `teacher.js`; shares `/style.css` with the phone page; absolute links so `/teacher` and `/teacher/` both work). Login with the teacher password → three tabs:
    - **Results:** choose a test → table (student ID, name, score, %, "Submitted 14:41" / "Writing… (started 14:41)"), "2 started · 1 submitted · class average 0%", refreshed every 10 s, **Export CSV**, **Reset** per row (asks first).
    - **Tests:** table (title, topic, window, minutes, questions, started / submitted) with **Edit** (fills the form), **New questions…** (CSV, refused once someone started), **Delete** (asks first, says how many results go too); form "New test" with date-time pickers and the questions CSV.
    - **Class:** add a student, import a class CSV, **Remove** (asks first).
  - Host screen: **Open teacher dashboard** opens `http://localhost:8080/teacher/` in the normal browser.
  - `PhoneApiTest`: the dashboard files are served and contain no HTML-writing code. 127 pass.
  - **Real browser test** (headless Chrome, 1200 px and phone size, server on the LAN IP): 18 checks passed: wrong password → message; the cookie is invisible to `document.cookie` (HttpOnly); class CSV with `"Khan, Omar"` imported; add / remove a student; test created from the form + CSV (10 questions); edited (25 minutes); a student submits and another starts over the API → both rows with the right status; CSV export with the quoted name; reset; delete; fits a phone; after logout the API says 401.
  - Bug found by that test and fixed: a **wrong password showed no message**, because the page hid every 401 (meant for "session expired → login screen"). Now only the session-expired case is silent.
- **Why:** FR-37 … FR-40 in a browser: on the host computer or any device on the class network.
- **Notes:** a `<input type="datetime-local">` gives `2026-12-22T09:00`; the page swaps the `T` for a space, the format the server's checks expect. `FileReader` reads the chosen CSV file in the browser, and the text is sent as JSON (no file upload format needed).
- **Learned:** The teacher can now open a web page, log in, and see every student's result, export them, fix tests and manage the class, without SQL. Testing it in a real browser found a bug where a wrong password showed no message.

## S9-03 · Sprint S9 done: README dashboard section, roadmap, FR-37 … FR-40, tag v2.0-rc1 (21 Dec)
- **Did:** README: "teacher web dashboard" (open, results, tests, class, safety, API). ROADMAP: S9 and FR-37 … FR-40 ☑, S9 decisions and the plain-HTTP limit. Tag `v2.0-rc1`.
- **Why:** the sprint-end checklist.
- **Notes:** this answers "where can I see the results?" for H2: the Results tab (or Export CSV).
- **Learned:** I finished the teacher dashboard, so the teacher can now see and export results from the browser, also with the built-in database.

## S11-01 · Live monitor on the server: events, heartbeats, snapshot and the /ws/teacher WebSocket (21 Dec)
- **Did:**
  - New `service/LiveMonitor` + `LiveEvent`: `StudentSessions` now tells it about `loggedIn`, `started` (with the deadline), `answered` (phone autosave count), `submitted` (score) and "seen" on **every** request with a token. A sweep every 5 s marks a writing student `disconnected` after **30 s** of silence (once), and `reconnected` when the next request arrives. Events go to every subscriber; one broken subscriber can't stop the others.
  - Heartbeats: `POST /api/heartbeat` (token needed). The phone page sends one every 10 s during a test (and at once when the phone is unlocked); the desktop app every 10 s from the quiz timer, on a background thread.
  - `TeacherService.live(quizId)` → the **snapshot**: every student of the class list with a status (rules in order: SUBMITTED → TIME_UP → DISCONNECTED → WRITING → LOGGED_IN → NOT_STARTED), attempt, deadline, answered, score. `GET /api/teacher/quizzes/{id}/live`.
  - **WebSocket `/ws/teacher`**: on connect it checks the **Origin** (same site only → 4403) and the **teacher cookie** (→ 4401); then every `LiveEvent` is pushed as JSON (empty fields left out), the login is re-checked before each message, automatic pings every 15 s keep it open.
  - **Bug found and fixed:** the first Start used the server time with fractions of a second (…43.6) for the deadline, but the database stores `started_at` rounded (…44), so a resume or the Live page got a deadline 1 s later. `QuizService.startQuiz` now reads the stored start time back after creating the attempt.
  - Tests: `LiveMonitorTest` (5: event order, disconnect after 30 s only once, reconnect, nothing after submit, a broken listener; the status rules), `TeacherApiTest` +2 (socket refused without cookie / from another origin; a real socket receives `loggedIn` and `started`, and the snapshot agrees, same deadline). 134 pass.
- **Why:** FR-44: the teacher sees each student's status live, without reloading.
- **Notes:**
  - **Polling vs pushing:** the S9 Results tab *asks* every 10 s ("anything new?"), like refreshing your email. A **WebSocket** is a connection that stays open, so the server *tells* the page the moment something happens, like a phone call that stays on.
  - **Why a heartbeat:** HTTP has no "connected" state: between requests the server can't tell a student who is thinking from one whose battery died. A small request every 10 s means: 30 s of silence = really gone.
  - **Why Origin is checked:** a browser sends cookies with a WebSocket too, and WebSockets aren't protected by the usual same-site rules, so another website could otherwise open one in the teacher's browser ("cross-site WebSocket hijacking").
- **Learned:** The server now keeps track of who is logged in, writing, gone quiet or finished, and pushes every change straight to the teacher's page over a connection that stays open. Students' pages say "still here" every 10 seconds so the server can tell when someone disconnects.

## S11-02 · The Live tab: pushed updates, ticking time left, automatic reconnect (21 Dec)
- **Did:**
  - Dashboard: new **Live** tab: choose a test → "● Live", counters ("1 writing · 1 disconnected · 0 submitted · 0 time up · 0 logged in · 1 not started") and one row per student of the class: status (Not started / Logged in / Writing / Disconnected / Time up / Submitted, in colour + words), time left (counted every second from the server's deadline), answered (phone autosave), score.
  - It opens `ws://<host>/ws/teacher`; **on every (re)connect it first loads the snapshot**, then applies each pushed event to its row. If the connection drops: "Connection lost · reconnecting in 1 s…", then 2, 4, 8, 10, 10 … s (backoff), and the snapshot again, so events missed while it was down don't matter. A 4401 close (teacher login ran out) goes to the login screen. Closing the tab stops it.
  - **Real browser test** (headless Chrome, server on the LAN IP, 3 students acting over HTTP like phones): 12 checks passed: S101 log in → "Logged in" and start → "Writing 20:00", without any reload; time left ticks; S102's 2 autosaved answers appear; **S102 silent 36 s → "Disconnected"** while S101 (heartbeats) stays "Writing"; S102's heartbeat → "Writing"; **the teacher's socket is closed, S101 submits meanwhile → after the automatic reconnect the row shows "Submitted 0 / 10"**; counters right.
  - Fixed after that test: the counter line used the long status label ("0 time up · not submitted"); counters now have their own short words. Time left may show 20:01 at the very start (server time is sent in whole seconds; ±1 s).
- **Why:** FR-44 (status live) and FR-45 (the live view recovers after a dropped connection).
- **Notes:**
  - **Snapshot + events** is the standard way to keep two copies of the state in sync: a full copy when (re)connecting, small changes afterwards. Missing an event is never a problem because the next snapshot repairs it.
  - **Exponential backoff:** when the server is gone, retrying every 100 ms from 30 laptops would only add load; doubling the wait (up to 10 s) is gentle and still quick.
  - The page uses `location.host`, so the same code works on `localhost` and on the LAN IP.
- **Learned:** The teacher's Live page shows every student's status and time left, and it changes by itself the moment a student does something. If the connection breaks, it reconnects on its own and reloads everything, so nothing is missed.

## S11-03 · Sprint S11 done: README for v2, FRD, roadmap, retro, tag v2.0 (21 Dec)
- **Did:** README rewritten for v2 as one guide (install, host, students, dashboard, database, network table, security, full API, develop/test/build, manual checklist, known limits). New `docs/FRD_V2.md`: FR-21 … FR-45, all ☑, each with the test or check that proves it. ROADMAP: S11 and FR-44, FR-45 ☑, S11 decisions, "v2 complete". Tag `v2.0` (a full release, not a pre-release).
- **Why:** the final sprint-end checklist of the roadmap.
- **Learned:** v2 is finished: the requirements document lists every feature and which test proves it, and the README explains the whole app in one place.

## Retro · v2 (S5 → S11, 21 Dec)
- **What v2 became:** one installer; the teacher clicks Host a class; students join from a class list, a QR code or a phone browser; the server marks everything; the teacher manages tests, results and the class in a dashboard and watches the class live. 7 sprints, 30 commits since v1.2, 134 JUnit tests, tags `v2.0-alpha1` … `v2.0`.
- **What worked well:**
  - **The layers paid off again and again:** the GUI didn't change when it moved from DAOs to HTTP (S6); the DAOs didn't change when MySQL became H2 (S7); the phone page, the dashboard and the Live page are just new "waiters" in front of the same Service.
  - **"The server is the truth"** (deadline, marking, saved answers) made the hard cases simple: a reload, a locked phone or a wrong phone clock can't give extra time.
  - **Testing in a real browser** found bugs no unit test had: a Start button on an unopened test (CSS), a wrong teacher password that showed no message, a 1-second deadline difference (database rounding), and two unclear labels.
- **What was hard:** time (client vs server clocks, rounding, locked phones), security details that are easy to miss (HttpOnly cookies, CSRF, WebSocket origin, CSV formulas, per-device lockout), and CI (a GitHub token without `workflow` permission; Intel vs Apple-silicon installers).
- **If I continued:** save in-progress answers and sessions in the database (survive a host restart); HTTPS with a local certificate; signed installers; teacher accounts for more than one teacher; accessibility review with a screen reader; a question bank with images.
- **Learned:** _(write in my own words: the three most important things v2 taught me)_

# v3 (branch v3, from v2.0)

## S12-00 · Isolate v3's data (22 Dec)
- **Did:** CLAUDE.md "v3 rules". Database renamed `quizapp_v2` → `quizapp_v3` in `schema.sql`, `seed.sql`, `results.sql`, the three `sql/tests/*.sql`, `db.properties.example` and (git-ignored) `db.properties`. `AppPaths` default data folder `~/QuizApp` → `~/QuizApp-v3` (comments and README updated). Installer scripts: name "QuizApp v3", Mac bundle id `com.quizapp.QuizAppV3`, a new Windows upgrade UUID, default version 3.0.0. Created `quizapp_v3` from `schema.sql` + `seed.sql`: 70 students, 4 quizzes, 15 questions, 0 attempts. Row counts and `CHECKSUM TABLE` of all tables in `quizapp` and `quizapp_v2` identical before and after. `lan_setup.sql` marked "v1 only" (points at `quizapp`), not run; `'student'@'%'` has no rights on `quizapp_v3` (README says so too).
- **Why:** v2 and v3 must be able to live on the same laptop. Separate database, data folder (H2 file + teacher password) and app identity mean v3 can never overwrite v2's data or uninstall the v2 app. Windows decides "this is an upgrade" from the upgrade UUID, so v3 needs its own.
- **Notes:** `schema.sql` starts with `DROP TABLE IF EXISTS`, but after `USE quizapp_v3`, so it only drops tables in v3's own database. Students reach the data through the API since v2, so no MySQL student account is needed.
- **Learned:** each version gets its own database, its own folder and its own app name, so running v3 can never break v2.

## docs · v3 roadmap (22 Dec)
- **Did:** new `docs/ROADMAP_V3.md`: sprint S12 "Exam integrity + difficulty tracking" → tag `v3.0`, FR-46 … FR-52 with MoSCoW. README: "v3 in progress" note at the top.
- **Why:** plan before code: the FR-IDs give every S12 step something to point to, and the README tells readers that v3 is not finished.
- **Notes:** S12-00b (carry S4-05 "no time limit" from `main`) was not needed: `git merge-base --is-ancestor 453ddf5 v3` says the commit is already in v3's history (v2 was made from `main` after S4-05). The cherry-pick only conflicted in README/LEARNING_LOG, so it was aborted. The desktop app, phone page (`app.js`) and dashboard (`teacher.js`) already show "no limit".
- **Learned:** a cherry-pick copies a commit; if the branch already has that commit, there is nothing to copy.

# Sprint S12 · Exam integrity + difficulty tracking → v3.0

## S12-01 · Focus events on the server: table, rules, endpoint, live event (22 Dec)
- **Did:** new table `focus_events` (attempt_id, left_at, back_at, seconds_away; `ON DELETE CASCADE`) in `schema.sql`, `H2Schema` and a new non-destructive `sql/migrations/v3_s12.sql` (run on `quizapp_v3`). Model `FocusEvent`, `FocusSummary`; DAO `FocusEventDAO` (insert, `COUNT`/`SUM` summary per attempt, `JOIN attempts` to list a quiz's events). Service: `FocusRules` (the one threshold `MAX_IGNORED_MS = 2000`, device times → server time, cut at the deadline) and `StudentSessions.recordFocusEvent` (own attempt only, ignored after submit). `QuizService.serverNow()`. API `POST /api/attempts/{id}/focus-events` → `{"recorded": true|false}`. `LiveMonitor` pushes a new `focus` event with the attempt's count and total seconds. Tests: `FocusEventTest` (8) + an HTTP test in `PhoneApiTest`.
- **Why:** students may leave the test, but each time away of more than 2 s becomes a flag ("suspected cheating") for the teacher. The rules live in the Service; the API only passes the request on.
- **Notes:**
  - The device's clock can be wrong, so only DIFFERENCES between its times are used. "Came back 3 s before sending, away 20 s" is placed on the server's clock: back = server now − 3 s, left = back − 20 s.
  - Time after the deadline doesn't count. A start time before the attempt could have begun (e.g. `leftAt = 0`) is moved to the earliest possible start.
  - The check and the insert happen inside `synchronized (state)`, the same lock Submit uses, so a flag can't slip in after the attempt was submitted.
  - A changed client could simply not report. A flag is evidence, not proof, and no flag doesn't prove anything either.
- **Learned:** when the student comes back, the device says "I was away from … to …". The server keeps it only if it was more than 2 seconds, puts it on its own clock and tells the teacher's Live page.

## S12-02 · Focus listeners: desktop full screen + phone page (22 Dec)
- **Did:**
  - **Desktop:** new `gui/FocusWatcher` (a `WindowFocusListener` + `WindowStateListener` for minimise/restore). `QuizFrame` opens the test full screen (`GraphicsDevice.setFullScreenWindow`, or maximised if not supported) and leaves full screen after submit. Reports go out on one background thread (`focus-events`), and `QuestionPanel` shows "Leaving the test is recorded." for 6 s. `ApiClient.sendFocusEvent`.
  - **Phone (`app.js`):** `visibilitychange` (hidden → note the time, visible → report) and `pagehide`. The existing visible-again code (timer, autosave, heartbeat) stays. The pending time away is kept in localStorage as `quizapp.away.<attemptId>`.
  - **Tests:** an `ApiClientTest` for the desktop report. `PhoneApiTest` and `ApiClientTest` now use the in-memory fake for flags.
- **Why:** to notice leaving the test on both kinds of device, without blocking anything. Each device only reports; the server decides (2-second threshold, own clock).
- **Notes:**
  - **Focus moved to our own dialog** (e.g. "Submit quiz?"): `getOppositeWindow()` is not null, so it isn't counted as leaving.
  - **Time ran out while away:** `focusWatcher.stop()` (desktop) or `await reportAway()` (phone) reports it just BEFORE the submit, because the server ignores reports after a submit. The desktop waits for the background thread (an empty task queued last finishes last); the phone chains its reports as promises.
  - **Phone page closed while away:** the time stays in localStorage and is reported when the test is opened again.
  - **Not covered:** the student leaves from inside our own dialog, or never opens the test again. A changed app or page could also simply not report.
- **Learned:** the desktop app and the phone page notice "left" and "back" in their own way, but both send the same request to the server, and the server decides what counts.

## S12-03 · Teacher side of the flags: Live badge, results, CSV (22 Dec)
- **Did:**
  - **Service:** `TeacherService.focusEvents(quizId)` groups a test's flags by attempt. The Live snapshot's `LiveRow` now has `flags` and `awaySeconds`.
  - **CSV:** three new columns: `suspected_cheating_flags`, `seconds_away`, `times_away` (`10:12:05-10:12:40 (35 s); …`).
  - **API:** `/results` now has `flags`, `awaySeconds` and `timesAway` per attempt.
  - **Dashboard:** a new Integrity column with a red "⚠ Suspected cheating (N times, total Xs)" badge. On the Live tab it updates live from the `focus` WebSocket event. In Results the badge is a button that opens a row with each time away.
  - **Tests:** an H2 test with the real `FocusEventDAO` (results, CSV, Live, and reset deleting the flags through `ON DELETE CASCADE`).
- **Why:** the teacher decides, so the teacher must see the evidence: live while the class writes, and afterwards in the results and the spreadsheet.
- **Notes:**
  - The word "suspected" is used everywhere, plus a legend line: a flag is evidence, not proof.
  - A reset attempt starts again with 0 flags: the Live page clears the badge when a `started` event brings a new attempt id.
  - The badge text uses `textContent`, like the rest of the page (no HTML from data).
- **Learned:** the flags are stored once, and the Live page, the results table and the CSV all read the same rows. Live gets a push event so it doesn't have to ask again.

## S12-04 · Question difficulty (22 Dec)
- **Did:**
  - **Table `answers`:** attempt_id, question_id, chosen_option, is_correct; primary key (attempt_id, question_id); `ON DELETE CASCADE`. Added to `schema.sql`, `H2Schema` and the migration (run on `quizapp_v3`).
  - **Saving:** `AttemptDAO.submit(…, List<GivenAnswer>)` saves the score and every answer in ONE transaction (`addBatch`/`executeBatch`). `QuizRules.givenAnswers` turns the screen letters back into original letters plus right or wrong.
  - **Counting:** `AnswerDAO.statsByQuestion` does it in SQL: `LEFT JOIN` + `GROUP BY` + `COUNT` + `SUM(CASE …)`.
  - **Rules:** `DifficultyRules` gives % correct (rounded down) and the label: Easy ≥ 80, Medium 50–79, Hard < 50, sorted hardest first.
  - **Endpoints:** `TeacherService.difficulty` / `difficultyCsv` behind `GET /api/teacher/quizzes/{id}/difficulty` and `/difficulty.csv` (a second file).
  - **Dashboard:** a "Question difficulty" table in the Results tab, with Hard rows highlighted ("⚠ Hard": colour plus word). Open ⚠ lists now stay open through the 10-second refresh.
  - **`sql/results.sql`:** two new queries for MySQL.
  - **Tests:** `DifficultyTest` (3) and an H2 test with 5 students × 3 questions.
- **Why:** before v3 only the score was stored, not WHICH answers were given, so per-question statistics were impossible. Now each answer is stored, the database counts and the Service decides the labels.
- **Notes:**
  - The answers are stored in ORIGINAL letters because every student sees the options in a different order.
  - Unanswered questions get no row, so % correct is out of the students who answered that question.
  - Only attempts submitted from v3 on have answers.
  - `LEFT JOIN` keeps questions nobody answered yet: COUNT gives 0, the page shows "No answers yet", and they go last.
- **Learned:** GROUP BY makes one group per question, and COUNT/SUM count inside each group. The database does the counting, Java decides Easy/Medium/Hard.

## S12-05 · Sprint S12 done: FRD, roadmap, README, tag v3.0 (22 Dec)
- **Did:**
  - New `docs/FRD_V3.md`: FR-46 … FR-53 with status and the test that proves each.
  - `ROADMAP_V3.md`: S12 ☑, what was built, FR table updated. FR-48 (one device) moved to a later sprint, because it wasn't in the S12 request.
  - README: title v3, a new section 5a (flags, difficulty, the limitation "flag, don't lock" + Safe Exam Browser, the migration), new API rows, known limits.
  - A new end-to-end `TeacherApiTest` (student HTTP → H2 → teacher JSON, CSV and WebSocket).
  - Tag `v3.0`.
- **Why:** the sprint-end checklist.
- **Learned:** v3.0 adds two things on top of v2: flags when students leave the test (the teacher decides what they mean) and per-question difficulty from the stored answers.

## Retro · S12 (22 Dec)
- **Went well:** the layers again. The focus feature is one new Service rule (`FocusRules`) with two small "waiters" (desktop, phone) in front and three views (Live, results, CSV) behind it. The 2-second threshold lives in one place.
- **Was hard:** clocks again (device time vs server time: only differences are trusted), and the order "report the time away BEFORE the submit". Tests first failed because a fake student "left" before the attempt had even started. The rule was right; the test data was impossible.
- **Next:** FR-48 (one device per attempt), difficulty per topic, and a real-device check of full screen on Windows.

# Sprint S13 · Host screen redesign

## S13-01 · New look for "Hosting your class" (22 Dec)
- **Did:**
  - **Layout:** a grey page with two white rounded cards: the phone address with "Copy link" and the laptop Server IP on the left, the QR code on the right. The header has the title, a green "● Hosting" line and the class name on the right.
  - **Footer:** a quiet status line (students · tests · database); the firewall tip shrunk to a one-line amber banner, with the full steps behind "Students can't connect?".
  - **Buttons:** "Open teacher dashboard" is the one filled (blue) button; "Stop hosting" is red and alone on the right.
  - **`Style`:** new shared helpers (`card`, `primary`, `button`, `caption`, colours).
  - **Window:** title "QuizApp v3", and it grows to 940×620 while hosting.
  - **Tests:** `HostPanelTest`. I checked the panel by rendering it to a PNG at 940×620 and 820×520.
- **Why:** the old screen was one column of equal text: the address, the IP and a long orange warning all competed, and every button looked the same. Now the eye goes to the address/QR first and to the main button next.
- **Notes:**
  - `"FlatLaf.style"` is FlatLaf's per-component styling (like a tiny CSS): `arc` = rounded corners.
  - BoxLayout stretches a panel that has no maximum size, so the address row overrides `getMaximumSize()` to stay as big as its contents. The first try fixed the size before the address was set, which cut it to "http://1", and only the PNG check showed it.
  - Behaviour is unchanged: same buttons, same imports, same server.
- **Learned:** good UI is mostly about order: one big thing to look at, one main button, and the rest quieter. Swing can do it with a few colours, spacing and rounded panels.

## S13-02 · Installers and GitHub Release for v3 tags (23 Dec)
- **Did:**
  - `.github/workflows/installers.yml`: runs for `v3.*` tags as well as `v2.*`, and for packaging changes on branch `v3`; the release job also accepts `refs/tags/v3.`.
  - `packaging/check-no-secrets.sh`: also allows the launcher file `QuizApp v3.cfg`.
- **Why:** the workflow listened only for v2, so tag `v3.0` built nothing. The secrets check knew only the old name `QuizApp.cfg`, so it stopped every v3 build.
- **Notes:**
  - A branch push only builds; a tag push builds and then creates the Release.
  - jpackage names the launcher settings file after the app: "QuizApp v3" gives `QuizApp v3.cfg`. Any other unexpected file still fails the check.
- **Learned:** a workflow runs only for the branches and tags it lists. Renaming the app can break a script that expects the old name, so try the build before tagging.

## S13-03 · README: releases for v3 tags (23 Dec)
- **Did:** the "Release" line in `README.md` now says a `v2.*` or `v3.*` tag builds the installers.
- **Why:** S13-02 changed the workflow, so the README was out of date.
- **Learned:** when a build rule changes, the document that explains it must change too.

## S13-04 · README: test count and Mac installer name (23 Dec)
- **Did:** `README.md` now says 151 JUnit tests (was 134) and `QuizApp v3-3.0.0.dmg` (was `QuizApp-2.0.0.dmg`).
- **Why:** both lines were left over from v2.
- **Learned:** numbers and file names in a README go out of date quietly, so check them against a real test run and build.

## S13-05 · New README for v3 (23 Dec)
- **Did:** rewrote `README.md` around v3: what's new, install, teacher and student steps, dashboard, flags, difficulty, a problems table, a layer diagram with one traced request, then API and developer notes. The long API tables and the manual checklist fold open.
- **Why:** the old one was the v2 README with v3 parts added in between (section 5a came after 7, and the download line still said v2.0).
- **Notes:** the facts come from the old README, `docs/FRD_V3.md` and the button names in `HostPanel`.
- **Learned:** a README starts with what the reader wants to do (install, host, join); technical details come later.

## S13-06 · Screenshots in the README (23 Dec)
- **Did:** five pictures in `docs/images/`: host screen, test on a phone, Live, Results with the times away, question difficulty. Each has a text description (alt text).
- **Why:** a picture shows what the app does faster than a paragraph.
- **Notes:**
  - The real v3 pages and host panel ran on a temporary H2 database with 10 invented students; `~/QuizApp-v3` was not used.
  - On the host screen, the IP address, QR code and folder path are examples, so nothing private is published.
- **Learned:** screenshots in a public project need invented data: names, IP addresses and folder paths can be private too.

## S14-01 · API: load a test's questions (23 Dec)
- **Did:**
  - `TeacherService.questions(quizId)`: 404 if the test doesn't exist, otherwise the questions from the existing `QuestionDAO`.
  - `GET /api/teacher/quizzes/{id}/questions`: a list of `questionText`, `optionA` … `optionD`, `correctOption`.
  - `TeacherApiTest`: 401 without login, 404, the order, a round trip with a comma, quotes and a line break, and 409 after a student has started.
- **Why:** the question editor (S14-03) must show the saved questions before the teacher can change them.
- **Notes:**
  - The JSON names are camelCase like the rest of the API; the database columns are `question_text`, `option_a`, `correct_option`.
  - The answer contains the correct options. The `before("/api/teacher/*")` check runs first, so a student can't read it.
- **Learned:** _(to write in my own words)_

## S14-02 · Type questions in the New test form (23 Dec)
- **Did:**
  - `web/teacher`: the New test form has a Questions part with "Type questions" (default) or "Import CSV".
  - Each typed question has its text, options A–D, the correct option and "Remove"; "+ Add question" adds an empty one.
  - On "Create test", `teacher.js` builds CSV text (`editorCsv`) and sends it in the same `csv` field as before.
  - Typed questions that aren't saved are only thrown away after a confirmation.
- **Why:** a teacher can make a short test without opening Excel. No server code changed: `ImportService` checks typed and imported questions with the same rules.
- **Notes:**
  - `csvCell` puts text with a comma, a quote or a line break in quotes and doubles quotes inside it: `He said "hi"` becomes `"He said ""hi"""`. `CsvParser` does the reverse.
  - Error messages name the CSV line, so each question shows its line: question 1 is line 2, because line 1 is the header.
  - A row with nothing in it is skipped by the server, like an empty row in a file.
- **Learned:** _(to write in my own words)_

## S14-03 · "Edit questions" on the Tests tab (23 Dec)
- **Did:**
  - "New questions…" is now "Edit questions": it loads the saved questions into the same editor, and "Save questions" sends them all to `PUT …/questions`.
  - "Import CSV" still works there; it asks before replacing the questions with a file.
  - If a student has already started, the page shows the server's message unchanged and keeps what was typed.
- **Why:** fixing one typo used to mean importing the whole file again.
- **Notes:**
  - `PUT` replaces the whole list, so removing, adding and changing questions are all the same request.
  - The page doesn't decide whether editing is allowed. A student could start while the teacher types, so only the server's check at save time counts.
  - The details part is a `<fieldset>` that is hidden and disabled. Without "disabled", its empty required fields would block the form.
  - I checked S14-02 and S14-03 in headless Chrome on a temporary H2 database; `~/QuizApp-v3` and MySQL were not used.
- **Learned:** _(to write in my own words)_

## S14-04 · Sprint S14 done: FRD, README, roadmap (23 Dec)
- **Did:** FR-54 and FR-55 in `docs/FRD_V3.md`; README (Tests tab, API table, 152 tests, checklist step 8); S14 in `docs/ROADMAP_V3.md`.
- **Why:** the documents must describe what the app does now.
- **Notes:** no tag yet: a `v3.*` tag also publishes a GitHub Release, so the browser check comes first.
- **Learned:** _(to write in my own words)_

## S15-01 · New name and logo in the app: LANtern (23 Dec)
- **Did:**
  - Desktop app: new name in all titles and messages; `gui/Logo.java` loads the logo for the start screen, the login screen, the window and the Dock.
  - Phone page and dashboard: `logo.svg` and `name.svg` in the header, `favicon.svg` in the browser tab, header in the logo's night colour.
  - `PhoneApiTest` checks that the server sends the three pictures.
- **Why:** LAN (the class network) + lantern (a light that needs no internet). The logo is a question mark whose dot is a lantern.
- **Notes:**
  - An SVG is a drawing made of shapes, so it stays sharp at any size. Swing can't show SVG by itself, so it gets PNG files.
  - The 16 and 32 pixel icons are a simpler drawing, because the big logo would be unreadable at that size.
  - Not renamed on purpose: `quizapp_v3`, `~/QuizApp-v3`, `com.quizapp`, `X-QuizApp` and `"app":"QuizApp"` in the UDP message. Older apps look for that exact text.
- **Learned:** _(to write in my own words)_

## S15-02 · Installers named LANtern, with the logo (23 Dec)
- **Did:** `packaging/icons/LANtern.icns` (Mac) and `LANtern.ico` (Windows); both build scripts use the new name and `--icon`; the secrets check expects `LANtern.cfg`; GitHub Actions names the files `LANtern-<tag>-…`.
- **Why:** the installed app is the first thing a teacher sees.
- **Notes:**
  - An icon file holds the same picture in many sizes; the computer picks the one it needs.
  - The Mac bundle id and the Windows upgrade UUID are unchanged. Windows uses the UUID to replace the old version instead of installing a second copy. On a Mac the app file has a new name, so the old "QuizApp v3" must be deleted by hand.
  - The Mac .dmg was built and checked on this laptop; the Windows .exe is built by GitHub Actions.
- **Learned:** _(to write in my own words)_

## S15-03 · README, pictures and roadmap for LANtern (23 Dec)
- **Did:** new name and logo in the README, the five pictures taken again, titles of `FRD_V3.md` and `ROADMAP_V3.md`, S15 in the roadmap.
- **Why:** the documents must show the app as it looks now.
- **Notes:**
  - The pictures come from the real app on a temporary H2 database with 10 invented students; `~/QuizApp-v3` and MySQL were not used.
  - Older log entries and the v2 documents keep the name QuizApp: that was the name then.
  - No tag yet: a `v3.*` tag also publishes a GitHub Release.
- **Learned:** _(to write in my own words)_
