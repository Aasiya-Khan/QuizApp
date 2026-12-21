# QuizApp v2 roadmap

## Vision
A teacher downloads one installer, clicks **Host a class**, and the laptop becomes the quiz server, with its own
built-in database. Students join over the local network (classroom Wi-Fi or a phone hotspot), from the desktop app
or just a phone browser, by picking the class from a list or scanning a QR code: no IP to type, no internet, and nobody
ever touches SQL. The teacher creates tests, imports class lists, watches the class live and exports results from a
web dashboard, and the server, not the student's device, holds the correct answers and does the marking.

## Conventions
- Layers: GUI / web page → **API** (Javalin, JSON over HTTP) → Service (all rules) → DAO → DB.
- FR-IDs continue the v1 FRD. **Note:** the v1 FRD is not in this repo; v2 starts at **FR-21**. Renumber here if
  v1 used more than FR-20.
- Status: ☐ planned · ◐ in progress · ☑ done. Each sprint ends with a tag on branch `v2`.
- Test network: the teacher's Mac on a phone hotspot, plus a second laptop and/or phones on the same hotspot.

## Sprint overview
| Sprint | Name | Tag | Status |
|---|---|---|---|
| S5 | API foundation | v2.0-alpha1 | ☑ |
| S6 | Student flow over HTTP | v2.0-alpha2 | ☑ |
| S7 | Self-hosting (embedded H2, host mode, installer) | v2.0-beta1 | ☑ |
| S10 | Students on phones (browser test page) | v2.0-beta2 | ☑ |
| S8 | Join without an IP (QR code + LAN auto-discovery) | v2.0-beta3 | ☑ |
| S9 | Teacher web dashboard | v2.0-rc1 | ☑ |
| S11 | Live monitor (WebSockets) | v2.0 | ☑ |

**v2 complete (21 Dec): all sprints ☑, FR-21 … FR-45 ☑ (see `docs/FRD_V2.md`).**

Order changed on 21 Dec: S10 was done before S8 and S9 (the table is in build order). The sprint names stay the same;
the tags moved: S10 → `v2.0-beta2`, S8 → `v2.0-beta3`, S9 → `v2.0-rc1`, S11 → `v2.0`.

---

## S5 · API foundation → `v2.0-alpha1`
- **Goal:** a small HTTP server in front of the existing Service, reachable from other devices on the LAN.
- **Features:** Javalin + Jackson; `ApiServerMain` on port 8080, listening on 0.0.0.0 and printing the LAN IP and URLs;
  `GET /api/health`; `GET /api/quizzes` (id, title, topic, window, duration, status OPEN / UPCOMING / CLOSED by server
  time, never questions or answers) via DTOs; friendly JSON errors. The desktop app keeps working unchanged.
- **FR-IDs:**
  - FR-21 ☑ The server answers a health check over HTTP.
  - FR-22 ☑ The server lists quizzes with their status, without questions or answers.
  - FR-23 ☑ Errors come back as `{"error": "..."}`, never as stack traces.
- **New concepts:** HTTP and REST, JSON, DTOs, ports and network interfaces (localhost vs 0.0.0.0), the macOS firewall.
- **How to test:** JUnit for the DTO mapping and status; `curl localhost:8080/api/health` and `/api/quizzes`;
  open `http://<Mac IP>:8080/api/quizzes` in the phone's browser while the phone is on the Mac's hotspot.

## S6 · Student flow over HTTP → `v2.0-alpha2`
- **Goal:** students never talk to MySQL. The desktop app uses only the API, and the server marks the answers.
- **Features:** `POST /api/login` → session token (UUID in server memory) and `Authorization: Bearer`; quiz list with
  `alreadyAttempted`; `POST /api/quizzes/{id}/start` (existing rules, shuffled questions without answers);
  `POST /api/attempts/{id}/submit` (marking on the server, answers only after the window closes);
  `GET /api/attempts/{id}/result`; status codes 401 / 403 / 404 / 409. Desktop `ApiClient` (HttpClient + Jackson);
  the GUI switches from DAOs to the API; the student jar contains no database password.
