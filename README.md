# QuizApp

> **v2 in progress** (branch `v2`): an HTTP API, self-hosting without MySQL, phone browsers and joining by QR code
> or auto-discovery, a teacher web dashboard (done) and a live monitor (next). Plan and status: [docs/ROADMAP_V2.md](docs/ROADMAP_V2.md).
> v1.1 stays on `main`.

Offline classroom test system. Students take timed multiple-choice quizzes on their laptops;
answers go to MySQL on the teacher's Mac over a local network (e.g. a phone hotspot). No internet needed.

**Stack:** Java 17 · Maven · MySQL 8 or built-in H2 (v2) · Swing · Javalin (v2) · JUnit 5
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
Since S10 the phone can also take the test: open `http://<Mac IP>:8080/` (see the S10 section below).

**5. macOS firewall:** if the firewall is on, macOS asks "Allow incoming connections?" the first time the server starts:
click **Allow**. Otherwise: System Preferences → Security & Privacy → Firewall → 🔒 → Firewall Options → **+** → add the
`java` you start the server with (`/usr/libexec/java_home` + `/bin/java`) → "Allow incoming connections".
(macOS 13+: System Settings → Network → Firewall → Options.)

**Limits (S6):** logins and submitted answers are kept in the server's memory. If the server restarts, students log in
again and press Start: the attempt continues with its original deadline. A result submitted before the restart can't be
reopened (the score is safe in MySQL). A late starter's deadline is still capped at the closing time, as in v1.

## v2: host a class without MySQL (S7, v2.0-beta1)

**Install:** download from the GitHub Release of `v2.0-beta1`: `QuizApp-v2.0-beta1-macos-intel.dmg` (Intel Mac),
`-macos-arm64.dmg` (Apple-silicon Mac) or `-windows.exe`. Java is inside: nothing else to install. The apps are not
signed: Mac → open the .dmg, drag QuizApp to Applications, the first time **right-click → Open**; Windows → **More info →
Run anyway**. Build the .dmg yourself: `bash packaging/build-mac.sh` → `target/installer/QuizApp-2.0.0.dmg`.

**Start screen:** **Host a class** (teacher) or **Join a class** (student, the S6 login: Server IP + student ID).

**Host a class**
- First time: choose a teacher password (at least 8 characters). Later: type it. Only a salted PBKDF2 hash is saved,
  in `~/QuizApp/teacher.properties`.
- The app starts the server and the database itself and shows the **IP : port** students type, in large text, plus a
  firewall hint if needed (Mac: click **Allow** when macOS asks about incoming connections).
- **Import class list (CSV)…**: header `student_id,name`. An ID that exists gets the new name.
- **Import a test (CSV)…**: title, topic, opens / closes (`2026-12-22 09:00`), duration in minutes (999999 = no limit)
  and a questions file in the usual format `question,option_a,option_b,option_c,option_d,correct` (see
  `docs/sample_test.csv`). Every row is checked first; any problem is listed with its line number and **nothing** is
  saved. A valid file is saved in one transaction.
- **Stop hosting** (or closing the window) stops the server.

**Database (`db.type` in `db.properties`)**
- `h2` (default; the installed app has no `db.properties`): built-in database, the file `~/QuizApp/data/quizapp.mv.db`.
  Tables are created on the first run. Back it up by copying that folder while QuizApp is closed.
- `mysql`: as before (`db.host`, `db.port`, `db.name=quizapp_v2`, `db.user`, `db.password`). Use this in IntelliJ for
  your own MySQL setup.

**Installers built by GitHub Actions** (`.github/workflows/installers.yml`): pushing a `v2.*` tag builds the two .dmg
files and the .exe and attaches them to a GitHub Release. `packaging/check-no-secrets.sh` stops the build if a
`db.properties`, password file or database file would end up inside.

## v2: students on phones (S10, v2.0-beta2)

Any phone with a browser can take a test: no app to install.

- **Teacher:** Host a class. The host screen shows the phone address in big text, e.g. **`http://10.69.126.103:8080`**
  (type the `http://` too; no QR code until S8).
- **Student:** connect the phone to the same Wi-Fi or hotspot, open that address in Safari or Chrome, and log in with
  the student ID → the test list counts down by itself → **Start** → tap an answer for each question (each tap is saved
  on the server: "Saved ✓") → **Submit**, or wait: at 00:00 the page submits by itself → result with ✓/✗.
- **Reload, locked phone, battery died:** open the page again (log in again if asked) and the same test continues, with
  the answers saved so far. The time keeps running, so nobody gains time. If the time ran out while the phone was locked,
  the answers saved before the deadline are marked.
