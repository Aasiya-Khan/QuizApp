# QuizApp v3

> **v3.0** (branch `v3`, sprint S12): everything in v2, plus **exam integrity** (suspected-cheating flags) and
> **question difficulty**. See section 5a, `docs/ROADMAP_V3.md` and `docs/FRD_V3.md`.
> v3 uses its own database `quizapp_v3`, data folder `~/QuizApp-v3` and app name "QuizApp v3", so it installs next to v2.

Offline classroom tests. The teacher's laptop hosts the class; students take timed multiple-choice tests on their
laptops (desktop app) or phones (any browser) over the local network: classroom Wi-Fi or a phone hotspot. No internet,
no MySQL and no SQL needed. The server holds the correct answers and does all the marking.

**Stack:** Java 17 · Maven · Swing (FlatLaf) · Javalin (HTTP + WebSockets) · H2 (built in) or MySQL 8 · ZXing ·
plain HTML/CSS/JS · JUnit 5 · jpackage + GitHub Actions
**Layers:** GUI / web page → API (`api/`) → Service (`service/`, all rules) → DAO (`dao/`) → database.
Plan and status: [docs/ROADMAP_V2.md](docs/ROADMAP_V2.md) · requirements: [docs/FRD_V2.md](docs/FRD_V2.md) ·
every step explained: [docs/LEARNING_LOG.md](docs/LEARNING_LOG.md). (v1.1 stays on branch `main`.)

## 1. Install

Download from the GitHub Releases (latest: `v2.0`): `QuizApp-<version>-macos-intel.dmg` (Intel Mac),
`-macos-arm64.dmg` (Apple-silicon Mac) or `-windows.exe`. Java is inside. The apps are not signed:
- **Mac:** open the .dmg, drag QuizApp to Applications, the first time **right-click → Open**.
- **Windows:** **More info → Run anyway**; installs for the current user, no administrator needed.

Students on phones install nothing.

## 2. Teacher: host a class

1. Open QuizApp → **Host a class**. The first time, choose a teacher password (8+ characters); later, type it.
2. The host screen shows:
   - the **phone address** in big text, e.g. `http://10.69.126.103:8080`, and a **QR code** for it;
   - the Server IP for laptops; the **class name** (type a name → **Rename**);
   - a firewall hint if needed (Mac: click **Allow** when macOS asks about incoming connections).
3. Add students and tests: **Import class list (CSV)…** (`student_id,name`) and **Import a test (CSV)…** (title,
   topic, opens / closes as `2026-12-22 09:00`, minutes, and a questions file
   `question,option_a,option_b,option_c,option_d,correct`, see `docs/sample_test.csv`). Every row is checked first; any
   problem is listed with its line number and nothing is saved. Or use the dashboard (below).
4. **Open teacher dashboard** for results, tests, the class and the Live view. **Stop hosting** (or closing the window)
   stops the server.

## 3. Students

- **Phone:** join the same Wi-Fi / hotspot, scan the QR code (or type the address with `http://`), log in with the
  student ID → test list with live countdowns → **Start** → tap answers ("Saved ✓") → **Submit**, or the page
  submits by itself at 00:00 → score and ✓/✗ review.
- **Laptop (desktop app):** QuizApp → **Join a class** → choose the class from **Classes on this network** (or type
  the Server IP) → student ID. Same rules and result screen.
- **Reload, locked phone, flat battery:** open the page again (log in again if asked): the same test continues with the
  answers saved so far. The time keeps running, so nobody gains time. If the time ran out while the phone was locked,
  the answers saved before the deadline are marked.