- **FR-IDs:**
  - FR-24 ☑ The student logs in with a student ID and gets a session token.
  - FR-25 ☑ The student starts a quiz over HTTP, and all v1 rules are still enforced by the server.
  - FR-26 ☑ Marking happens on the server. Correct answers never reach the client before the window closes.
  - FR-27 ☑ A student can reopen their result.
  - FR-28 ☑ The student app holds no database credentials.
- **New concepts:** authentication tokens, HTTP status codes, a client–server split, why marking on the client is unsafe.
- **Decisions and limits (S6):** a late starter's deadline stays capped at `closes_at` (v1 rule), so nobody is still
  writing while the correct answers are visible. Tokens and submitted answers live in server memory: after a restart students
  log in and press Start again (the attempt resumes); reopening a result from before a restart would need an answers table
  (later, if needed).
- **How to test:** JUnit for login, start rules, scoring and the hidden-answers rule; run the server and the app on the Mac;
  then a second laptop on the hotspot logs in with the Mac's IP; list the jar's contents to show there is no `db.properties`.

## S7 · Self-hosting (embedded H2, host mode, installer) → `v2.0-beta1`
- **Goal:** a teacher with no MySQL installs one file and hosts a class.
- **Features:** H2 in file mode in a QuizApp data folder (`db.type = h2 | mysql`, default h2, schema created on first run;
  MySQL `quizapp_v2` still works); start screen **Host a class** / **Join a class**; the host screen shows the IP and port
  in large text and a firewall hint; a teacher password (PBKDF2, salted); CSV import of the class list and of tests, validated
  and saved in one transaction; a jpackage `.dmg`; GitHub Actions build `.dmg` + `.exe` on `v2.*` tags into a Release.
- **FR-IDs:**
  - FR-29 ☑ The app runs with a built-in database and no MySQL.
  - FR-30 ☑ The teacher can host a class from the app.
  - FR-31 ☑ The teacher password is stored salted and hashed.
  - FR-32 ☑ The teacher imports a class list and tests from CSV, all-or-nothing, with clear errors.
  - FR-33 ☑ Installers for macOS and Windows bundle Java and contain no secrets.
- **New concepts:** embedded databases, transactions, password hashing (salt and PBKDF2), jpackage, CI/CD with GitHub Actions.
- **Decisions (S7):** the teacher password hash is a file (`~/QuizApp/teacher.properties`), not a table, so it works with
  H2 and MySQL alike; imports on the host screen call the Service directly (the HTTP dashboard is S9); two macOS `.dmg`
  files (Intel and Apple silicon); a class-list ID that already exists gets the new name; the apps are not code-signed.
- **How to test:** JUnit for hashing, CSV validation and H2 schema creation; install the `.dmg` and host with MySQL stopped;
  a second laptop joins over the hotspot; check the Release artifacts for secrets.

## S8 · Join without an IP (QR code + LAN auto-discovery) → `v2.0-beta3`
- **Goal:** students find the class without typing an IP.
- **Features:** a UDP broadcast every 2 s `{"app":"QuizApp","className":"...","ip":"...","port":8080}`; **Join a class** lists
  the classes it finds (double-click to join) and keeps "Enter IP manually"; a QR code (ZXing) for `http://<ip>:<port>/`,
  which opens the S10 student page (already at `/`); README firewall notes for UDP.
- **FR-IDs:**
  - FR-34 ☑ The host announces the class on the local network.
  - FR-35 ☑ The student picks the class from a list, with manual IP as a fallback.
  - FR-36 ☑ The host shows a QR code that opens the server's page.
- **New concepts:** UDP vs TCP, broadcast, ports and firewalls, QR codes.
- **Decisions (S8):** UDP port **8081**; the message's own `ip` is used (one per network of the host), and every field is
  checked because anyone on the Wi-Fi can send UDP; a class disappears after 6 s of silence; the class name is saved in
  `~/QuizApp/host.properties` (default "Class of <user>"); the QR code (ZXing core, level M) holds `http://<ip>:8080`.
- **How to test:** JUnit for encoding and decoding the broadcast message; host on the Mac, and the class appears on the
  second laptop on the hotspot; the phone camera scans the QR and the student page opens.