- **New request:** `PUT /api/attempts/{id}/answers` `{"answers":{"12":"B"}}` → `{"saved":1}` (token needed; refused
  with 409 after the deadline). The start answer now also has `savedAnswers`.

**Manual checklist (2–3 phones and a laptop on the hotspot)**
1. Host a class on the Mac. Import the class list and a test that is open now with a duration of a few minutes.
2. Phone 1 opens the address from the host screen. *Expect:* "Student login", no sideways scrolling, buttons easy to tap.
3. Log in with a wrong ID. *Expect:* "Student ID not found". Then log in with a real ID. *Expect:* your name at the top,
   the test with "Open · closes in …" counting down, and Start.
4. Start, answer 2 questions. *Expect:* "2 / 10 answered", "Saved ✓", the timer counting down.
5. Pull down to reload (or close the tab and open the address again). *Expect:* "Welcome back", the same questions in the
   same order, your 2 answers still chosen, the timer **not** reset.
6. Phone 2 starts the same test, answers a few, then locks the screen until the timer has passed 0:00 (wait one minute
   more). Unlock. *Expect:* the result appears by itself; only the answers given before the time ran out are counted.
7. Phone 1 submits. *Expect:* the score and a ✓/✗ review. Reload. *Expect:* the same result. Back to my tests →
   "Done ✓", no Start button.
8. The laptop with the QuizApp app joins with the Server IP shown under the address and takes the test too.
9. Turn the hotspot off on a phone mid-test, tap an answer. *Expect:* "Not saved yet: will retry"; turn it back on →
   "Saved ✓".

## v2: join without an IP (S8, v2.0-beta3)

- **Laptops:** Join a class shows **Classes on this network**, e.g. "Class 10B (10.69.126.103)". Choose yours (or
  double-click) and type your student ID. Typing the Server IP by hand still works.
- **Phones:** scan the **QR code** on the host screen with the camera app; it opens `http://<IP>:8080`, the S10 page.
- **Class name:** on the host screen, type a name and press **Rename** (saved for next time).
- **How it works:** while hosting, the teacher's computer sends a small UDP broadcast every 2 seconds to port **8081**:
  `{"app":"QuizApp","className":"Class 10B","ip":"10.69.126.103","port":8080}`.
- **Firewall (UDP):** the *student's* laptop must be allowed to receive on UDP 8081. Mac: when macOS asks whether
  QuizApp may accept incoming connections, click **Allow**; otherwise System Preferences → Security & Privacy →
  Firewall → Firewall Options → QuizApp → Allow. Windows: allow QuizApp on **Private networks**. Some school or public
  Wi-Fi networks block broadcasts between devices ("client isolation"): then the list stays empty, so use the QR code or
  type the IP. A phone hotspot allows it.

## v2: teacher web dashboard (S9, v2.0-rc1)

- **Open it:** host screen → **Open teacher dashboard**, or `http://<IP>:8080/teacher` on any device of the class
  network. Log in with the teacher password (the one chosen when you first hosted).
- **Results:** choose a test: every student who started it, with score, % and "Submitted 14:41" or "Writing…". It
  refreshes every 10 seconds. **Export CSV** downloads it for Excel. **Reset** deletes one attempt so that student can
  start again.
- **Tests:** create a test (title, topic, opens / closes, minutes, questions CSV), **Edit** title / topic / window /
  minutes (e.g. give 10 more minutes while they write), **New questions…** (only before anyone has started), **Delete**.
- **Class:** add or remove a student (removing deletes their results), import a class list CSV.
- **Safety:** 5 wrong passwords lock that device for 5 minutes. The login is an HttpOnly cookie (8 hours) and every change
  needs the header `X-QuizApp: 1`. The connection is plain HTTP: on a network you don't trust, use the dashboard on the
  host computer itself.
- **API:** `/api/teacher/login`, `logout`, `me`, `quizzes` (GET / POST), `quizzes/{id}` (PUT / DELETE),
  `quizzes/{id}/questions` (PUT), `quizzes/{id}/results`, `quizzes/{id}/results.csv`, `attempts/{id}` (DELETE),
  `students` (GET / POST), `students/import`, `students/{id}` (DELETE).

## Developer (IntelliJ)

- `src/main/resources/db.properties` (git-ignored) with the root account and `db.type=mysql`; run `com.quizapp.Main`.
  Without `db.type` (or without the file) the app uses the built-in H2 database.
- Tests: right-click `src/test/java` → Run 'All Tests' (or `mvn test`).
- Progress and explanations of every step: `docs/LEARNING_LOG.md`.