- **Rules (all checked by the server, with the server's clock):** a test can only be started while it is open; one
  attempt per student; the deadline is start + duration, but never after the test closes; 30 s grace for slow
  networks; questions and options are shuffled per attempt; correct answers are shown only after the test closes.

## 4. Teacher dashboard (`http://<IP>:8080/teacher`)

Log in with the teacher password (on the host computer or any device on the class network).
- **Live:** every student of the class with Not started / Logged in / Writing / Disconnected (silent 30 s) / Time up /
  Submitted, time left, answers so far and score, updated the moment it happens (WebSocket). If the connection drops,
  it reconnects by itself and reloads.
- **Results:** per test, score, % and status; class average; **Export CSV** (opens in Excel); **Reset** an attempt so a
  student can start again.
- **Tests:** create (with the questions CSV), **Edit** title / topic / window / minutes (e.g. 10 more minutes while they
  write), **New questions…** (only before anyone started), **Delete**.
- **Class:** add, remove (also removes their results) or import students.

## 5. Database

`db.type` in `db.properties` (next to the app, or `src/main/resources/` in IntelliJ):
- `h2` (default; the installed app has no `db.properties`): one file, `~/QuizApp-v3/data/quizapp.mv.db`; the tables are
  created on the first run. **Back up** by copying `~/QuizApp-v3/` while QuizApp is closed.
- `mysql`: `db.host`, `db.port`, `db.name=quizapp_v3`, `db.user`, `db.password` (never committed).

Other files in `~/QuizApp-v3/`: `teacher.properties` (the salted PBKDF2 hash of the teacher password, never the password)
and `host.properties` (the class name).

## 6. Network and firewall

| Port | What | Who must allow incoming |
|---|---|---|
| TCP 8080 | the server: student API, phone page, dashboard, Live WebSocket | the **host** |
| UDP 8081 | "a class is here" broadcast every 2 s | each **student laptop** (for the class list) |

Mac: click **Allow** when asked, or System Preferences → Security & Privacy → Firewall → Firewall Options → QuizApp →
Allow (macOS 13+: System Settings → Network → Firewall → Options). Windows: allow QuizApp on **Private networks**.
Some school / public Wi-Fi isolates devices from each other: then use a phone hotspot or your own router.

## 7. Security in short

- Students never get database access; the student app and the phone page only talk HTTP. Correct answers never leave
  the server before the test closes. Marking happens on the server.
- Student login: a random token (UUID) per login. Teacher login: an **HttpOnly, SameSite=Strict** cookie (8 h); every
  change needs the header `X-QuizApp: 1` (CSRF); the Live WebSocket checks the cookie and the Origin; 5 wrong
  passwords lock that device for 5 minutes.
- The pages never insert text as HTML (no XSS); CSV export defuses Excel formulas; installers are checked for secrets
  (`packaging/check-no-secrets.sh`).
- **Limit:** plain HTTP. On a network you don't trust, use the dashboard on the host computer itself.

## 5a. v3: exam integrity and question difficulty

**Suspected-cheating flags.** Students MAY leave the test; nothing is blocked and nothing is submitted for them.
Every time they are away for **more than 2 seconds**, it is recorded and flagged. Shorter blips (a system popup) are
ignored; the 2 s threshold is one constant on the server (`FocusRules.MAX_IGNORED_MS`). The teacher decides what a
flag means: it is evidence, not proof, so the dashboard always says "suspected".
- **Desktop app:** the test opens full screen. Losing the window focus (another app, Alt-Tab / Cmd-Tab) or minimising
  the window counts as leaving. A dialog of QuizApp itself does not count.
- **Phone page:** the page being hidden (another app or tab, the phone locked) or closed counts as leaving.
- **Reporting:** on return, the device sends `left at / back at`. The server uses only the differences, puts them on its
  own clock, checks that the attempt is the student's own, ignores reports after the submit, and counts time only
  until the deadline. Still away when the time runs out? It is reported just before the automatic submit.
- **Student:** sees "Leaving the test is recorded." when they come back.
- **Teacher:**
  - **Live:** a red **⚠ Suspected cheating (N times, total Xs)** badge, updated the moment it happens.
  - **Results:** the same badge; click it to see each time away.
  - **CSV:** columns `suspected_cheating_flags`, `seconds_away`, `times_away`.

**Question difficulty** (Results tab, under the results). Per question: how many students answered it, how many got it
right, and % correct (right ÷ answered, rounded down). Labels: **Easy** ≥ 80%, **Medium** 50–79%, **Hard** < 50%,
hardest first, Hard rows highlighted. **Export difficulty CSV** gives a second file. The answers are stored when a test
is submitted, so only attempts submitted in v3 count.

**Limitation, on purpose:** Java (and a web page) cannot block Alt-Tab / Cmd-Tab, other apps, a second device or
screenshots. QuizApp **flags** leaving but does not **lock** the computer, and a changed app could simply not report.
For a real lockdown, run the test in [Safe Exam Browser](https://safeexambrowser.org/) on the students' laptops.

**Existing MySQL database from before S12:** run `sql/migrations/v3_s12.sql` once. It adds `focus_events` and `answers`
and deletes nothing. The built-in H2 database adds them by itself.

## 8. API

Errors are `{"error":"…"}` with 400 / 401 / 403 / 404 / 409 / 429 / 503. Times look like `2026-12-21T10:00:00`
(server clock); the teacher API's forms use `2026-12-22 09:00`.

| Student (token: `Authorization: Bearer <token>`) | |
|---|---|
| `GET /api/health`, `GET /api/time` | no token |
| `POST /api/login` `{"studentId":"S101"}` | → `{"token","studentId","name"}` |
| `GET /api/quizzes` | list with status OPEN / UPCOMING / CLOSED and `alreadyAttempted` |
| `POST /api/quizzes/{id}/start` | attempt, deadline, serverNow, shuffled questions (no answers), `savedAnswers` |
| `PUT /api/attempts/{id}/answers` `{"answers":{"12":"B"}}` | autosave, refused after the deadline |
| `POST /api/attempts/{id}/submit` | score, review (answers only after closing) |
| `GET /api/attempts/{id}/result` | the result again |
| `POST /api/heartbeat` | "still here" (every 10 s while writing) |
| `POST /api/attempts/{id}/focus-events` `{"leftAt","backAt","sentAt"}` (device ms) | v3: left the test → `{"recorded":true\|false}` |

| Teacher (cookie `quizapp_teacher`; changes need `X-QuizApp: 1`) | |
|---|---|
| `POST /api/teacher/login` `{"password"}`, `POST /api/teacher/logout`, `GET /api/teacher/me` | |
| `GET`/`POST /api/teacher/quizzes`, `PUT`/`DELETE /api/teacher/quizzes/{id}`, `PUT …/{id}/questions` | tests |
| `GET /api/teacher/quizzes/{id}/results`, `…/results.csv`, `DELETE /api/teacher/attempts/{id}` | results, reset |
| `GET /api/teacher/quizzes/{id}/live` + WebSocket `/ws/teacher` | snapshot + pushed events (v3: `focus`) |
| `GET /api/teacher/quizzes/{id}/difficulty`, `…/difficulty.csv` | v3: question difficulty, hardest first |
| `GET`/`POST /api/teacher/students`, `POST …/students/import`, `DELETE …/students/{id}` | class list |

Broadcast (UDP 8081): `{"app":"QuizApp","className":"Class 10B","ip":"10.69.126.103","port":8080}`.

## 9. Develop, test, build

- IntelliJ: run `com.quizapp.Main` (the app) or `com.quizapp.api.ApiServerMain` (the server alone, in a terminal; with
  MySQL use `sql/schema.sql` + `sql/seed.sql`, and `sql/results.sql` for results). Do **not** run `sql/lan_setup.sql`:
  it is for v1 only (students connected straight to MySQL); since v2 students use the API, so no MySQL account for them.
- Tests: `mvn test` (151 JUnit tests: rules, DAOs on a temporary H2 database, real HTTP and WebSocket round trips).
- Desktop jar: `mvn package` → `target/quizapp.jar` (no `db.properties` inside).
- Mac installer: `bash packaging/build-mac.sh` → `target/installer/QuizApp v3-3.0.0.dmg`.
- Release: push a `v2.*` or `v3.*` tag → GitHub Actions builds both .dmg files and the .exe, checks them for secrets, and
  attaches them to a GitHub Release (`.github/workflows/installers.yml`).

**Manual checklist (2–3 phones and a laptop on the hotspot):** host a class; phone 1 scans the QR code, logs in (a wrong
ID is refused), starts, answers 2, reloads (same questions, answers kept, timer not reset); phone 2 starts and locks
the screen until 1 minute after 00:00 (only the answers before the deadline count); the laptop joins from the class
list; the teacher watches the **Live** tab (Writing → Disconnected after 30 s of a dead phone → Submitted) and exports
the results.

## 10. Known limits

- Student logins, saved-but-not-submitted answers and the Live "connected" state are kept in the server's memory: if
  hosting stops, students log in and press Start again (the attempt continues with its original deadline; submitted
  scores are always in the database).
- Plain HTTP (no HTTPS); unsigned installers; one class (one database) per host computer at a time.
- v3 flags: flag, don't lock (see 5a). Not noticed: leaving from inside a QuizApp dialog, a phone page that is never
  opened again, a second device. A student can still open the same attempt on two devices (planned: FR-48).
