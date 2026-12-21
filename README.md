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

> v1.1 setup. In v2 (above) the student laptop needs only `quizapp.jar`, no `db.properties`.

Needs Java 17 or newer. Put these two files in one folder:
- `quizapp.jar`: built with `mvn package` (IntelliJ: Maven panel → Lifecycle → package), found in `target/`
- `db.properties`: copied from `db.properties.example`, with `db.user=student` and the student password

Start it from that folder:
```
java -jar quizapp.jar
```
Type the teacher's IP in **Server IP**, then your student ID.

## v2: server and student app over HTTP (S5–S6, in progress)

In v2 only the **teacher's Mac** talks to MySQL (database **quizapp_v2**, made with `sql/schema.sql` + `sql/seed.sql`;
the v1 database `quizapp` is never touched). Students' laptops talk HTTP to the Mac and need **no database password**.

**1. Teacher's Mac: start the server**
- IntelliJ → run `com.quizapp.api.ApiServerMain`, or from a folder that has the server's `db.properties` (root/server
  account, never given to students): `java -cp quizapp.jar com.quizapp.api.ApiServerMain`.
- It prints the address students type, e.g. `Other devices: http://10.82.134.103:8080/api/health (students type 10.82.134.103 as Server IP)`. Ctrl+C stops it.

**2. Student laptop: run the app**
- Needs Java 17+ and only `quizapp.jar` (no `db.properties` any more). Same Wi-Fi or hotspot as the Mac.
- `java -jar quizapp.jar` → **Server IP**: the Mac's IP (port 8080 is added; `IP:port` also works) → student ID.
- Everything else looks like v1.1; the server now checks the rules and marks the answers.

**3. Endpoints**
| Request | Needs token | Answer |
|---|---|---|
| `GET /api/health` | no | `{"status":"ok"}` |
| `GET /api/time` | no | `{"now":"2026-12-21T10:00:00"}` (server clock) |
| `POST /api/login` `{"studentId":"126M1H001"}` | no | `{"token":"…","studentId":"…","name":"…"}` |
| `GET /api/quizzes` | yes | list: id, title, topic, opens_at, closes_at, duration_minutes, status (OPEN / UPCOMING / CLOSED), alreadyAttempted |
| `POST /api/quizzes/{id}/start` | yes | attemptId, quiz, deadline, serverNow, questions (shuffled, **no correct answers**) |
| `POST /api/attempts/{id}/submit` `{"answers":{"12":"B"}}` | yes | score, total, percent, message, review ✓/✗ (correct answers only after the quiz closes) |
| `GET /api/attempts/{id}/result` | yes | the same result again |

Token: send `Authorization: Bearer <token>` from the login answer. Errors are `{"error":"…"}` with 400 (bad request),
401 (not logged in), 403 (not allowed, e.g. not open yet or someone else's attempt), 404 (not found),
409 (already attempted, closed, time up), 500 (bug) or 503 (database not reachable).

**4. Test from a phone (browser):** connect the phone to the same hotspot and open `http://<Mac IP>:8080/api/health`.
(The quiz list now needs a login token, so a phone browser shows `{"error":"Please log in first."}` there; the phone
test page comes in S10.)

**5. macOS firewall:** if the firewall is on, macOS asks "Allow incoming connections?" the first time the server starts:
click **Allow**. Otherwise: System Preferences → Security & Privacy → Firewall → 🔒 → Firewall Options → **+** → add the
`java` you start the server with (`/usr/libexec/java_home` + `/bin/java`) → "Allow incoming connections".
(macOS 13+: System Settings → Network → Firewall → Options.)

**Limits (S6):** logins and submitted answers are kept in the server's memory. If the server restarts, students log in
again and press Start: the attempt continues with its original deadline. A result submitted before the restart can't be
reopened (the score is safe in MySQL). A late starter's deadline is still capped at the closing time, as in v1.

## Developer (IntelliJ)

- `src/main/resources/db.properties` (git-ignored) with the root account; run `com.quizapp.Main`.
- Tests: right-click `src/test/java` → Run 'All Tests' (or `mvn test`).
- Progress and explanations of every step: `docs/LEARNING_LOG.md`.
