# QuizApp

> **v2 in progress** (branch `v2`): an HTTP API, self-hosting without MySQL, joining by QR code or auto-discovery,
> a teacher web dashboard, phone browsers and a live monitor. Plan and status: [docs/ROADMAP_V2.md](docs/ROADMAP_V2.md).
> v1.1 stays on `main`.

Offline classroom test system. Students take timed multiple-choice quizzes on their laptops;
answers go to MySQL on the teacher's Mac over a local network (e.g. a phone hotspot). No internet needed.

**Stack:** Java 17 · Maven · MySQL 8 · Swing · JUnit 5
**Layers:** GUI (`gui/`) → Service (`service/`) → DAO (`dao/`) → MySQL. Models (`model/`) carry data between layers.

## Features

- **Live test list:** the Status column counts down by itself ("Opens in 01:59", "Open, closes in 1:45:12", "Closed")
  and the Start button switches on when a quiz opens. It uses the server's clock (MySQL `NOW()`), not the laptop's.
- **Shuffled questions and options:** every attempt shows the questions, and each question's four options, in a
  random order. Marking still compares with the original correct option, so the shuffle never changes a score.
- **Animated result screen:** a score bar fills up in about a second, with a message ("Excellent!" 80%+,
  "Good job!" 50–79%, "Keep practising!" below 50%) and a review of every question: ✓/✗, the student's answer and the
  correct answer, in colour and with symbols. The correct answers are only shown once the quiz has closed (server
  time); before that the screen says "Correct answers will be shown after <closing time>".

## Teacher's Mac (server)

1. Build the database (also resets the test data):
   ```
   mysql -u root -p < sql/schema.sql
   mysql -u root -p < sql/seed.sql
   ```
2. One time only: create the limited `student` account. Edit `sql/lan_setup.sql` and replace
   `CHANGE_ME` with a password (don't commit it), then:
   ```
   mysql -u root -p < sql/lan_setup.sql
   ```
3. One time only: allow MySQL through the firewall:
   System Preferences → Security & Privacy → Firewall → 🔒 unlock → Firewall Options → **+** →
   press ⌘⇧G, type `/usr/local/mysql/bin/mysqld` → Add → "Allow incoming connections".
   (macOS 13+: System Settings → Network → Firewall → Options.)
4. Join the hotspot and find the Mac's IP (give it to the students):
   ```
   ipconfig getifaddr en0
   ```
5. Results: `mysql -u root -p < sql/results.sql`

## How to add a test from a spreadsheet (teacher's Mac, terminal)

1. In Excel or Google Sheets, make these 6 columns with this header row:
   ```
   question,option_a,option_b,option_c,option_d,correct
   ```
   One question per row; `correct` is A, B, C or D. Save as **CSV** into `docs/` (example: `docs/sample_test.csv`).
2. Copy `sql/tests/import_template.sql` to e.g. `sql/tests/my_test.sql` and change every `CHANGE THIS`
   value: title, topic, opens/closes (`YYYY-MM-DD HH:MM:SS`), duration (minutes; `999999` = no time limit), and the CSV path.
3. Once after each MySQL restart, allow file loading (as root, inside `mysql -u root -p`):
   ```sql
   SET GLOBAL local_infile = 1;
   ```
   (`SET PERSIST local_infile = 1;` keeps it on after restarts.)
4. From the project folder, run it with the MySQL 8 client:
   ```
   /usr/local/mysql/bin/mysql --local-infile=1 -u root -p < sql/tests/my_test.sql
   ```
5. **Read the output.** `SHOW WARNINGS` must print nothing, and `questions_loaded` must equal the number of rows in your CSV.

**Limitation:** a bad row (e.g. `correct` = `E`) is **skipped with a warning**, the other rows and the quiz are still saved,
and the warning doesn't say which row it was. If the count is short, fix the CSV, delete the quiz
(`DELETE FROM quizzes WHERE quiz_id = <id>;`, its questions go with it) and run the script again.
Empty options are not caught either, so check the CSV before importing.

## Student laptop

Needs Java 17 or newer. Put these two files in one folder:
- `quizapp.jar`: built with `mvn package` (IntelliJ: Maven panel → Lifecycle → package), found in `target/`
- `db.properties`: copied from `db.properties.example`, with `db.user=student` and the student password

Start it from that folder:
```
java -jar quizapp.jar
```
Type the teacher's IP in **Server IP**, then your student ID.

## v2: HTTP API server (S5, in progress)

The teacher's Mac runs a small web server that answers JSON. Other devices on the same network (hotspot) can reach it.
It uses the database **quizapp_v2** (create it with `sql/schema.sql` + `sql/seed.sql`); the v1 database `quizapp` is never touched.

- **Start it:** IntelliJ → run `com.quizapp.api.ApiServerMain`, or from a folder that has the server's `db.properties`:
  `java -cp quizapp.jar com.quizapp.api.ApiServerMain`. It prints the URLs to use; Ctrl+C stops it.
- **Endpoints:**
  | Request | Answer |
  |---|---|
  | `GET /api/health` | `{"status":"ok"}` |
  | `GET /api/quizzes` | `[{"id":1,"title":"…","topic":"…","opens_at":"2026-12-21T09:03:12","closes_at":"…","duration_minutes":30,"status":"OPEN"}, …]` (status OPEN / UPCOMING / CLOSED by the server's clock; never questions or answers) |
  | anything wrong | `{"error":"…"}` with 400 (rule), 404 (unknown URL), 500 (bug) or 503 (database not reachable) |
- **From a phone:** connect the phone to the Mac's hotspot (or the Mac to the phone's hotspot), find the Mac's IP with
  `ipconfig getifaddr en0` (or read it from the server window) and open `http://<IP>:8080/api/quizzes` in the phone's browser.
- **macOS firewall:** if the firewall is on, macOS asks "Allow incoming connections?" the first time the server starts: click
  **Allow**. Otherwise: System Preferences → Security & Privacy → Firewall → 🔒 → Firewall Options → **+** → add the `java`
  you start the server with (find it with `/usr/libexec/java_home`, then `bin/java`) → "Allow incoming connections".
  (macOS 13+: System Settings → Network → Firewall → Options.)
- The desktop app (`java -jar quizapp.jar`) is unchanged and still talks to MySQL directly until S6.

## Developer (IntelliJ)

- `src/main/resources/db.properties` (git-ignored) with the root account; run `com.quizapp.Main`.
- Tests: right-click `src/test/java` → Run 'All Tests' (or `mvn test`).
- Progress and explanations of every step: `docs/LEARNING_LOG.md`.