## S9 · Teacher web dashboard → `v2.0-rc1`
- **Goal:** the teacher manages everything from a browser, and nobody uses SQL.
- **Features:** `/teacher` (HTML + CSS + small JS with fetch, no framework); teacher login → HttpOnly session cookie,
  checked by `/api/teacher/*`; results per test with CSV export; tests: list / create / upload questions / edit window /
  delete with confirmation; class: upload CSV, add or remove a student, reset an attempt; an "Open teacher dashboard" button.
- **FR-IDs:**
  - FR-37 ☑ The teacher logs in to a web dashboard.
  - FR-38 ☑ The teacher views and exports results.
  - FR-39 ☑ The teacher creates, edits and deletes tests and uploads questions.
  - FR-40 ☑ The teacher manages the class list and resets an attempt.
- **New concepts:** cookies and sessions, HttpOnly, serving static files, fetch, confirming destructive actions.
- **Decisions (S9):** the dashboard uses the S7 teacher password; 5 wrong passwords lock that device (IP) for 5 minutes;
  HttpOnly + SameSite=Strict cookie (8 h) and an `X-QuizApp: 1` header on every change (CSRF); questions can only be
  replaced before anyone started a test (window, title and duration can always be edited); removing a student also
  removes their results; CSV export defuses formulas (`=`, `+`, `-`, `@`). Limit: plain HTTP on the class network.
- **How to test:** JUnit for teacher auth and the teacher service; open the dashboard on the Mac and on the phone over the
  hotspot; create a test, take it from the second laptop, and see the result appear.

## S10 · Students on phones (browser test page) → `v2.0-beta2`
- **Goal:** a student takes a test on any phone with only a browser.
- **Features:** a mobile-first page at `/`: login → test list with live countdowns → test → result (✓/✗ review); a countdown
  from the server deadline with auto-submit; a reload or phone lock restores the session and attempt (token in localStorage,
  the server deadline is the truth); large tap targets. No QR code yet (S8 comes after S10): the host screen shows the
  phone URL `http://<ip>:8080` in big text instead.
- **FR-IDs:**
  - FR-41 ☑ Students take tests in a phone browser.
  - FR-42 ☑ A reload or lock does not lose the attempt or give extra time.
  - FR-43 ☑ The page is usable on small screens.
- **New concepts:** responsive design, localStorage, client vs server time, idempotent requests.
- **Decisions (S10):** the page saves all answers so far to the server after every tap (`PUT /api/attempts/{id}/answers`,
  idempotent, refused after the deadline); a late Submit (a locked phone) marks the answers saved before the deadline,
  while a late Submit with nothing saved (the desktop app) is still refused as in v1. One scrolling page of questions
  (fewer taps than one question per screen). Plain HTML/CSS/JS served from the jar, no framework. Limits: saved answers and
  tokens live in server memory (lost if hosting stops); with H2 the teacher sees results only from S9 on (MySQL:
  `sql/results.sql`).
- **How to test:** JUnit for any new server logic; a manual checklist in the README; 2–3 phones on the hotspot open the
  URL from the host screen and take the same test (one reloads mid-test, one is locked until the time is up).

## S11 · Live monitor (WebSockets) → `v2.0`
- **Goal:** the teacher sees the class progress live.
- **Features:** `/ws/teacher` (teacher session required); events for logged in / started (deadline) / submitted (score) /
  disconnected; a Live page per test (status, time left, score, counters) without refresh; auto-reconnect that reloads the
  state. Final docs: README for v2, a retro in the learning log, the FRD complete.
- **FR-IDs:**
  - FR-44 ☑ The teacher sees each student's status live.
  - FR-45 ☑ The live view recovers after a dropped connection.
- **New concepts:** WebSockets vs polling, push events, reconnect strategies, keeping state in sync.
- **Decisions (S11):** "disconnected" = writing but no request for 30 s (phone page and desktop app send a heartbeat every
  10 s); events are pushed over `/ws/teacher` (teacher cookie + same Origin required); the page loads a full snapshot on
  every (re)connect, then applies events; reconnect backoff 1 → 10 s. The first Start now uses the start time as stored
  in the database, so every deadline agrees to the second. Final docs: README rewritten for v2, `docs/FRD_V2.md`, retro
  in the learning log.
- **How to test:** JUnit for the event messages and live-state logic; watch the Live page while 2–3 phones and a laptop take
  a test over the hotspot; switch the hotspot off and on for a moment and watch it reconnect.
