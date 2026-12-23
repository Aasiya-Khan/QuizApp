<img src="docs/images/logo.png" width="96" alt="LANtern logo: a pixel question mark whose dot is a lit lantern">

# LANtern

*Called QuizApp until v3.0.1.*

**Timed classroom tests over the local network, with no internet needed.** The teacher's laptop hosts the class.
Students join from a laptop (desktop app) or a phone (any browser) on the same Wi-Fi or phone hotspot. The server keeps
the correct answers, runs the clock and does all the marking.

[Download](https://github.com/Aasiya-Khan/QuizApp/releases) · [Requirements](docs/FRD_V3.md) ·
[Roadmap](docs/ROADMAP_V3.md) · [Every step explained](docs/LEARNING_LOG.md)

**Contents:** [What's new](#whats-new-in-v3) · [Install](#install) · [Teacher](#teacher-host-a-class) ·
[Students](#students-take-a-test) · [Dashboard](#teacher-dashboard) · [Leaving the test](#suspected-cheating-flags) ·
[Difficulty](#question-difficulty) · [Problems](#if-something-does-not-work) · [How it works](#how-it-works) ·
[Data](#data-and-database) · [Security](#security) · [API](#api) · [Develop](#develop-test-and-release) ·
[Limits](#known-limits)

![Live tab of the teacher dashboard: ten students with their status, time left, score and two suspected-cheating badges](docs/images/dashboard-live.png)

*The teacher's Live view during a test. All names and data in these pictures are invented.*

## What's new in v3

- **Suspected-cheating flags:** the teacher sees who left the test, how often and for how long.
- **Question difficulty:** each question is labelled Easy, Medium or Hard from the students' real answers.
- **New host screen:** a big address, a QR code and one main button.
- **Installs next to v2:** LANtern has its own app name, database and data folder. Both use port 8080, so host
  with only one of them at a time.

Everything from v2 is still here: phone page, QR code, automatic class list, live view, CSV import and export, and a
built-in database.

## Install

Download the file for your computer from [Releases](https://github.com/Aasiya-Khan/QuizApp/releases). Java is included.
(Releases up to v3.0.1 still have the old name: `QuizApp-<tag>-…`.)

| Computer | File | First time you open it |
|---|---|---|
| Mac, Apple silicon (M1 or newer) | `LANtern-<tag>-macos-arm64.dmg` | drag to Applications, then right-click → **Open** |
| Mac, Intel | `LANtern-<tag>-macos-intel.dmg` | the same |
| Windows | `LANtern-<tag>-windows.exe` | **More info → Run anyway**; no administrator needed |

**Had "QuizApp v3" on a Mac?** Delete that old app after installing LANtern; your tests and results stay. The extra click is needed because the apps are not signed. **Students on phones install nothing.**

## Teacher: host a class

<img src="docs/images/host-screen.png" width="720" alt="Host screen with the class name, the phone address, a QR code and the buttons for the dashboard and imports">

1. Open LANtern → **Host a class**. The first time, choose a teacher password (8+ characters).
2. Type a **class name** and press **Rename**, so students can recognise your class.
3. Add your students and a test:
   - **Import class list…**: a CSV with `student_id,name`.
   - **Import a test…**: title, topic, opening and closing time (`2026-12-22 09:00`), minutes, and a CSV with
     `question,option_a,option_b,option_c,option_d,correct`. Example: [docs/sample_test.csv](docs/sample_test.csv).
   - Every row is checked first. If anything is wrong, you see the line numbers and nothing is saved.
4. Show students the **QR code** or the **phone address**, e.g. `http://10.69.126.103:8080`.
5. Press **Open teacher dashboard** to watch the test and see results.

**Stop hosting**, or closing the window, stops the server.

## Students: take a test

<img src="docs/images/phone-test.png" width="280" alt="Test on a phone: time left, 3 of 5 answered, Saved, and two questions with the chosen option highlighted">

- **Phone:** join the class Wi-Fi or hotspot, scan the QR code and log in with your student ID.
- **Laptop:** open LANtern → **Join a class** → choose the class from the list (or type the Server IP) → student ID.

Press **Start**, answer, then **Submit**. At 00:00 the test submits by itself. You see your score at once; the correct
answers appear only after the test closes.

**The rules** (checked by the server, on the server's clock):
- A test can be started only while it is open, and only once per student.
- The deadline is start time + minutes, but never later than the closing time. Slow networks get 30 s of grace.
- Questions and options are shuffled for each student.
- **Reload, locked phone or flat battery?** Open the page again: the same test continues with the saved answers. The
  time keeps running.

## Teacher dashboard

Open `http://<host IP>:8080/teacher` on the host computer, or on any device on the class network, and log in with the
teacher password.

| Tab | What you can do |
|---|---|
| **Live** | See each student's state (Not started, Logged in, Writing, Disconnected, Time up, Submitted), time left, answers so far, score and flags, updated as it happens |
| **Results** | Scores, class average and question difficulty; **Export CSV** for Excel; **Reset** an attempt so a student can start again |
| **Tests** | Create, edit (e.g. give 10 more minutes during the test), delete. Type the questions on the page or import a CSV; **Edit questions** changes them until the first student starts |
| **Class** | Add, import or remove students (removing a student also removes their results) |

## Suspected-cheating flags

Students can leave the test; nothing is blocked. Each time they are away for **more than 2 seconds**, it is recorded.

- **On a laptop**, leaving means switching to another app or minimising the window. The test opens full screen.
- **On a phone**, it means switching app or tab, locking the phone or closing the page.
- **The student** sees "Leaving the test is recorded." when they come back.
- **The teacher** sees **⚠ Suspected cheating (N times, total Xs)** in Live and Results. In Results, click it to see each
  time away. The CSV has the columns `suspected_cheating_flags`, `seconds_away` and `times_away`.

![Results tab: scores, and one student's badge opened to show three times away](docs/images/dashboard-results.png)

> **A flag is evidence, not proof.** A phone call also makes a student leave the page. The teacher decides what it means.

**LANtern flags; it does not lock.** It cannot block other apps, a second device or screenshots, and a modified app could
simply not report. For a real lockdown, use [Safe Exam Browser](https://safeexambrowser.org/) on the students' laptops.

## Question difficulty

In **Results**, under the scores, hardest questions first:

| Label | Students who got it right |
|---|---|
| **Easy** | 80% or more |
| **Medium** | 50–79% |
| **Hard** (highlighted) | below 50% |

![Question difficulty table: one Hard question highlighted at the top, then Medium and Easy](docs/images/question-difficulty.png)

The percentage is right answers ÷ students who answered, rounded down. **Export difficulty CSV** saves the list. Only
tests submitted in v3 count, because v2 did not store the individual answers.

## If something does not work

| Problem | Try this |
|---|---|
| Phone cannot open the page | Same Wi-Fi or hotspot as the host? Type the address with `http://`, not `https://` |
| Nobody can connect | Allow incoming connections on the **host** (below); the host screen has **Students can't connect?** |
| The class is missing from the laptop's list | Allow LANtern on the **student's laptop** too, or type the Server IP |
| Still nothing on school or public Wi-Fi | The Wi-Fi may keep devices apart. Use a phone hotspot or your own router |
| The host screen says "No network" | Turn on Wi-Fi or the hotspot, then **Stop hosting** and host again |

**Firewall**
- **Mac:** click **Allow** when asked. Later: System Settings → Network → Firewall → Options (macOS 12 and older: System
  Preferences → Security & Privacy → Firewall → Firewall Options).
- **Windows:** allow LANtern on **Private networks**.

| Port | Used for | Must be allowed on |
|---|---|---|
| TCP 8080 | student app, phone page, dashboard | the host |
| UDP 8081 | "a class is here" message, every 2 s | each student laptop |

## How it works

```text
Desktop app (Swing)      Phone page / dashboard (HTML, CSS, JS)
          \                   /
           HTTP + WebSocket (port 8080)
                    |
              API      api/       receives requests, sends JSON
                    |
              Service  service/   all the rules: time, marking, flags
                    |
              DAO      dao/       all the SQL
                    |
              Database            H2 (built in) or MySQL 8
```

**Think of a restaurant:** the screen is the waiter, the Service is the chef, the DAO is the storeroom clerk and the
database is the storeroom. The waiter never walks into the storeroom.

**Example, a student leaves the test for 10 seconds:**
1. The phone page notices it was hidden and, on return, sends `POST /api/attempts/{id}/focus-events`.
2. The API checks the student's login token and passes the times to the Service.
3. The Service checks that the attempt belongs to this student and that they were away for more than 2 s.
4. The DAO saves one row in the table `focus_events`.
5. The teacher's Live tab gets a WebSocket message and shows the badge.

**Built with:** Java 17 · Maven · Swing (FlatLaf) · Javalin · H2 / MySQL 8 · ZXing (QR codes) · JUnit 5 · jpackage ·
GitHub Actions

## Data and database

Everything is in the folder `QuizApp-v3` in your home folder (the old name stays, so nobody loses data):

| File | Contents |
|---|---|
| `data/quizapp.mv.db` | the H2 database: students, tests, results |
| `teacher.properties` | a salted hash of the teacher password, never the password itself |
| `host.properties` | the class name |

**Back up:** close LANtern, then copy the whole folder.

**Use MySQL instead (optional):** put a `db.properties` next to the app (in IntelliJ: `src/main/resources/`) with
`db.type=mysql`, `db.host`, `db.port`, `db.name=quizapp_v3`, `db.user` and `db.password`. Git ignores this file: never
commit it. If your MySQL database is from before v3.0, run
[sql/migrations/v3_s12.sql](sql/migrations/v3_s12.sql) once; it adds two tables and deletes nothing. H2 updates itself.

## Security

- **Answers stay on the server** until the test closes, and marking happens there.
- **Students never touch the database.** The app and the phone page only talk HTTP, with a random token per login.
- **Teacher login:** an HttpOnly, SameSite=Strict cookie for 8 hours. Five wrong passwords lock that device for 5 minutes.
- **Against web attacks:** changes need the header `X-QuizApp: 1` (CSRF), pages never insert text as HTML (XSS), the Live
  WebSocket checks the cookie and the Origin, and CSV exports defuse Excel formulas.
- **Installers** are checked for passwords and settings files before release.
- **Weak point:** plain HTTP is not encrypted. On a network you don't trust, open the dashboard only on the host computer.

## API

Errors look like `{"error":"…"}` with status 400, 401, 403, 404, 409, 429 or 503. Times use the server's clock.

<details>
<summary><b>Student API</b>: header <code>Authorization: Bearer &lt;token&gt;</code></summary>

| Request | What it does |
|---|---|
| `GET /api/health`, `GET /api/time` | is the server there, and its time (no token) |
| `POST /api/login` | `{"studentId":"S101"}` → token and name (no token) |
| `GET /api/quizzes` | tests: OPEN, UPCOMING or CLOSED, and whether already attempted |
| `POST /api/quizzes/{id}/start` | deadline, shuffled questions without answers, saved answers |
| `PUT /api/attempts/{id}/answers` | autosave `{"answers":{"12":"B"}}`; refused after the deadline |
| `POST /api/attempts/{id}/submit` | score and review |
| `GET /api/attempts/{id}/result` | the result again |
| `POST /api/heartbeat` | "still here", every 10 s while writing |
| `POST /api/attempts/{id}/focus-events` | **v3:** left the test: `{"leftAt","backAt","sentAt"}` in device ms |

</details>

<details>
<summary><b>Teacher API</b>: cookie <code>quizapp_teacher</code>; changes also need <code>X-QuizApp: 1</code></summary>

| Request | What it does |
|---|---|
| `POST /api/teacher/login`, `POST /api/teacher/logout`, `GET /api/teacher/me` | log in, log out, who am I |
| `GET` / `POST /api/teacher/quizzes` | list or create tests |
| `PUT` / `DELETE /api/teacher/quizzes/{id}` | edit or delete a test |
| `GET` / `PUT /api/teacher/quizzes/{id}/questions` | questions with the correct option; replace them all (sent as CSV text, only before anyone starts) |
| `GET /api/teacher/quizzes/{id}/results`, `…/results.csv` | results |
| `DELETE /api/teacher/attempts/{id}` | reset an attempt |
| `GET /api/teacher/quizzes/{id}/live`, WebSocket `/ws/teacher` | live view: first the full picture, then each change |
| `GET /api/teacher/quizzes/{id}/difficulty`, `…/difficulty.csv` | **v3:** question difficulty, hardest first |
| `GET` / `POST /api/teacher/students`, `POST …/students/import`, `DELETE …/students/{id}` | class list |

</details>

**Class announcement (UDP 8081):** `{"app":"QuizApp","className":"Class 10B","ip":"10.69.126.103","port":8080}` (`app` keeps the old name, so older and newer apps find each other)

## Develop, test and release

You need a JDK 17 or newer and Maven.

| Task | How |
|---|---|
| Run the app | `com.quizapp.Main` in IntelliJ |
| Run only the server | `com.quizapp.api.ApiServerMain` |
| Run the 152 tests | `mvn test` (uses a temporary H2 database) |
| Build the jar | `mvn package` → `target/quizapp.jar` |
| Build the Mac installer | `bash packaging/build-mac.sh` → `target/installer/LANtern-3.0.0.dmg` |
| Publish a release | push a `v3.*` tag; [GitHub Actions](.github/workflows/installers.yml) builds all three installers and creates the Release |

For a new MySQL database, run `sql/schema.sql`, then `sql/seed.sql` for sample data. Don't run `sql/lan_setup.sql`: it
belongs to v1, where students connected straight to MySQL.

**Branches:** `v3` (this version) · `v2` · `main` (v1.1)

<details>
<summary><b>Manual test checklist</b> (2 phones and a laptop on one hotspot)</summary>

1. Host a class. Phone 1 scans the QR code; a wrong student ID is refused, the right one works.
2. Phone 1 starts, answers 2 questions and reloads: same questions, answers kept, timer not reset.
3. Phone 1 switches to another app for 10 seconds: the Live tab shows the ⚠ badge, and the phone shows the message.
4. Phone 2 starts and stays locked until 1 minute after 00:00: only the answers saved before the deadline count.
5. The laptop joins from the class list. The test opens full screen; switching apps for 10 seconds adds a flag.
6. Turn off a phone's network: Live shows Disconnected after 30 seconds.
7. After submitting, check the scores, flags and difficulty in Results, and open both CSV files in Excel.
8. In Tests, type a test with 2 questions and create it. Edit questions: change one, add one, save. After a student
   starts it, saving again is refused with a message.

</details>

## Known limits

- **If hosting stops during a test**, students must log in and press Start again. Answers not yet submitted are lost, but
  the original deadline stays. Submitted results are safe in the database.
- **One attempt can be open on two devices** at once. Blocking this is planned (FR-48).
- **Some absences are not noticed:** a phone page that is never opened again, or leaving from inside a LANtern dialog.
- **One class per host computer** at a time.
- **No HTTPS, and the installers are not signed.**
