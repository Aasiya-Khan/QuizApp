# LANtern (QuizApp v3) roadmap

## Vision
v2 made the class run itself: one installer, host a class, students join from a laptop or a phone, the server marks.
v3 makes the results **trustworthy** and **useful**: the teacher can see who left the test page during an attempt,
a student can't run one attempt on two devices at once, and for every question the teacher can see how hard it was,
so weak questions and weak topics stand out.

## Conventions
- Branch `v3` (made from `v2.0`). `main` (v1) and `v2` stay frozen. Database `quizapp_v3`, data folder `~/QuizApp-v3`,
  app name "LANtern" (until S15: "QuizApp v3"): v2 and v3 can be installed side by side.
- Layers stay: GUI / web page → API → Service (all rules) → DAO → DB.
- FR-IDs continue `docs/FRD_V2.md`: v3 starts at **FR-46**.
- Status: ☐ planned · ◐ in progress · ☑ done. MoSCoW: **M**ust · **S**hould · **C**ould.

## Sprint overview
| Sprint | Name | Tag | Status |
|---|---|---|---|
| S12 | Exam integrity + difficulty tracking | v3.0 | ☑ |
| S13 | Host screen redesign (desktop) | – | ☑ S13-01 |
| S14 | Type questions in the dashboard | not tagged yet | ☑ |
| S15 | New name and logo: LANtern | not tagged yet | ☑ |

**v3.0 done (22 Dec): S12 ☑. See `docs/FRD_V3.md` for every FR with the test that proves it.**

Before S12: `S12-00` isolated v3's data (database, data folder, installer name). S4-05 (no time limit) was already
in v3's history from v2, so nothing had to be carried over.

---

## S12 · Exam integrity + difficulty tracking → `v3.0` ☑
- **Goal:** the teacher can trust each score and learn from each test.
- **What was built** (the sprint request of 22 Dec replaced the first plan above where they differ):
  - **Integrity:** students MAY leave; every time away of more than 2 s is recorded as a flag ("suspected cheating").
    Nothing is blocked or auto-submitted. Desktop: full screen + `WindowFocusListener` + minimise events.
    Phone: `visibilitychange` + `pagehide`. Reported on return to `POST /api/attempts/{id}/focus-events`; the server
    uses its own clock, checks ownership and ignores reports after the submit. Table `focus_events`. Teacher: a live
    badge, results (click for each time) and CSV columns.
  - **Difficulty:** every answer is stored at submit (table `answers`, same transaction as the score). SQL `GROUP BY`
    gives answered and correct per question. Easy ≥ 80% · Medium 50–79% · Hard < 50% (instead of the first plan's
    90% / 30% flags). Hardest first, Hard highlighted, `GET /api/teacher/quizzes/{id}/difficulty` + a second CSV file.
- **FR-IDs:**

| FR | Requirement | MoSCoW | Status |
|---|---|---|---|
| FR-46 | The server records each time a student leaves the test (window or page) for more than 2 s, in server time. | M | ☑ |
| FR-47 | The teacher sees the flags live (Live tab) and in the results table and CSV, with each time on click. | M | ☑ |
| FR-48 | One running attempt is answered from one device only. | S | ☐ moved to a later sprint (not in the S12 request) |
| FR-49 | The server stores every submitted answer per question (`answers`). | M | ☑ |
| FR-50 | The teacher sees per question: answered, correct, % correct, hardest first. | M | ☑ |
| FR-51 | Questions are labelled Easy / Medium / Hard (Hard highlighted); the table exports as CSV. | S | ☑ |
| FR-52 | Difficulty per topic across all tests (average % correct). | C | ☐ later |
| FR-53 | The desktop test opens full screen; the student sees "Leaving the test is recorded." on return. | M | ☑ |

- **Tests:** `FocusEventTest`, `DifficultyTest`, plus new cases in `PhoneApiTest`, `ApiClientTest`, `TeacherServiceTest`
  (H2, real SQL) and `TeacherApiTest` (HTTP + WebSocket end to end). 150 JUnit tests in total.
- **Out of scope (v3):** blocking other apps, Alt-Tab / Cmd-Tab or screenshots (Java and browsers can't; use Safe Exam
  Browser for a lockdown), webcam proctoring, IRT statistics.
- **Steps:** S12-01 server focus events · S12-02 desktop + phone listeners · S12-03 teacher views of the flags ·
  S12-04 question difficulty · S12-05 docs + tag `v3.0`.

---

## S14 · Type questions in the dashboard ☑
- **Goal:** the teacher makes and corrects a test in the browser, without a CSV file.
- **What was built:** `GET /api/teacher/quizzes/{id}/questions`; a question editor in the New test form ("Type questions"
  or "Import CSV"); "Edit questions" with the same editor. The page sends typed questions as CSV text to the existing
  requests, so all rules stay in `ImportService` and `TeacherService`.
- **FR-IDs:** FR-54 ☑, FR-55 ☑ (Should).
- **Steps:** S14-01 API · S14-02 editor for a new test · S14-03 Edit questions · S14-04 docs.

---

## S15 · New name and logo: LANtern ☑
- **Goal:** one name and one logo everywhere a teacher or student looks.
- **Changed:** desktop app, phone page, dashboard, icons, installers, README and its pictures.
- **Kept on purpose:** database `quizapp_v3`, folder `~/QuizApp-v3`, packages `com.quizapp`, `quizapp.jar`, header `X-QuizApp`,
  the name in the UDP message, the bundle id and the Windows upgrade UUID. Users don't see them, and changing them would
  lose data or stop older and newer apps from working together.
- **FR-IDs:** none (no new function).
- **Steps:** S15-01 name and logo in the app · S15-02 installers · S15-03 README, pictures, roadmap.
